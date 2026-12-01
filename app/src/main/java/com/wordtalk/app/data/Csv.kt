package com.wordtalk.app.data

/**
 * 极简 CSV 解析：支持双引号包裹、字段内逗号、"" 转义。
 * 词库由 Python 流水线生成，列数固定，这里只做读入不做类型推断。
 */
internal object Csv {

    fun parse(text: String): List<List<String>> {
        val rows = ArrayList<List<String>>()
        var field = StringBuilder()
        var row = ArrayList<String>()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                inQuotes && c == '"' && i + 1 < text.length && text[i + 1] == '"' -> {
                    field.append('"'); i++
                }
                c == '"' -> inQuotes = !inQuotes
                !inQuotes && c == ',' -> {
                    row.add(field.toString()); field = StringBuilder()
                }
                !inQuotes && (c == '\n' || c == '\r') -> {
                    if (c == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    row.add(field.toString()); field = StringBuilder()
                    if (row.any { it.isNotEmpty() }) rows.add(row)
                    row = ArrayList()
                }
                else -> field.append(c)
            }
            i++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) {
            row.add(field.toString())
            if (row.any { it.isNotEmpty() }) rows.add(row)
        }
        return rows
    }
}

/** 带表头映射的行访问器，避免按列号硬取导致错位。 */
internal class Row(private val header: Map<String, Int>, private val cols: List<String>) {
    fun str(name: String, default: String = ""): String {
        val idx = header[name] ?: return default
        return cols.getOrNull(idx)?.trim() ?: default
    }

    fun int(name: String, default: Int = 0): Int =
        str(name).toIntOrNull() ?: default

    fun required(name: String): String =
        str(name).ifEmpty { error("CSV 缺少必填字段 $name，行内容：$cols") }
}

internal fun List<List<String>>.withHeader(): List<Row> {
    if (isEmpty()) return emptyList()
    val header = first().mapIndexed { i, name -> name.trim() to i }.toMap()
    return drop(1).map { Row(header, it) }
}
