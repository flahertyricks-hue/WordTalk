package com.wordtalk.app.data

import com.wordtalk.app.domain.Fsrs
import com.wordtalk.app.speech.PronResult
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

/**
 * 单一仓库：MVP 不引入多数据源，SQLite 就是唯一真相。
 *
 * 掌握度分三档落库：listen（听写/听辨）、speak（跟读）、write（拼写）。
 * 同一条内容可以是“听得懂、说得出、但拼不对”，这三件事必须分开算 due。
 */
class AppRepository(private val db: Db) {

    // ---------- 内容：一个主题，三层难度，三种形态 ----------

    /** kind = "word" | "phrase" | "sentence"；返回该层该形态的数量（首页卡片用）。 */
    suspend fun countInLevel(kind: String, level: String): Int = db.countByLevel(kind, level)

    fun words(level: String): Flow<List<WordEntity>> = db.words(level)
    fun phrases(level: String): Flow<List<PhraseEntity>> = db.phrases(level)
    fun sentences(level: String): Flow<List<SentenceEntity>> = db.sentences(level)

    suspend fun wordList(level: String): List<WordEntity> = db.listWords(level)
    suspend fun phraseList(level: String): List<PhraseEntity> = db.listPhrases(level)
    suspend fun sentenceList(level: String): List<SentenceEntity> = db.listSentences(level)

    suspend fun word(id: Int): WordEntity? = db.word(id)
    suspend fun phrase(id: Int): PhraseEntity? = db.phrase(id)
    suspend fun sentence(id: Int): SentenceEntity? = db.sentence(id)

    /** 互链用：按 id 批量取。 */
    suspend fun wordsByIds(ids: List<Int>): List<WordEntity> = db.wordsByIds(ids)
    suspend fun phrasesByIds(ids: List<Int>): List<PhraseEntity> = db.phrasesByIds(ids)
    suspend fun sentencesByIds(ids: List<Int>): List<SentenceEntity> = db.sentencesByIds(ids)

    /** 短语详情：它出现在同层的哪些句子里。 */
    suspend fun sentencesWith(level: String, text: String): List<SentenceEntity> =
        db.sentencesContaining(level, text)

    fun dueCount(kind: String = "sentence", dimension: String = "write"): Flow<Int> =
        db.dueCount(kind, dimension, System.currentTimeMillis())

    /** 首页那个"待复习"：所有维度加起来，学新词/选择题/跟读都会让它变。 */
    fun dueWords(): Flow<Int> = db.dueCountWords(System.currentTimeMillis())

    /** 到期要复习的词（复习模式的数据源）。 */
    suspend fun dueWordList(limit: Int = 20): List<WordEntity> =
        db.wordsByIds(db.dueWordIds(System.currentTimeMillis(), limit))

    /** 学新词：随机取没学过的词，凑够今天这一节。 */
    suspend fun randomNewWords(limit: Int): List<WordEntity> =
        db.wordsByIds(db.randomUnlearnedWordIds(limit)).shuffled()

    /** 今天已经用掉多少个新词额度（每天上限见 prefs.newWordsPerDay）。 */
    suspend fun newWordsToday(): Int = db.newWordsSince(startOfTodayMs())

    /** 今天还能学几个新词；额度用完了就是 0，这一页当天空着，不会偷偷超额。 */
    suspend fun newWordsLeftToday(cap: Int): Int =
        (cap.coerceAtLeast(1) - newWordsToday()).coerceAtLeast(0)

    private fun startOfTodayMs(): Long {
        val c = java.util.Calendar.getInstance()
        c.set(java.util.Calendar.HOUR_OF_DAY, 0)
        c.set(java.util.Calendar.MINUTE, 0)
        c.set(java.util.Calendar.SECOND, 0)
        c.set(java.util.Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    /** 出干扰项的池子：目标词频段附近的邻居，既随机又像真的会混。 */
    suspend fun neighbourPool(rank: Int, span: Int = 1200, limit: Int = 120): List<WordEntity> =
        db.rankNeighbourWords(rank, span, limit)

    suspend fun learnedInLevel(level: String, dimension: String = "write"): Int =
        db.learnedInLevel(level, dimension)

    // ---------- 热词（2026-11-30）----------

    /** 热词表里有多少条；没灌进去时是 0，页面显示空态。 */
    suspend fun slangCount(): Int = db.countSlang()

    /** 随机抽一条热词，尽量不跟当前这条重复。 */
    suspend fun randomSlang(excludeId: Int = 0): SlangEntity? = db.randomSlang(excludeId)

    // ---------- 学习状态 ----------

    suspend fun stateOf(kind: String, ref: Int, dimension: String): LearnStateEntity? =
        db.stateOf(kind, ref, dimension)

    suspend fun recordDictation(
        kind: String,
        ref: Int,
        accuracy: Float,
        hintUsed: Boolean,
        secondTry: Boolean,
        dimension: String = "write",
    ): Int {
        val grade = Fsrs.gradeFromPerformance(accuracy, hintUsed, secondTry)
        applyGrade(kind, ref, dimension, grade)
        return grade
    }

    suspend fun recordSpeaking(kind: String, ref: Int, result: PronResult) {
        val grade = when {
            result.failed -> Fsrs.AGAIN
            result.pronScore >= 90 -> Fsrs.EASY
            result.pronScore >= 75 -> Fsrs.GOOD
            result.pronScore >= 55 -> Fsrs.HARD
            else -> Fsrs.AGAIN
        }
        applyGrade(kind, ref, "speak", grade)
        db.insertPronLog(
            PronLogEntity(
                entryRef = ref,
                entryKind = kind,
                ts = System.currentTimeMillis(),
                engine = result.engine,
                pronScore = result.pronScore,
                accuracy = result.accuracy,
                fluency = result.fluency,
                completeness = result.completeness,
                prosody = result.prosody,
                wordErrorsJson = JSONArray().apply {
                    result.words.forEach { w ->
                        put(
                            JSONObject().apply {
                                put("w", w.word)
                                put("s", w.score)
                                put("e", w.errorType)
                            }
                        )
                    }
                }.toString(),
            )
        )
    }

    /**
     * 阅读里点到的生词：塞进 FSRS 的 read 维度，明天就会出现在「待复习」里。
     * 同一个词只加一次；已经在别的维度学过的词，仍允许补一条阅读维度的记录。
     *
     * @return true 表示这次新加进了队列；false 表示之前已经在阅读队列里。
     */
    suspend fun addReadingWord(ref: Int): Boolean {
        if (db.stateOf("word", ref, "read") != null) return false
        applyGrade("word", ref, "read", Fsrs.HARD)
        return true
    }

    private suspend fun applyGrade(kind: String, ref: Int, dimension: String, grade: Int) {
        val now = System.currentTimeMillis()
        val old = db.stateOf(kind, ref, dimension)
        val elapsedDays = if (old == null || old.lastReviewAt == 0L) 0.0 else
            (now - old.lastReviewAt) / 86_400_000.0

        val (stability, difficulty) = if (old == null || old.stability <= 0.0) {
            Fsrs.initialStability(grade) to Fsrs.initialDifficulty(grade)
        } else {
            Fsrs.update(old.stability, old.difficulty, grade, elapsedDays)
        }

        // 忘了(AGAIN)的词当天就回来：不然"待复习"要等到明天才有数，
        // 用户会以为落库没生效。记得住的仍按稳定性往后排。
        val days = if (grade == Fsrs.AGAIN) 0 else Fsrs.intervalDays(stability)
        val dueAt = now + days * 86_400_000L
        db.putState(
            LearnStateEntity(
                entryRef = ref,
                entryKind = kind,
                dimension = dimension,
                stability = stability,
                difficulty = difficulty,
                dueAt = dueAt,
                reps = (old?.reps ?: 0) + 1,
                lapses = (old?.lapses ?: 0) + if (grade == Fsrs.AGAIN) 1 else 0,
                lastGrade = grade,
                lastReviewAt = now,
            )
        )
        // 一个词只排一次队：别的维度上已经到期的行一起顺延到这个到期日
        if (kind == "word") db.snoozeOtherDims(ref, dimension, dueAt, now)
    }
}
