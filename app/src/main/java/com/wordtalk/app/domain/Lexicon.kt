package com.wordtalk.app.domain

import java.util.Locale

/**
 * 释义清洗层：ECDICT 的 zh_core / zh_full 里混着 `[计]` `[医]` 这类领域标记，
 * 还有一批虚词（as、the、of…）的首义对不上中文直觉。所有界面在显示前统一过这里。
 */
object Lexicon {

    /** 高频虚词的人工义项——ECDICT 给 as 的首义是「同样地」，中文根本反推不出来。 */
    private val OVERRIDE = mapOf(
        "as" to "作为；当作 / 像…一样；当…时",
        "the" to "这个；那个（定冠词）",
        "a" to "一个（不定冠词）",
        "an" to "一个（不定冠词）",
        "of" to "…的；属于",
        "to" to "到；向（不定式符号）",
        "in" to "在…里；在…期间",
        "on" to "在…上面；关于",
        "at" to "在（某处／某时）",
        "by" to "被；通过；在…旁边",
        "for" to "为了；给；持续（多久）",
        "with" to "和…一起；用（工具）",
        "from" to "从；来自",
        "that" to "那个（引导从句）",
        "this" to "这个",
        "it" to "它",
        "is" to "是（be 的第三人称单数）",
        "are" to "是（be 的复数／第二人称）",
        "was" to "是（be 的过去式）",
        "were" to "是（be 的过去式复数）",
        "be" to "是；存在",
        "do" to "做（也作助动词）",
        "does" to "做（第三人称单数）",
        "did" to "做了（过去式）",
        "have" to "有",
        "has" to "有（第三人称单数）",
        "had" to "有过（过去式）",
        "will" to "将；会",
        "would" to "会（委婉／虚拟）",
        "can" to "能；可以",
        "could" to "能（过去式／委婉）",
        "should" to "应该",
        "may" to "可能；可以",
        "might" to "也许",
        "must" to "必须",
        "not" to "不",
        "no" to "不；没有",
        "and" to "和；并且",
        "or" to "或者",
        "but" to "但是",
        "if" to "如果",
        "so" to "所以；这么",
        "than" to "比",
        "then" to "然后；那时",
        "there" to "那里；有（there be）",
        "here" to "这里",
        "when" to "什么时候；当…时",
        "what" to "什么",
        "who" to "谁",
        "how" to "怎么；如何",
        "why" to "为什么",
        "where" to "哪里",
        "which" to "哪一个",
        "because" to "因为",
        "while" to "当…时；然而",
        "about" to "关于；大约",
        "up" to "向上",
        "down" to "向下",
        "out" to "出去；向外",
        "off" to "离开；关掉",
        "again" to "再一次",
        "still" to "仍然",
        "just" to "刚刚；只是",
        "only" to "只；仅仅",
        "very" to "非常",
        "too" to "也；太",
        "also" to "也",
        "more" to "更多",
        "most" to "最多；大多数",
    )

    private val BRACKET = Regex("\\[[^\\]]*\\]")
    private val SPACES = Regex("\\s+")
    /** 段首的英文/词性前缀：`ermine 貂`、`n. 一看`、`vt.&vi. 得到` 都要剥掉。 */
    private val SEG_PREFIX_EN = Regex("^[A-Za-z][A-Za-z&.'’\\- ]*")
    private val HAN = 0x4E00..0x9FFF

    private fun hasHan(s: String) = s.any { it.code in HAN }

    /**
     * 去掉领域标记，取前两个中文义项。
     * "adv. 同样地，例如 / prep. 作为，当作 / [计] …" → "adv. 同样地，例如；prep. 作为，当作"
     */
    fun clean(raw: String): String {
        if (raw.isBlank()) return ""
        val flat = raw.replace('\n', ' ')
            .replace("\r", " ")
            .replace(BRACKET, " ")
            .replace(SPACES, " ")
            .trim()
        val segs = flat.split(" / ", "/", "；", ";")
            .map { it.trim().trim(',', '，', '。').replace(", ", "，").replace(",", "，") }
            // 少数词条把英文原形塞进了中文义（"ermine 貂"），开头的拉丁串直接剥掉
            .map { SEG_PREFIX_EN.replace(it, "").trim().trim('，', ',', '。', ' ', '：', ':', '；') }
            .map { it.replace(SPACES, " ") }
            .filter { it.isNotEmpty() }
        val zh = segs.filter { hasHan(it) }
        val picked = (if (zh.isNotEmpty()) zh else segs).take(2)
        val out = picked.joinToString("；")
        return if (out.isBlank()) flat else out
    }

    /** 卡片正面那一句：先查人工义项，其次清洗后的核心义。 */
    fun front(headword: String, zhCore: String, zhFull: String): String {
        OVERRIDE[headword.trim().lowercase(Locale.US)]?.let { return it }
        val core = clean(zhCore)
        if (core.isNotBlank()) return core
        val full = clean(zhFull)
        return if (full.isNotBlank()) full else zhFull.trim()
    }

    /** 卡片下方的小字副义：和正面重复就不显示。 */
    fun secondary(headword: String, zhCore: String, zhFull: String): String? {
        if (OVERRIDE.containsKey(headword.trim().lowercase(Locale.US))) return null
        val full = clean(zhFull)
        val front = front(headword, zhCore, zhFull)
        if (full.isBlank()) return null
        if (full == front) return null
        if (full.startsWith(front)) {
            val rest = full.removePrefix(front).trim('；', ' ', '/')
            return rest.ifBlank { null }
        }
        // 正面那几个义项如果副义里基本都有，就是重复，不再显示
        if (overlap(front, full) >= 0.8f) return null
        return full
    }

    private fun overlap(a: String, b: String): Float {
        val ha = a.filter { it.code in HAN }.toSet()
        if (ha.isEmpty()) return 0f
        val hb = b.filter { it.code in HAN }.toSet()
        return ha.count { it in hb }.toFloat() / ha.size
    }

    /** 词性显示：ECDICT 的 pos 字段常是 "prep" 这类缩写，统一转小写。 */
    fun pos(raw: String): String {
        val p = raw.trim().lowercase(Locale.US)
        return when {
            p.isEmpty() -> ""
            p.length > 12 -> p.take(0) // 异常长的字段不要
            else -> p
        }
    }
}
