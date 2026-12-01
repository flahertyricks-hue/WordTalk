package com.wordtalk.app.data

/**
 * 批量词表解析：把用户选中的整份文件或粘进来的一大段文本拆成一条一条。
 *
 * 认三种输入：
 *  1. 带表头的 CSV（就是本工程 words.csv / phrases.csv 那种，按列名找英文列和中文列，其余忽略）；
 *  2. 纯数据两列或三列：英文,中文[,音标或例句]，分隔符可以是逗号 / 制表符 / 竖线 / 分号；
 *  3. 每行只有一个英文的纯列表，中文留空。
 *
 * 设计目标是「几千行也不卡」：不做逐行联网校验，只丢空行、非英文行和批内重复。
 */
object BulkImport {

    data class Row(val en: String, val zh: String, val extra: String)

    private val EN_KEYS = listOf(
        "headword", "sentence_en", "phrase", "word", "en", "english", "英文", "单词", "短语", "句子"
    )
    private val ZH_KEYS = listOf(
        "zh_core", "sentence_zh", "zh_full", "zh", "translation", "chinese", "meaning",
        "中文", "中文释义", "释义", "翻译"
    )
    private val EXTRA_KEYS = listOf(
        "ipa_us", "ipa", "phonetic", "example_en", "音标", "例句"
    )

    fun parse(text: String): List<Row> {
        val body = text.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        val rawLines = body.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (rawLines.isEmpty()) return emptyList()

        // 有些词表（比如 ECDICT）的释义字段里带换行，被引号包着。
        // 按行读会被切断，先把引号数量为奇数的行和下一行拼回去。
        val lines = ArrayList<String>(rawLines.size)
        var pending: String? = null
        for (ln in rawLines) {
            val cur = if (pending == null) ln else "$pending $ln"
            if (cur.count { it == '"' } % 2 == 1) {
                pending = cur
            } else {
                lines.add(cur)
                pending = null
            }
        }
        pending?.let { lines.add(it) }

        val delim = pickDelimiter(lines.first())
        val head = headerIndex(lines.first(), delim)
        val from = if (head != null) 1 else 0

        val out = ArrayList<Row>(lines.size)
        val seen = HashSet<String>(lines.size)
        for (i in from until lines.size) {
            val cells = split(lines[i], delim)
            val enIdx = head?.get("en") ?: 0
            val zhIdx = head?.get("zh") ?: 1
            val extraIdx = head?.get("extra") ?: 2

            val en = cells.getOrNull(enIdx).orEmpty().trim().trim('"')
            if (en.isEmpty() || en.none { it.isLetter() }) continue
            if (!seen.add(en.lowercase())) continue

            val zh = cells.getOrNull(zhIdx).orEmpty().trim().trim('"')
            val extra = cells.getOrNull(extraIdx).orEmpty().trim().trim('"')
            out.add(Row(en, zh, extra))
        }
        return out
    }

    /** 第一行里出现次数最多的那个分隔符；一个都没有就是单列纯英文。 */
    private fun pickDelimiter(sample: String): Char {
        var best: Char = 0.toChar()
        var bestN = 0
        for (c in charArrayOf('\t', '|', ',', ';')) {
            val n = sample.count { it == c }
            if (n > bestN) {
                best = c
                bestN = n
            }
        }
        return best
    }

    private fun split(line: String, d: Char): List<String> {
        if (d == 0.toChar()) return listOf(line)
        val out = ArrayList<String>()
        val sb = StringBuilder()
        var inQuote = false
        for (ch in line) {
            when {
                ch == '"' -> inQuote = !inQuote
                ch == d && !inQuote -> {
                    out.add(sb.toString())
                    sb.setLength(0)
                }
                else -> sb.append(ch)
            }
        }
        out.add(sb.toString())
        return out
    }

    /** 第一行像表头就返回列名到下标的映射，否则返回 null（当普通数据行处理）。 */
    private fun headerIndex(sample: String, d: Char): Map<String, Int>? {
        val cells = split(sample, d).map { it.trim().trim('"').lowercase() }
        if (cells.size < 2) return null

        fun find(keys: List<String>): Int? {
            for (k in keys) {
                val i = cells.indexOf(k)
                if (i >= 0) return i
            }
            return null
        }

        val en = find(EN_KEYS) ?: return null
        val out = HashMap<String, Int>(4)
        out["en"] = en
        find(ZH_KEYS)?.let { out["zh"] = it }
        find(EXTRA_KEYS)?.let { out["extra"] = it }
        return out
    }
}
