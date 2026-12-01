package com.wordtalk.app.speech

/** 逐词评分：用于 UI 三色标记（绿=好、黄=接近/漏读、红=明显错误）。 */
data class WordScore(
    val word: String,
    val score: Int,
    val errorType: String,
)

/**
 * 一次跟读评分结果。
 * 双标尺：pronScore 是“和母语者有多像”，completeness 是“听不听得懂”。
 * 产品上必须先说“通过/再来一次”，再说分数，避免用户被数字打击。
 */
data class PronResult(
    val engine: String,            // "cloud" | "local"
    val transcript: String,
    val pronScore: Int,
    val accuracy: Int? = null,
    val fluency: Int? = null,
    val completeness: Int? = null,
    val prosody: Int? = null,
    val words: List<WordScore> = emptyList(),
    val note: String? = null,
    val failed: Boolean = false,
) {
    /** 能不能“用出去”：完整度够就认为对方能听懂。 */
    val understandable: Boolean
        get() = (completeness ?: pronScore) >= 70

    val passed: Boolean
        get() = !failed && understandable && (accuracy ?: 100) >= 55
}
