package com.wordtalk.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 首次启动时把 assets 里的词表灌进 SQLite。
 *
 * 只做单词版：不再有短语 / 句子表，历史库里的 phrases / sentences 会被清掉。
 * 判据是「表里到底有没有内容」而不是只信 SharedPreferences 里的版本号：
 * 用户清过数据、或上次灌到一半被杀掉，都能自动补回来。
 *
 * 三份词表：
 *  - words.csv       id 1..3001    精编词（带例句、搭配）
 *  - extra_words.csv id 200001+    虚词 / 功能词
 *  - words_plus.csv  id 100001+    ECDICT 扩量词（>2 万条，无例句）
 */
class SeedImporter(
    private val context: Context,
    private val db: Db,
) {

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        // 热词表是后加的（2026-11-30）：老库打开时表是空的，这里补灌一次。
        // 词库后来扩过（196 → 837），所以判据从"表空不空"改成"条数对不对"：
        // 对不上就整表重灌——热词是静态内容，重灌不碰学习进度。
        runCatching {
            val slang = parseSlang()
            if (slang.isNotEmpty() && db.countSlang() != slang.size) {
                db.clearSlang()
                db.insertSlang(slang)
            }
        }

        val words = db.countWords()
        val extra = db.countWordsIn(200000, 200001)
        val plus = db.countWordsIn(100000, 200000)

        if (words > 0 && extra > 0 && plus > 0) {
            // 内容齐了；顺手把老版本留下的短语 / 句子清掉（幂等）
            if (runCatching { db.countPhrases() }.getOrDefault(0) > 0 ||
                runCatching { db.countSentences() }.getOrDefault(0) > 0
            ) {
                db.clearNonWordContent()
            }
            return@withContext
        }

        if (words == 0) db.insertWords(parseWords("data/words.csv"))

        if (extra == 0) {
            val rows = runCatching {
                Csv.parse(readAsset("data/extra_words.csv")).withHeader().map { r ->
                    WordEntity(
                        id = r.int("id"),
                        level = r.str("level", "L1"),
                        headword = r.required("headword"),
                        pos = r.str("pos"),
                        ipaUs = r.str("ipa_us"),
                        zhCore = r.str("zh_core"),
                        zhFull = r.str("zh_full"),
                        freqRank = r.int("freq_rank", 99999),
                        examTags = "",
                        wordForms = "",
                        englishDef = "",
                        collocations = "",
                        exampleEn = "",
                        exampleZh = "",
                        phraseIds = "",
                        sentenceIds = "",
                        imageType = r.str("image_type", "illustration"),
                        imageQuery = "",
                        imageFile = "",
                    )
                }
            }.getOrDefault(emptyList())
            if (rows.isNotEmpty()) db.insertWords(rows)
        }

        if (plus == 0) db.insertWords(parseWords("data/words_plus.csv"))

        db.clearNonWordContent()
    }

    private fun parseWords(asset: String): List<WordEntity> =
        runCatching {
            Csv.parse(readAsset(asset)).withHeader().map { r ->
                WordEntity(
                    id = r.int("id"),
                    level = r.str("level", "L1"),
                    headword = r.required("headword"),
                    pos = r.str("pos"),
                    ipaUs = r.str("ipa_us"),
                    zhCore = r.str("zh_core"),
                    zhFull = r.str("zh_full"),
                    freqRank = r.int("freq_rank", 99999),
                    examTags = r.str("exam_tags"),
                    wordForms = r.str("word_forms"),
                    englishDef = r.str("english_def"),
                    collocations = r.str("collocations"),
                    exampleEn = r.str("example_en"),
                    exampleZh = r.str("example_zh"),
                    phraseIds = r.str("phrase_ids"),
                    sentenceIds = r.str("sentence_ids"),
                    imageType = r.str("image_type", "illustration"),
                    imageQuery = r.str("image_query"),
                    imageFile = r.str("image_file"),
                )
            }
        }.getOrDefault(emptyList())

    private fun parseSlang(): List<SlangEntity> =
        runCatching {
            Csv.parse(readAsset("data/slang.csv")).withHeader().map { r ->
                SlangEntity(
                    id = r.int("id"),
                    term = r.required("zh_term"),
                    meaning = r.str("zh_core"),
                    enSay = r.str("en_say"),
                    scene = r.str("scene"),
                    tag = r.str("tag"),
                    exampleEn = r.str("example_en"),
                    exampleZh = r.str("example_zh"),
                )
            }
        }.getOrDefault(emptyList())

    private fun readAsset(path: String): String =
        context.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }
            // CSV 由 Python 导出时可能带 UTF-8 BOM，表头首列会变成 "\uFEFFid"，
            // 导致 id 全部解析成 0、整表被覆盖成同一条记录，必须先去 BOM。
            .removePrefix("\uFEFF")
}
