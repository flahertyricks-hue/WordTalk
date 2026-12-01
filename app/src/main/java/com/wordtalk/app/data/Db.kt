package com.wordtalk.app.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext

/**
 * 手写 SQLite 层，替代 Room。
 *
 * 为什么不用 Room：这个 App 只有几张表、SQL 全是固定形状（没有动态拼条件），
 * 而 Room 要靠 KSP 生成 10 个 *_Impl 类。少一层代码生成，就少一类
 * 「改了实体忘了重新生成 → 装机即崩」的故障，APK 也小一截。
 *
 * 反应式：任何一次写库都会 bump [revision]，[observe] 靠它重查，
 * 这样 UI 仍然可以 collectAsState，不需要手动 refresh。
 */
class Db(context: Context) : SQLiteOpenHelper(context, "wordtalk.db", null, VERSION) {

    /** 写入版本号。读侧靠它知道「该重查了」。 */
    val revision = MutableStateFlow(0)

    private fun bump() {
        revision.value += 1
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS words (
                id INTEGER PRIMARY KEY,
                level TEXT NOT NULL,
                headword TEXT NOT NULL,
                pos TEXT,
                ipa_us TEXT,
                zh_core TEXT,
                zh_full TEXT,
                freq_rank INTEGER,
                exam_tags TEXT,
                word_forms TEXT,
                english_def TEXT,
                collocations TEXT,
                example_en TEXT,
                example_zh TEXT,
                phrase_ids TEXT,
                sentence_ids TEXT,
                image_type TEXT,
                image_query TEXT,
                image_file TEXT
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS phrases (
                id INTEGER PRIMARY KEY,
                level TEXT NOT NULL,
                phrase TEXT NOT NULL,
                zh TEXT,
                ipa_us TEXT,
                word_ids TEXT,
                kind TEXT,
                image_type TEXT,
                image_query TEXT,
                image_file TEXT
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS sentences (
                id INTEGER PRIMARY KEY,
                level TEXT NOT NULL,
                sentence_en TEXT NOT NULL,
                sentence_zh TEXT,
                word_ids TEXT,
                dictation_mode TEXT,
                score_mode TEXT,
                image_type TEXT,
                image_query TEXT,
                image_file TEXT
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS learn_state (
                entry_ref INTEGER NOT NULL,
                entry_kind TEXT NOT NULL,
                dimension TEXT NOT NULL,
                stability REAL,
                difficulty REAL,
                due_at INTEGER,
                reps INTEGER,
                lapses INTEGER,
                last_grade INTEGER,
                last_review_at INTEGER,
                PRIMARY KEY (entry_ref, entry_kind, dimension)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS pron_log (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                entry_ref INTEGER NOT NULL,
                entry_kind TEXT NOT NULL,
                ts INTEGER NOT NULL,
                engine TEXT,
                pron_score INTEGER,
                accuracy INTEGER,
                fluency INTEGER,
                completeness INTEGER,
                prosody INTEGER,
                word_errors_json TEXT,
                audio_path_local TEXT
            )
            """.trimIndent()
        )
        createSources(db)
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_words_level ON words(level, freq_rank)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_phrases_level ON phrases(level, id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_sentences_level ON sentences(level, id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_learn_kind ON learn_state(entry_kind, dimension)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // 词库整包替换，MVP 阶段直接重建内容表；学习记录与机票不在重建范围内，
        // 所以换词库版本不会清掉用户的复习进度和机票。
        db.execSQL("DROP TABLE IF EXISTS words")
        db.execSQL("DROP TABLE IF EXISTS phrases")
        db.execSQL("DROP TABLE IF EXISTS sentences")
        onCreate(db)
    }

    // sources（数据源台账）是后加的表，放 onOpen 里补建：老库不必提高 VERSION，
    // 也就不会触发 onUpgrade 去重建词库、把学习进度冲掉。
    override fun onOpen(db: SQLiteDatabase) {
        super.onOpen(db)
        createSources(db)
        createLogAndNotes(db)
        createSlang(db)
    }

    /**
     * 热词表（2026-11-30 后加）。
     *
     * 和 sources 一样放在 onOpen 补建，不抬 VERSION：
     * 老库打开时补一张空表就行，代价是零；抬版本会走 onUpgrade，
     * 那边是"重建内容表"，一不小心就把学习进度冲了。
     */
    private fun createSlang(db: SQLiteDatabase) {
        // 早期测试包在同一台机器上留下过一张列名不同的 slang 表（zh_term / en_equiv）。
        // CREATE TABLE IF NOT EXISTS 不会管列名，查询就会撞上"no such column"。
        // 这张表是纯静态内容、随时能重灌，所以对不上就直接重建。
        val stale = runCatching {
            db.rawQuery("PRAGMA table_info(slang)", null).use { c ->
                val cols = buildList { while (c.moveToNext()) add(c.getString(1)) }
                cols.isNotEmpty() && !cols.contains("en_say")
            }
        }.getOrDefault(false)
        if (stale) db.execSQL("DROP TABLE IF EXISTS slang")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS slang (
                id INTEGER PRIMARY KEY,
                term TEXT NOT NULL,
                meaning TEXT,
                en_say TEXT,
                scene TEXT,
                tag TEXT,
                example_en TEXT,
                example_zh TEXT
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_slang_term ON slang(term)")
    }

    private fun createLogAndNotes(db: SQLiteDatabase) {
        // 学习日志：每完成一个词记一行，日历页按天查"那天学了什么"。
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS learn_log (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                ts INTEGER NOT NULL,
                word_id INTEGER NOT NULL,
                hits INTEGER NOT NULL,
                total INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_learn_log_ts ON learn_log(ts)")
        // 日笔记：一天一条，日历页右侧写。
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS note (
                day TEXT PRIMARY KEY,
                body TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    private fun createSources(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS sources (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                kind TEXT NOT NULL,
                cnt INTEGER NOT NULL,
                start_id INTEGER NOT NULL,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    // ---------- 学习日志 / 日笔记 ----------

    suspend fun addLearnLog(wordId: Int, hits: Int, total: Int, ts: Long = System.currentTimeMillis()) =
        withContext(Dispatchers.IO) {
            writableDatabase.insert(
                "learn_log", null,
                ContentValues().apply {
                    put("ts", ts); put("word_id", wordId)
                    put("hits", hits); put("total", total)
                }
            )
            bump()
        }

    /** 某一天（dayKey 形如 2026-11-29）学过的词，按时间顺序。 */
    suspend fun learnLogOfDay(dayKey: String): List<LearnLogRow> = withContext(Dispatchers.IO) {
        val (from, to) = dayRange(dayKey)
        writableDatabase.rawQuery(
            """SELECT l.ts, l.word_id, l.hits, l.total, w.headword, w.zh_core
               FROM learn_log l LEFT JOIN words w ON w.id = l.word_id
               WHERE l.ts >= ? AND l.ts < ? ORDER BY l.ts""",
            arrayOf(from.toString(), to.toString())
        ).use { c ->
            buildList {
                while (c.moveToNext()) add(
                    LearnLogRow(
                        ts = c.getLong(0), wordId = c.getInt(1),
                        hits = c.getInt(2), total = c.getInt(3),
                        headword = c.getString(4) ?: "", zh = c.getString(5) ?: "",
                    )
                )
            }
        }
    }

    /** 哪些天有学习记录（日历上标点用）。 */
    suspend fun learnedDays(): Set<String> = withContext(Dispatchers.IO) {
        writableDatabase.rawQuery("SELECT ts FROM learn_log", null).use { c ->
            buildSet { while (c.moveToNext()) add(dayKeyOf(c.getLong(0))) }
        }
    }

    data class LearnLogRow(
        val ts: Long,
        val wordId: Int,
        val hits: Int,
        val total: Int,
        val headword: String,
        val zh: String,
    )

    suspend fun noteOfDay(dayKey: String): String = withContext(Dispatchers.IO) {
        writableDatabase.rawQuery("SELECT body FROM note WHERE day = ?", arrayOf(dayKey)).use { c ->
            if (c.moveToNext()) c.getString(0) ?: "" else ""
        }
    }

    suspend fun saveNote(dayKey: String, body: String) = withContext(Dispatchers.IO) {
        if (body.isBlank()) {
            writableDatabase.delete("note", "day = ?", arrayOf(dayKey))
        } else {
            writableDatabase.insertWithOnConflict(
                "note", null,
                ContentValues().apply {
                    put("day", dayKey); put("body", body)
                    put("updated_at", System.currentTimeMillis())
                },
                SQLiteDatabase.CONFLICT_REPLACE
            )
        }
        bump()
    }

    /** 有笔记的日期（日历上标点用）。 */
    suspend fun notedDays(): Set<String> = withContext(Dispatchers.IO) {
        writableDatabase.rawQuery("SELECT day FROM note", null).use { c ->
            buildSet { while (c.moveToNext()) add(c.getString(0) ?: "") }
        }
    }

    companion object {
        /** 词库/表结构一变就 +1；[SeedImporter] 用它判断要不要重灌。 */
        const val VERSION = 4

        /** 本机时区的 yyyy-MM-dd，纯手写，不引 java.time 以外的东西。 */
        fun dayKeyOf(ts: Long): String {
            val cal = java.util.Calendar.getInstance()
            cal.timeInMillis = ts
            return "%04d-%02d-%02d".format(
                cal.get(java.util.Calendar.YEAR),
                cal.get(java.util.Calendar.MONTH) + 1,
                cal.get(java.util.Calendar.DAY_OF_MONTH),
            )
        }

        fun dayKeyOf(y: Int, m: Int, d: Int): String = "%04d-%02d-%02d".format(y, m, d)

        /** 某天的 [00:00, 次日 00:00) 时间戳区间。 */
        fun dayRange(dayKey: String): Pair<Long, Long> {
            val p = dayKey.split("-").map { it.toInt() }
            val cal = java.util.Calendar.getInstance()
            cal.set(p[0], p[1] - 1, p[2], 0, 0, 0)
            cal.set(java.util.Calendar.MILLISECOND, 0)
            val from = cal.timeInMillis
            cal.add(java.util.Calendar.DAY_OF_MONTH, 1)
            return from to cal.timeInMillis
        }

        fun todayKey(): String = dayKeyOf(System.currentTimeMillis())
    }

    // ---------- 反应式读取 ----------

    /** 查一次 + 每次写库后重查，去重。UI 直接 collectAsState。 */
    fun <T> observe(query: suspend () -> T): Flow<T> = flow {
        emit(query())
        revision.collect { emit(query()) }
    }.distinctUntilChanged()

    suspend fun <T> tx(block: suspend () -> T): T = withContext(Dispatchers.IO) {
        val d = writableDatabase
        d.beginTransaction()
        val result = try {
            val r = block()
            d.setTransactionSuccessful()
            r
        } finally {
            d.endTransaction()
        }
        bump()
        result
    }

    // ---------- 内容：写入 ----------

    suspend fun insertWords(items: List<WordEntity>) = withContext(Dispatchers.IO) {
        val d = writableDatabase
        d.beginTransaction()
        try {
            for (w in items) {
                val v = ContentValues().apply {
                    put("id", w.id); put("level", w.level); put("headword", w.headword)
                    put("pos", w.pos); put("ipa_us", w.ipaUs); put("zh_core", w.zhCore)
                    put("zh_full", w.zhFull); put("freq_rank", w.freqRank)
                    put("exam_tags", w.examTags); put("word_forms", w.wordForms)
                    put("english_def", w.englishDef); put("collocations", w.collocations)
                    put("example_en", w.exampleEn); put("example_zh", w.exampleZh)
                    put("phrase_ids", w.phraseIds); put("sentence_ids", w.sentenceIds)
                    put("image_type", w.imageType); put("image_query", w.imageQuery)
                    put("image_file", w.imageFile)
                }
                d.insertWithOnConflict("words", null, v, SQLiteDatabase.CONFLICT_REPLACE)
            }
            d.setTransactionSuccessful()
        } finally {
            d.endTransaction()
        }
        bump()
    }

    suspend fun insertPhrases(items: List<PhraseEntity>) = withContext(Dispatchers.IO) {
        val d = writableDatabase
        d.beginTransaction()
        try {
            for (p in items) {
                val v = ContentValues().apply {
                    put("id", p.id); put("level", p.level); put("phrase", p.phrase)
                    put("zh", p.zh); put("ipa_us", p.ipaUs); put("word_ids", p.wordIds)
                    put("kind", p.kind); put("image_type", p.imageType)
                    put("image_query", p.imageQuery); put("image_file", p.imageFile)
                }
                d.insertWithOnConflict("phrases", null, v, SQLiteDatabase.CONFLICT_REPLACE)
            }
            d.setTransactionSuccessful()
        } finally {
            d.endTransaction()
        }
        bump()
    }

    suspend fun insertSentences(items: List<SentenceEntity>) = withContext(Dispatchers.IO) {
        val d = writableDatabase
        d.beginTransaction()
        try {
            for (s in items) {
                val v = ContentValues().apply {
                    put("id", s.id); put("level", s.level); put("sentence_en", s.sentenceEn)
                    put("sentence_zh", s.sentenceZh); put("word_ids", s.wordIds)
                    put("dictation_mode", s.dictationMode); put("score_mode", s.scoreMode)
                    put("image_type", s.imageType); put("image_query", s.imageQuery)
                    put("image_file", s.imageFile)
                }
                d.insertWithOnConflict("sentences", null, v, SQLiteDatabase.CONFLICT_REPLACE)
            }
            d.setTransactionSuccessful()
        } finally {
            d.endTransaction()
        }
        bump()
    }

    // ---------- 热词（2026-11-30）----------

    suspend fun countSlang(): Int = withContext(Dispatchers.IO) {
        runCatching { scalar("SELECT COUNT(*) FROM slang") }.getOrDefault(0)
    }

    /** 热词是纯静态内容，扩充词库时整表重灌，不涉及用户数据。 */
    suspend fun clearSlang() = withContext(Dispatchers.IO) {
        runCatching { writableDatabase.delete("slang", null, null) }
        bump()
    }

    suspend fun insertSlang(items: List<SlangEntity>) = withContext(Dispatchers.IO) {
        val d = writableDatabase
        d.beginTransaction()
        try {
            for (s in items) {
                val v = ContentValues().apply {
                    put("id", s.id); put("term", s.term); put("meaning", s.meaning)
                    put("en_say", s.enSay); put("scene", s.scene); put("tag", s.tag)
                    put("example_en", s.exampleEn); put("example_zh", s.exampleZh)
                }
                d.insertWithOnConflict("slang", null, v, SQLiteDatabase.CONFLICT_REPLACE)
            }
            d.setTransactionSuccessful()
        } finally {
            d.endTransaction()
        }
        bump()
    }

    /**
     * 随机抽一条。给 [excludeId] 时先排除它，免得连着抽到同一张，
     * 用户按了"换一个"却像没反应；排除后抽空了再退回全表。
     */
    suspend fun randomSlang(excludeId: Int = 0): SlangEntity? = withContext(Dispatchers.IO) {
        fun pick(where: String, args: Array<String>): SlangEntity? =
            writableDatabase.rawQuery(
                """SELECT id, term, meaning, en_say, scene, tag, example_en, example_zh
                   FROM slang $where ORDER BY RANDOM() LIMIT 1""",
                args,
            ).use { c ->
                if (!c.moveToNext()) null else SlangEntity(
                    id = c.getInt(0),
                    term = c.getString(1) ?: "",
                    meaning = c.getString(2) ?: "",
                    enSay = c.getString(3) ?: "",
                    scene = c.getString(4) ?: "",
                    tag = c.getString(5) ?: "",
                    exampleEn = c.getString(6) ?: "",
                    exampleZh = c.getString(7) ?: "",
                )
            }
        pick("WHERE id != ?", arrayOf(excludeId.toString())) ?: pick("", emptyArray())
    }

    // ---------- 内容：查询 ----------

    suspend fun countWordsFrom(minId: Int): Int = withContext(Dispatchers.IO) {
        scalar("SELECT COUNT(*) FROM words WHERE id >= ?", arrayOf(minId.toString()))
    }

    /** 只数 id 落在 [minId, maxId) 之内的词，用来分别校验扩量词表与虚词表。 */
    suspend fun countWordsIn(minId: Int, maxId: Int): Int = withContext(Dispatchers.IO) {
        scalar(
            "SELECT COUNT(*) FROM words WHERE id >= ? AND id < ?",
            arrayOf(minId.toString(), maxId.toString()),
        )
    }

    suspend fun countWords(): Int = withContext(Dispatchers.IO) {
        scalar("SELECT COUNT(*) FROM words")
    }

    /** 只做单词版：升级后把历史遗留的短语 / 句子内容与其学习记录清掉。 */
    suspend fun clearNonWordContent() = withContext(Dispatchers.IO) {
        val d = writableDatabase
        d.beginTransaction()
        try {
            d.execSQL("DELETE FROM phrases")
            d.execSQL("DELETE FROM sentences")
            d.execSQL("DELETE FROM learn_state WHERE entry_kind <> 'word'")
            d.setTransactionSuccessful()
        } finally {
            d.endTransaction()
        }
        bump()
    }

    suspend fun countPhrases(): Int = withContext(Dispatchers.IO) {
        scalar("SELECT COUNT(*) FROM phrases")
    }

    suspend fun countSentences(): Int = withContext(Dispatchers.IO) {
        scalar("SELECT COUNT(*) FROM sentences")
    }

    suspend fun countByLevel(kind: String, level: String): Int = withContext(Dispatchers.IO) {
        val table = when (kind) {
            "phrase" -> "phrases"
            "sentence" -> "sentences"
            else -> "words"
        }
        scalar("SELECT COUNT(*) FROM $table WHERE level = ?", arrayOf(level))
    }

    fun words(level: String): Flow<List<WordEntity>> =
        observe { listWords(level) }

    suspend fun listWords(level: String): List<WordEntity> = withContext(Dispatchers.IO) {
        writableDatabase.rawQuery(
            "SELECT * FROM words WHERE level = ? ORDER BY freq_rank, id", arrayOf(level)
        ).use { c -> buildList { while (c.moveToNext()) add(readWord(c)) } }
    }

    suspend fun word(id: Int): WordEntity? = withContext(Dispatchers.IO) {
        writableDatabase.rawQuery("SELECT * FROM words WHERE id = ?", arrayOf(id.toString()))
            .use { c -> if (c.moveToNext()) readWord(c) else null }
    }

    suspend fun wordsByIds(ids: List<Int>): List<WordEntity> = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) emptyList() else
            writableDatabase.rawQuery(
                "SELECT * FROM words WHERE id IN (${ids.joinToString(",")}) ORDER BY freq_rank, id",
                null
            ).use { c -> buildList { while (c.moveToNext()) add(readWord(c)) } }
    }

    fun phrases(level: String): Flow<List<PhraseEntity>> = observe { listPhrases(level) }

    suspend fun listPhrases(level: String): List<PhraseEntity> = withContext(Dispatchers.IO) {
        writableDatabase.rawQuery(
            "SELECT * FROM phrases WHERE level = ? ORDER BY id", arrayOf(level)
        ).use { c -> buildList { while (c.moveToNext()) add(readPhrase(c)) } }
    }

    suspend fun phrase(id: Int): PhraseEntity? = withContext(Dispatchers.IO) {
        writableDatabase.rawQuery("SELECT * FROM phrases WHERE id = ?", arrayOf(id.toString()))
            .use { c -> if (c.moveToNext()) readPhrase(c) else null }
    }

    suspend fun phrasesByIds(ids: List<Int>): List<PhraseEntity> = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) emptyList() else
            writableDatabase.rawQuery(
                "SELECT * FROM phrases WHERE id IN (${ids.joinToString(",")}) ORDER BY id", null
            ).use { c -> buildList { while (c.moveToNext()) add(readPhrase(c)) } }
    }

    /**
     * 例句里点某个词时用：按 headword 反查（忽略大小写）。
     * 同一个 headword 可能有多条，优先取自带词库（id 较小）那条。
     */
    /** 例句点词的结果：命中的词条 + 若是变形，附一句「是什么的什么形式」。 */
    data class TokenLookup(val word: WordEntity, val note: String?)

    /**
     * 例句里点到的词：先按原形查，查不到再按 -ing / -ed / -s / -es / -er / -est / -ly 还原后查。
     * 这样 smoking → smoke、studies → study、running → run 都能出释义，不用为每种变形建词条。
     */
    suspend fun lookupToken(raw: String): TokenLookup? = withContext(Dispatchers.IO) {
        val key = raw.trim().trim('.', ',', ';', ':', '!', '?', '"', '\'', '(', ')', '’', '“', '”', '’')
        if (key.isEmpty()) return@withContext null
        val lower = key.lowercase()

        exactWord(lower)?.let { return@withContext TokenLookup(it, null) }
        for ((cand, label) in lemmaCandidates(lower)) {
            exactWord(cand)?.let { return@withContext TokenLookup(it, "$lower 是 $cand 的$label") }
        }
        null
    }

    private fun exactWord(key: String): WordEntity? = writableDatabase.rawQuery(
        "SELECT * FROM words WHERE headword = ? COLLATE NOCASE ORDER BY id LIMIT 1",
        arrayOf(key)
    ).use { c -> if (c.moveToNext()) readWord(c) else null }

    private fun lemmaCandidates(w: String): List<Pair<String, String>> {
        val out = mutableListOf<Pair<String, String>>()
        fun add(cand: String, label: String) {
            if (cand.length >= 2 && cand != w && out.none { it.first == cand }) out.add(cand to label)
        }

        IRREGULAR_LEMMAS[w]?.let { add(it, "不规则变化形式") }

        if (w.length > 4 && w.endsWith("ies")) add(w.dropLast(3) + "y", "复数/第三人称单数")
        if (w.length > 3 && w.endsWith("es")) {
            add(w.dropLast(2), "复数/第三人称单数")
            add(w.dropLast(1), "复数/第三人称单数")
        } else if (w.length > 3 && w.endsWith("s") && !w.endsWith("ss")) {
            add(w.dropLast(1), "复数/第三人称单数")
        }
        if (w.length > 4 && w.endsWith("ing")) {
            val stem = w.dropLast(3)
            add(stem + "e", "现在分词/动名词")
            add(stem, "现在分词/动名词")
            if (stem.length > 2 && stem.last() == stem[stem.length - 2]) add(stem.dropLast(1), "现在分词/动名词")
        }
        if (w.length > 4 && w.endsWith("ed")) {
            if (w.endsWith("ied")) add(w.dropLast(3) + "y", "过去式/过去分词")
            val stem = w.dropLast(2)
            add(stem + "e", "过去式/过去分词")
            add(stem, "过去式/过去分词")
            if (stem.length > 2 && stem.last() == stem[stem.length - 2]) add(stem.dropLast(1), "过去式/过去分词")
        }
        if (w.length > 4 && w.endsWith("er")) {
            val stem = w.dropLast(2)
            add(stem + "e", "比较级")
            add(stem, "比较级")
            if (stem.length > 2 && stem.last() == stem[stem.length - 2]) add(stem.dropLast(1), "比较级")
            add(w.dropLast(1), "名词/施动者")
        }
        if (w.length > 5 && w.endsWith("est")) {
            val stem = w.dropLast(3)
            add(stem + "e", "最高级")
            add(stem, "最高级")
            if (stem.length > 2 && stem.last() == stem[stem.length - 2]) add(stem.dropLast(1), "最高级")
        }
        if (w.length > 4 && w.endsWith("ly")) {
            if (w.endsWith("ily")) add(w.dropLast(3) + "y", "副词形式")
            add(w.dropLast(2), "副词形式")
        }
        return out
    }

    suspend fun wordByHeadword(text: String): WordEntity? = withContext(Dispatchers.IO) {
        val key = text.trim().trim('.', ',', ';', ':', '!', '?', '"', '\'', '(', ')', '’', '“', '”')
        if (key.isEmpty()) return@withContext null
        writableDatabase.rawQuery(
            "SELECT * FROM words WHERE headword = ? COLLATE NOCASE ORDER BY id LIMIT 1",
            arrayOf(key)
        ).use { c -> if (c.moveToNext()) readWord(c) else null }
    }

    fun sentences(level: String): Flow<List<SentenceEntity>> = observe { listSentences(level) }

    suspend fun listSentences(level: String): List<SentenceEntity> = withContext(Dispatchers.IO) {
        writableDatabase.rawQuery(
            "SELECT * FROM sentences WHERE level = ? ORDER BY id", arrayOf(level)
        ).use { c -> buildList { while (c.moveToNext()) add(readSentence(c)) } }
    }

    suspend fun sentence(id: Int): SentenceEntity? = withContext(Dispatchers.IO) {
        writableDatabase.rawQuery("SELECT * FROM sentences WHERE id = ?", arrayOf(id.toString()))
            .use { c -> if (c.moveToNext()) readSentence(c) else null }
    }

    suspend fun sentencesByIds(ids: List<Int>): List<SentenceEntity> = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) emptyList() else
            writableDatabase.rawQuery(
                "SELECT * FROM sentences WHERE id IN (${ids.joinToString(",")}) ORDER BY id", null
            ).use { c -> buildList { while (c.moveToNext()) add(readSentence(c)) } }
    }

    /** 短语详情用：同层里包含这个短语的句子（3000 句规模在内存里筛完全够快）。 */
    suspend fun sentencesContaining(level: String, text: String, limit: Int = 6): List<SentenceEntity> =
        withContext(Dispatchers.IO) {
            val key = text.lowercase()
            listSentences(level).filter { it.sentenceEn.lowercase().contains(key) }.take(limit)
        }

    // ---------- 学习状态 ----------

    suspend fun stateOf(kind: String, ref: Int, dimension: String): LearnStateEntity? =
        withContext(Dispatchers.IO) {
            writableDatabase.rawQuery(
                "SELECT * FROM learn_state WHERE entry_ref = ? AND entry_kind = ? AND dimension = ?",
                arrayOf(ref.toString(), kind, dimension)
            ).use { c ->
                if (c.moveToNext()) LearnStateEntity(
                    entryRef = c.getInt(0), entryKind = c.getString(1), dimension = c.getString(2),
                    stability = c.getDouble(3), difficulty = c.getDouble(4), dueAt = c.getLong(5),
                    reps = c.getInt(6), lapses = c.getInt(7), lastGrade = c.getInt(8),
                    lastReviewAt = c.getLong(9),
                ) else null
            }
        }

    suspend fun putState(s: LearnStateEntity) = withContext(Dispatchers.IO) {
        writableDatabase.insertWithOnConflict(
            "learn_state", null,
            ContentValues().apply {
                put("entry_ref", s.entryRef); put("entry_kind", s.entryKind)
                put("dimension", s.dimension); put("stability", s.stability)
                put("difficulty", s.difficulty); put("due_at", s.dueAt)
                put("reps", s.reps); put("lapses", s.lapses)
                put("last_grade", s.lastGrade); put("last_review_at", s.lastReviewAt)
            },
            SQLiteDatabase.CONFLICT_REPLACE
        )
        bump()
    }

    /** 某一维度的到期数量（首页「该复习了」）。 */
    fun dueCount(kind: String, dimension: String, now: Long): Flow<Int> = observe {
        scalar(
            "SELECT COUNT(*) FROM learn_state WHERE entry_kind = ? AND dimension = ? AND due_at <= ?",
            arrayOf(kind, dimension, now.toString())
        )
    }

    /** 到期待复习的单词 id（不分维度，按到期先后）。 */
    suspend fun dueWordIds(now: Long, limit: Int): List<Int> = withContext(Dispatchers.IO) {
        writableDatabase.rawQuery(
            """SELECT entry_ref FROM learn_state
               WHERE entry_kind = 'word' AND due_at > 0 AND due_at <= ?
               GROUP BY entry_ref ORDER BY MIN(due_at) LIMIT ?""",
            arrayOf(now.toString(), limit.toString())
        ).use { c -> buildList { while (c.moveToNext()) add(c.getInt(0)) } }
    }
    /**
     * 待复习：不区分维度。
     * 学新词写 write、选择题写 read、跟读写 speak，同一张词三次都算"这个词到期"，
     * 首页只想要一个数，所以这里一把捞。
     */
    fun dueCountWords(now: Long): Flow<Int> = observe {
        // COUNT(DISTINCT)：同一个词在 write / read / speak 各有一行，
        // 都到期也只能算一个词，不然首页会数重。
        scalar(
            "SELECT COUNT(DISTINCT entry_ref) FROM learn_state " +
                "WHERE entry_kind = 'word' AND due_at > 0 AND due_at <= ?",
            arrayOf(now.toString())
        )
    }

    /**
     * 复习完一个词，把它在别的维度上"已经到期"的那几行一起推到同一个到期日。
     * 一个词只该进一次复习队列：认词错了、朗读过了，用户认为"这个词我复习过了"，
     * 不该明天又因为另一个维度再冒出来一次。
     */
    suspend fun snoozeOtherDims(
        wordId: Int,
        dimension: String,
        dueAt: Long,
        now: Long,
    ) = withContext(Dispatchers.IO) {
        writableDatabase.execSQL(
            """UPDATE learn_state SET due_at = ?, reps = reps + 1
               WHERE entry_kind = 'word' AND entry_ref = ? AND dimension <> ? AND due_at <= ?""",
            arrayOf(dueAt, wordId, dimension, now)
        )
    }

    /** 某一层已学了多少（首页进度条）。 */
    suspend fun learnedInLevel(level: String, dimension: String): Int = withContext(Dispatchers.IO) {
        scalar(
            """SELECT COUNT(*) FROM learn_state ls JOIN words w ON w.id = ls.entry_ref
               WHERE ls.entry_kind = 'word' AND ls.dimension = ? AND ls.due_at > 0 AND w.level = ?""",
            arrayOf(dimension, level)
        )
    }

    // ---------- 发音记录 ----------

    suspend fun insertPronLog(p: PronLogEntity): Long = withContext(Dispatchers.IO) {
        val id = writableDatabase.insert(
            "pron_log", null,
            ContentValues().apply {
                put("entry_ref", p.entryRef); put("entry_kind", p.entryKind); put("ts", p.ts)
                put("engine", p.engine); put("pron_score", p.pronScore)
                put("accuracy", p.accuracy); put("fluency", p.fluency)
                put("completeness", p.completeness); put("prosody", p.prosody)
                put("word_errors_json", p.wordErrorsJson); put("audio_path_local", p.audioPathLocal)
            }
        )
        bump()
        id
    }

    // ---------- 学习队列 / 用户自建内容 ----------

    private fun tableOf(kind: String) = when (kind) {
        "phrase" -> "phrases"
        "sentence" -> "sentences"
        else -> "words"
    }

    /** 用户自建条目从 900000 起编号，和灌装词库分开，便于统计与删除。 */
    suspend fun nextUserId(kind: String): Int = withContext(Dispatchers.IO) {
        val max = writableDatabase.rawQuery(
            "SELECT COALESCE(MAX(id), 899999) FROM ${tableOf(kind)} WHERE id >= 900000", null
        ).use { c -> if (c.moveToNext()) c.getInt(0) else 899999 }
        max + 1
    }

    suspend fun countUser(kind: String): Int = withContext(Dispatchers.IO) {
        scalar("SELECT COUNT(*) FROM ${tableOf(kind)} WHERE id >= 900000")
    }

    suspend fun deleteUser(kind: String, id: Int) = withContext(Dispatchers.IO) {
        writableDatabase.delete(tableOf(kind), "id = ?", arrayOf(id.toString()))
        writableDatabase.delete(
            "learn_state", "entry_kind = ? AND entry_ref = ?",
            arrayOf(kind, id.toString())
        )
        bump()
    }

    suspend fun listUserEntries(kind: String): List<Pair<Int, String>> = withContext(Dispatchers.IO) {
        val col = when (kind) {
            "phrase" -> "phrase"
            "sentence" -> "sentence_en"
            else -> "headword"
        }
        writableDatabase.rawQuery(
            "SELECT id, $col FROM ${tableOf(kind)} WHERE id >= 900000 ORDER BY id", null
        ).use { c -> buildList { while (c.moveToNext()) add(c.getInt(0) to (c.getString(1) ?: "")) } }
    }

    /** 到点该复习的条目（任意形态）。 */
    suspend fun dueEntries(now: Long, dimension: String, limit: Int): List<Pair<String, Int>> =
        withContext(Dispatchers.IO) {
            writableDatabase.rawQuery(
                "SELECT entry_kind, entry_ref FROM learn_state WHERE dimension = ? AND due_at <= ? " +
                    "ORDER BY due_at LIMIT ?",
                arrayOf(dimension, now.toString(), limit.toString())
            ).use { c -> buildList { while (c.moveToNext()) add(c.getString(0) to c.getInt(1)) } }
        }

    /** 还没学过（write 维度无记录）的单词，按词频排序。 */
    suspend fun unlearnedWordIds(limit: Int): List<Int> = withContext(Dispatchers.IO) {
        writableDatabase.rawQuery(
            """SELECT w.id FROM words w WHERE NOT EXISTS (
                   SELECT 1 FROM learn_state ls
                   WHERE ls.entry_kind = 'word' AND ls.entry_ref = w.id AND ls.dimension = 'write'
               ) ORDER BY CASE WHEN w.id >= 900000 THEN 0 ELSE 1 END, w.freq_rank, w.id LIMIT ?""",
            arrayOf(limit.toString())
        ).use { c -> buildList { while (c.moveToNext()) add(c.getInt(0)) } }
    }

    /**
     * 学新词的数据源（2026-11-30）：从整个词表里**随机**抽，而且只要任何维度有过记录就不算新词。
     * 以前是按 freq_rank 顺着往后走 —— 一万人背同一本词表的前 8 个词，
     * 而且学到一半退出、明天又从游标处接着来，永远在开头打转。
     * 学过的词交给"待复习"，不该在"学新词"里再出现一次。
     */
    suspend fun randomUnlearnedWordIds(limit: Int): List<Int> = withContext(Dispatchers.IO) {
        writableDatabase.rawQuery(
            """SELECT w.id FROM words w
               WHERE w.zh_core IS NOT NULL AND TRIM(w.zh_core) <> ''
                 AND NOT EXISTS (
                   SELECT 1 FROM learn_state ls
                   WHERE ls.entry_kind = 'word' AND ls.entry_ref = w.id
               )
               GROUP BY w.headword
               ORDER BY RANDOM() LIMIT ?""",
            arrayOf(limit.toString())
        ).use { c -> buildList { while (c.moveToNext()) add(c.getInt(0)) } }
    }
    /**
     * 干扰项候选：取和目标词频段接近的词。
     * 直接从 23,062 个词里随机抓，会抓出"藏红花""铸件孔穴"这种跟 think 八竿子打不着的选项，
     * 一眼就能排除，等于没考。频段附近才是真正会混的邻居。
     */
    suspend fun rankNeighbourWords(rank: Int, span: Int, limit: Int): List<WordEntity> =
        withContext(Dispatchers.IO) {
            writableDatabase.rawQuery(
                """SELECT * FROM words
                   WHERE freq_rank BETWEEN ? AND ?
                     AND zh_core IS NOT NULL AND TRIM(zh_core) <> ''
                   ORDER BY RANDOM() LIMIT ?""",
                arrayOf(
                    (rank - span).coerceAtLeast(0).toString(),
                    (rank + span).toString(),
                    limit.toString(),
                )
            ).use { c -> buildList { while (c.moveToNext()) add(readWord(c)) } }
        }

    /** 用户自己加的短语/句子，同样排进队列。 */
    suspend fun unlearnedUserEntries(limit: Int): List<Pair<String, Int>> = withContext(Dispatchers.IO) {
        val out = mutableListOf<Pair<String, Int>>()
        for (kind in listOf("phrase", "sentence")) {
            writableDatabase.rawQuery(
                """SELECT x.id FROM ${tableOf(kind)} x WHERE x.id >= 900000 AND NOT EXISTS (
                       SELECT 1 FROM learn_state ls
                       WHERE ls.entry_kind = ? AND ls.entry_ref = x.id AND ls.dimension = 'write'
                   ) ORDER BY x.id LIMIT ?""",
                arrayOf(kind, limit.toString())
            ).use { c -> while (c.moveToNext()) out.add(kind to c.getInt(0)) }
        }
        out
    }

    suspend fun countLearned(dimension: String): Int = withContext(Dispatchers.IO) {
        scalar("SELECT COUNT(*) FROM learn_state WHERE dimension = ?", arrayOf(dimension))
    }

    /**
     * 真正「掌握」：复现过至少 2 次、且稳定度已排到 7 天以上。
     * 点「不认识」的词虽然也进了 learn_state，但 reps=1、间隔 1 天，不算掌握。
     */
    suspend fun countMastered(dimension: String = "write"): Int = withContext(Dispatchers.IO) {
        scalar(
            "SELECT COUNT(*) FROM learn_state WHERE entry_kind = 'word' " +
                "AND dimension = ? AND reps >= 2 AND stability >= 7",
            arrayOf(dimension)
        )
    }

    /** 今天第一次学到的词数（reps = 1 且首次复习落在今天），用来算今日进度分母。 */
    suspend fun countNewLearnedSince(sinceMs: Long, dimension: String = "write"): Int =
        withContext(Dispatchers.IO) {
            scalar(
                "SELECT COUNT(*) FROM learn_state WHERE entry_kind = 'word' " +
                    "AND dimension = ? AND reps <= 1 AND last_review_at >= ?",
                arrayOf(dimension, sinceMs.toString())
            )
        }

    /**
     * 首页 Hypershell 重排（2026-11-27）用的只读口径，全部来自 learn_state / words，
     * 不新增表、不写库：
     * - 今日/本周已学：last_review_at 落在当天/近 7 天内的 write 维度单词数。
     * - 掌握最好：FSRS 稳定度（天）最高的词，稳定度是记忆半衰期尺度，不是用户打分；
     *   首页星级只是稳定度的展示换算（见 HomeScreen.starsForStability），不是评分数据。
     */
    suspend fun countReviewedSince(sinceMs: Long, dimension: String = "write"): Int =
        withContext(Dispatchers.IO) {
            scalar(
                "SELECT COUNT(*) FROM learn_state WHERE entry_kind = 'word' " +
                    "AND dimension = ? AND last_review_at >= ?",
                arrayOf(dimension, sinceMs.toString())
            )
        }

    /**
     * 今天第一次接触的新词数 —— 每日新词额度已经用掉多少。
     * 判据是"这个词在 learn_log 里最早的一条就落在今天"，所以复习多少个老词都不会占额度，
     * 同一个词当天答多少遍也只算一个。
     */
    suspend fun newWordsSince(sinceMs: Long): Int = withContext(Dispatchers.IO) {
        scalar(
            // CAST 不能省：MIN(ts) 是聚合表达式，没有列亲和性，
            // 直接和字符串参数比会变成"整数 < 文本"的恒假比较（这里踩过一次，始终返回 0）。
            "SELECT COUNT(*) FROM (SELECT word_id FROM learn_log " +
                "GROUP BY word_id HAVING MIN(ts) >= CAST(? AS INTEGER))",
            arrayOf(sinceMs.toString())
        )
    }

    suspend fun reviewedAtSince(sinceMs: Long, dimension: String = "write"): List<Long> =
        withContext(Dispatchers.IO) {
            writableDatabase.rawQuery(
                "SELECT last_review_at FROM learn_state WHERE entry_kind = 'word' " +
                    "AND dimension = ? AND last_review_at >= ? ORDER BY last_review_at",
                arrayOf(dimension, sinceMs.toString())
            ).use { c -> buildList { while (c.moveToNext()) add(c.getLong(0)) } }
        }

    data class TopWord(
        val headword: String,
        val ipa: String,
        val reps: Int,
        val stabilityDays: Double,
    )

    suspend fun topStableWords(limit: Int = 3): List<TopWord> = withContext(Dispatchers.IO) {
        writableDatabase.rawQuery(
            """SELECT w.headword, w.ipa_us, ls.reps, ls.stability FROM learn_state ls
               JOIN words w ON w.id = ls.entry_ref
               WHERE ls.entry_kind = 'word' AND ls.dimension = 'write' AND ls.stability > 0
               ORDER BY ls.stability DESC, ls.reps DESC, ls.last_grade DESC LIMIT ?""",
            arrayOf(limit.toString())
        ).use { c ->
            buildList {
                while (c.moveToNext()) add(
                    TopWord(
                        headword = c.getString(0) ?: "",
                        ipa = c.getString(1) ?: "",
                        reps = c.getInt(2),
                        stabilityDays = c.getDouble(3),
                    )
                )
            }
        }
    }

    // ---------- 数据源（整份导入，可整源删除） ----------

    /** 一条数据源台账：名字、类型、条数，以及它占用的那段连续 id。 */
    data class SourceRow(
        val id: Long,
        val name: String,
        val kind: String,
        val count: Int,
        val startId: Int,
        val createdAt: Long,
    )

    suspend fun listSources(): List<SourceRow> = withContext(Dispatchers.IO) {
        writableDatabase.rawQuery(
            "SELECT id, name, kind, cnt, start_id, created_at FROM sources ORDER BY id DESC", null
        ).use { c ->
            buildList {
                while (c.moveToNext()) add(
                    SourceRow(
                        id = c.getLong(0),
                        name = c.getString(1) ?: "",
                        kind = c.getString(2) ?: "word",
                        count = c.getInt(3),
                        startId = c.getInt(4),
                        createdAt = c.getLong(5),
                    )
                )
            }
        }
    }

    /** 自带词库的条数（900000 之前那部分）。 */
    suspend fun countBuiltin(kind: String): Int = withContext(Dispatchers.IO) {
        scalar("SELECT COUNT(*) FROM ${tableOf(kind)} WHERE id < 900000")
    }

    /**
     * 整份词表一次导入：所有行落在 900000 之后的一段连续 id 上，并记一条 sources，
     * 之后能整源删除，不用一条条找。
     */
    suspend fun addSource(
        name: String,
        kind: String,
        rows: List<BulkImport.Row>,
        level: String = "L1",
    ): Int = withContext(Dispatchers.IO) {
        if (rows.isEmpty()) return@withContext 0
        val d = writableDatabase
        val table = tableOf(kind)
        val startId = d.rawQuery(
            "SELECT COALESCE(MAX(id), 899999) FROM $table WHERE id >= 900000", null
        ).use { c -> if (c.moveToNext()) c.getInt(0) else 899999 } + 1

        d.beginTransaction()
        try {
            var id = startId
            for (r in rows) {
                val v = ContentValues().apply {
                    put("id", id)
                    put("level", level)
                    put("image_type", "")
                    put("image_query", "")
                    put("image_file", "")
                    when (kind) {
                        "phrase" -> {
                            put("phrase", r.en)
                            put("zh", r.zh)
                            put("ipa_us", r.extra)
                            put("word_ids", "")
                            put("kind", "chunk")
                        }

                        "sentence" -> {
                            put("sentence_en", r.en)
                            put("sentence_zh", r.zh)
                            put("word_ids", "")
                            put("dictation_mode", "sentence")
                            put("score_mode", "local")
                        }

                        else -> {
                            put("headword", r.en)
                            put("pos", "")
                            put("ipa_us", if (r.extra.startsWith("/")) r.extra else "")
                            put("zh_core", r.zh)
                            put("zh_full", r.zh)
                            put("freq_rank", 50000)
                            put("exam_tags", "")
                            put("word_forms", "")
                            put("english_def", "")
                            put("collocations", "")
                            put("example_en", if (r.extra.startsWith("/")) "" else r.extra)
                            put("example_zh", "")
                            put("phrase_ids", "")
                            put("sentence_ids", "")
                        }
                    }
                }
                d.insertWithOnConflict(table, null, v, SQLiteDatabase.CONFLICT_REPLACE)
                id += 1
            }
            val cv = ContentValues().apply {
                put("name", if (name.isBlank()) "我的词表" else name)
                put("kind", kind)
                put("cnt", rows.size)
                put("start_id", startId)
                put("created_at", System.currentTimeMillis())
            }
            d.insert("sources", null, cv)
            d.setTransactionSuccessful()
        } finally {
            d.endTransaction()
        }
        bump()
        rows.size
    }

    /** 整源删除：按台账里的 id 区间清掉内容，连同这些条目的学习状态。 */
    suspend fun deleteSource(sourceId: Long) = withContext(Dispatchers.IO) {
        val d = writableDatabase
        val info = d.rawQuery(
            "SELECT kind, start_id, cnt FROM sources WHERE id = ?", arrayOf(sourceId.toString())
        ).use { c -> if (c.moveToNext()) Triple(c.getString(0) ?: "", c.getInt(1), c.getInt(2)) else null }
        if (info == null) return@withContext
        val kind = info.first
        val startId = info.second
        val cnt = info.third
        if (kind.isEmpty() || cnt <= 0) return@withContext
        val from = startId.toString()
        val to = (startId + cnt).toString()
        d.beginTransaction()
        try {
            d.execSQL("DELETE FROM ${tableOf(kind)} WHERE id >= ? AND id < ?", arrayOf(from, to))
            d.execSQL(
                "DELETE FROM learn_state WHERE entry_kind = ? AND entry_ref >= ? AND entry_ref < ?",
                arrayOf(kind, from, to)
            )
            d.execSQL("DELETE FROM sources WHERE id = ?", arrayOf(sourceId.toString()))
            d.setTransactionSuccessful()
        } finally {
            d.endTransaction()
        }
        bump()
    }

    // ---------- 内部工具 ----------

    private fun scalar(sql: String, args: Array<String>? = null): Int =
        writableDatabase.rawQuery(sql, args).use { c -> if (c.moveToNext()) c.getInt(0) else 0 }

    private fun Cursor.s(name: String): String =
        getColumnIndex(name).let { if (it < 0 || isNull(it)) "" else getString(it) ?: "" }

    private fun Cursor.i(name: String): Int =
        getColumnIndex(name).let { if (it < 0 || isNull(it)) 0 else getInt(it) }

    private fun Cursor.l(name: String): Long =
        getColumnIndex(name).let { if (it < 0 || isNull(it)) 0L else getLong(it) }

    private fun Cursor.d(name: String): Double =
        getColumnIndex(name).let { if (it < 0 || isNull(it)) 0.0 else getDouble(it) }

    private fun readWord(c: Cursor) = WordEntity(
        id = c.i("id"), level = c.s("level"), headword = c.s("headword"),
        pos = c.s("pos"), ipaUs = c.s("ipa_us"), zhCore = c.s("zh_core"),
        zhFull = c.s("zh_full"), freqRank = c.i("freq_rank"), examTags = c.s("exam_tags"),
        wordForms = c.s("word_forms"), englishDef = c.s("english_def"),
        collocations = c.s("collocations"), exampleEn = c.s("example_en"),
        exampleZh = c.s("example_zh"), phraseIds = c.s("phrase_ids"),
        sentenceIds = c.s("sentence_ids"), imageType = c.s("image_type"),
        imageQuery = c.s("image_query"), imageFile = c.s("image_file"),
    )

    private fun readPhrase(c: Cursor) = PhraseEntity(
        id = c.i("id"), level = c.s("level"), phrase = c.s("phrase"), zh = c.s("zh"),
        ipaUs = c.s("ipa_us"), wordIds = c.s("word_ids"), kind = c.s("kind"),
        imageType = c.s("image_type"), imageQuery = c.s("image_query"),
        imageFile = c.s("image_file"),
    )

    private fun readSentence(c: Cursor) = SentenceEntity(
        id = c.i("id"), level = c.s("level"), sentenceEn = c.s("sentence_en"),
        sentenceZh = c.s("sentence_zh"), wordIds = c.s("word_ids"),
        dictationMode = c.s("dictation_mode"), scoreMode = c.s("score_mode"),
        imageType = c.s("image_type"), imageQuery = c.s("image_query"),
        imageFile = c.s("image_file"),
    )


    /** 常见不规则变化，规则推不出来的靠它兜。 */
    private val IRREGULAR_LEMMAS: Map<String, String> = mapOf(
        "went" to "go", "gone" to "go", "goes" to "go",
        "did" to "do", "done" to "do", "does" to "do",
        "was" to "be", "were" to "be", "been" to "be", "being" to "be",
        "had" to "have", "has" to "have",
        "better" to "good", "best" to "good", "worse" to "bad", "worst" to "bad",
        "men" to "man", "women" to "woman", "children" to "child",
        "feet" to "foot", "teeth" to "tooth", "mice" to "mouse", "geese" to "goose",
        "lives" to "life", "wives" to "wife", "knives" to "knife",
        "built" to "build", "bought" to "buy", "caught" to "catch",
        "taught" to "teach", "thought" to "think", "brought" to "bring",
        "found" to "find", "got" to "get", "made" to "make", "said" to "say",
        "saw" to "see", "seen" to "see", "took" to "take", "taken" to "take",
        "came" to "come", "knew" to "know", "known" to "know",
        "gave" to "give", "given" to "give", "flew" to "fly", "flown" to "fly",
        "drove" to "drive", "driven" to "drive", "wrote" to "write", "written" to "write",
        "spoke" to "speak", "spoken" to "speak", "broke" to "break", "broken" to "break",
        "chose" to "choose", "chosen" to "choose", "began" to "begin", "begun" to "begin",
        "drank" to "drink", "drunk" to "drink", "ate" to "eat", "eaten" to "eat",
        "fell" to "fall", "fallen" to "fall", "felt" to "feel", "kept" to "keep",
        "left" to "leave", "lost" to "lose", "meant" to "mean", "met" to "meet",
        "paid" to "pay", "ran" to "run", "sold" to "sell", "sent" to "send",
        "sat" to "sit", "slept" to "sleep", "stood" to "stand",
        "swam" to "swim", "swum" to "swim", "told" to "tell",
        "understood" to "understand", "wore" to "wear", "worn" to "wear",
        "won" to "win", "rose" to "rise", "risen" to "rise",
        "lying" to "lie", "dying" to "die", "tying" to "tie",
    )
}
