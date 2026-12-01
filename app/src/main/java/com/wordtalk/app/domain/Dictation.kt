package com.wordtalk.app.domain

/**
 * 听写判定：按“词”比对，而不是按字符。
 *
 * 为什么必须按词：
 *  - 第 1 本是整句（Good morning. / How much is this?），用户会用词为单位思考；
 *  - 逐字符比对会把 “a” 漏打判成整句 0 分，也会把 “the → teh” 与 “cat → dog” 判成同一档错误。
 *
 * v2 修正（用户实测反馈：`What's your name?` 打 `what is your name` 只得 50 分）：
 *  1) 缩略形式不再被“一刀切”当成一个假单词。`What's` 会同时接受三种写法：
 *     `what's` / `whats` / `what is`；反向也成立（原句 `do not`，你写 `don't` 也算对）。
 *     做法是给原句和输入各生成若干“等价写法”，取最高分，而不是只比对一种写法。
 *  2) 对齐回溯优先吃“完全相同的词”，避免 `your` 被错配到 `is` 这种错位。
 *  3) 分母改成“原句词数”：多打一个词不再因为分母变大而二次扣分，只在明显灌水时才罚。
 *  4) `要重点记` 只列“该写没写对”的原句词，不再把 `what / whats` 同时列出来自相矛盾。
 */
object Dictation {

    enum class SlotStatus { OK, NEAR, WRONG, MISSING, EXTRA }

    data class TokenDiff(
        val expected: String?,
        val got: String?,
        val status: SlotStatus,
    )

    data class Result(
        val tokens: List<TokenDiff>,
        val total: Int,
        val correct: Int,
        val accuracy: Float,
        val hintPenalty: Int,
        val score: Int,
        val passed: Boolean,
        val weakWords: List<String>,
        /** 多打出来的词，单独列出，不混进“要重点记”。 */
        val extraWords: List<String> = emptyList(),
        /** 判分用的等价写法与原句不同时给的说明（例如缩略形式）。 */
        val note: String? = null,
    ) {
        val perfect: Boolean get() = correct == total && extraWords.isEmpty()
    }

    private val PUNCT = Regex("\\p{Punct}")
    private val CJK_NOISE = Regex("[，。、；：？！“”‘’《》（）—…·]")
    private val SPACES = Regex("\\s+")

    /** 只保留撇号的切词：`What's` 要保住那个撇号，才能判断“原文是不是缩略写法”。 */
    private fun rawTokens(text: String): List<String> =
        text.replace('’', '\'')
            .replace('‘', '\'')
            .replace('`', '\'')
            .lowercase()
            .replace(CJK_NOISE, " ")
            .replace(PUNCT) { m -> if (m.value == "'") "'" else " " }
            .replace(SPACES, " ")
            .trim()
            .split(' ')
            .filter { it.isNotEmpty() }

    /** 去掉撇号后的词形 —— 提示、骨架、对外展示仍用这个形态。 */
    fun normalize(text: String): List<String> = rawTokens(text).map { it.replace("'", "") }

    /** 常见缩略形式的展开表。只有原文真的带撇号时才会展开，避免误拆 its / were / well。 */
    private val EXPAND: Map<String, List<String>> = mapOf(
        "whats" to listOf("what", "is"),
        "thats" to listOf("that", "is"),
        "theres" to listOf("there", "is"),
        "heres" to listOf("here", "is"),
        "wheres" to listOf("where", "is"),
        "whos" to listOf("who", "is"),
        "hows" to listOf("how", "is"),
        "hes" to listOf("he", "is"),
        "shes" to listOf("she", "is"),
        "its" to listOf("it", "is"),
        "im" to listOf("i", "am"),
        "ive" to listOf("i", "have"),
        "youre" to listOf("you", "are"),
        "youve" to listOf("you", "have"),
        "youll" to listOf("you", "will"),
        "youd" to listOf("you", "would"),
        "weve" to listOf("we", "have"),
        "theyre" to listOf("they", "are"),
        "theyve" to listOf("they", "have"),
        "theyll" to listOf("they", "will"),
        "theyd" to listOf("they", "would"),
        "dont" to listOf("do", "not"),
        "doesnt" to listOf("does", "not"),
        "didnt" to listOf("did", "not"),
        "isnt" to listOf("is", "not"),
        "arent" to listOf("are", "not"),
        "wasnt" to listOf("was", "not"),
        "werent" to listOf("were", "not"),
        "couldnt" to listOf("could", "not"),
        "wouldnt" to listOf("would", "not"),
        "shouldnt" to listOf("should", "not"),
        "mustnt" to listOf("must", "not"),
        "hasnt" to listOf("has", "not"),
        "havent" to listOf("have", "not"),
        "hadnt" to listOf("had", "not"),
        "wont" to listOf("will", "not"),
        "lets" to listOf("let", "us"),
        "oclock" to listOf("o", "clock"),
    )

    /** 同一个缩略形式有多种合法拆法（can't = can not / cannot），逐个试，取最高分。 */
    private val EXPAND_ALT: Map<String, List<List<String>>> = mapOf(
        "cant" to listOf(listOf("can", "not"), listOf("cannot")),
    )

    /** 单数缩写形态：`cannot` 与 `can't` 互通。 */
    private val SINGLE_ALIAS: Map<String, String> = mapOf("cannot" to "cant")

    /** 反向合并表：原句写全（do not），你写缩略（don't）也算对。会撞正常单词的组合排除掉。 */
    private val AMBIGUOUS = setOf("were", "well", "wed", "ill", "id", "shell", "hell")

    private val COLLAPSE: Map<String, String> = buildMap {
        for ((merged, parts) in EXPAND) {
            if (parts.size != 2) continue
            if (merged in AMBIGUOUS) continue
            put("${parts[0]} ${parts[1]}", merged)
        }
    }

    /**
     * 只有“对方真的写了缩略形式”时才允许双向折叠。
     * 否则 `Its color is red.` 会被 `it is color is red` 蒙到满分——那是真错，不能给过。
     */
    private val CONTRACTION_FORMS: Set<String> =
        (EXPAND.keys + EXPAND_ALT.keys + SINGLE_ALIAS.keys) - AMBIGUOUS - setOf("its")

    private fun looksContracted(raw: List<String>): Boolean =
        raw.any { it.contains('\'') || it.replace("'", "") in CONTRACTION_FORMS }

    /** 生成一段文本的所有等价写法（保持原序，去重，限长）。 */
    fun variants(text: String, allowCollapse: Boolean = true): List<List<String>> {
        val raw = rawTokens(text)
        val base = raw.map { it.replace("'", "") }
        val optionSets = raw.map { t ->
            val key = t.replace("'", "")
            if (t.contains('\'')) {
                EXPAND_ALT[key] ?: EXPAND[key]?.let { listOf(it) } ?: listOf(listOf(key))
            } else {
                listOf(listOf(key))
            }
        }
        val expanded = cartesian(optionSets, limit = 4)

        val out = mutableListOf<List<String>>()
        fun add(v: List<String>?) {
            if (v != null && v.isNotEmpty() && out.none { it == v }) out.add(v)
        }
        add(base)
        expanded.forEach { add(it) }
        if (allowCollapse) {
            add(collapse(base))
            expanded.forEach { add(collapse(it)) }
        }
        return out.take(6)
    }

    private fun cartesian(optionSets: List<List<List<String>>>, limit: Int): List<List<String>> {
        var acc: List<List<String>> = listOf(emptyList())
        for (opts in optionSets) {
            val next = ArrayList<List<String>>()
            for (prefix in acc) {
                for (alt in opts) {
                    if (next.size >= limit) break
                    next.add(prefix + alt)
                }
            }
            acc = next
        }
        return acc
    }

    private fun collapse(words: List<String>): List<String>? {
        var changed = false
        val out = ArrayList<String>(words.size)
        var i = 0
        while (i < words.size) {
            val single = SINGLE_ALIAS[words[i]]
            if (single != null) {
                out.add(single); changed = true; i++; continue
            }
            if (i + 1 < words.size) {
                val merged = COLLAPSE["${words[i]} ${words[i + 1]}"]
                if (merged != null) {
                    out.add(merged); changed = true; i += 2; continue
                }
            }
            out.add(words[i]); i++
        }
        return if (changed) out else null
    }

    fun check(
        expected: String,
        typed: String,
        hintCost: Int = 0,
    ): Result {
        // 谁写了缩略形式，就允许对方那一侧折叠回去；两边都是普通写法时不许折叠，避免 its→it is 蒙分
        val expForms = variants(expected, allowCollapse = looksContracted(rawTokens(typed)))
        val gotForms = variants(typed, allowCollapse = looksContracted(rawTokens(expected)))
        val baseExp = normalize(expected)

        var best: Result? = null
        var bestExp: List<String> = baseExp
        for (exp in expForms) {
            for (got in gotForms) {
                val r = compare(exp, got, hintCost)
                if (best == null || better(r, best)) {
                    best = r
                    bestExp = exp
                }
            }
        }
        val r = best ?: compare(baseExp, normalize(typed), hintCost)
        val note = if (r.score >= 100 && bestExp != baseExp) {
            "缩略形式算对（${bestExp.joinToString(" ")}）"
        } else {
            null
        }
        return r.copy(note = note)
    }

    /** 分数优先；同分时取“差异项更少”的写法，避免把正确的写法报成一堆错词。 */
    private fun better(a: Result, b: Result): Boolean {
        if (a.score != b.score) return a.score > b.score
        val da = a.tokens.count { it.status != SlotStatus.OK }
        val db = b.tokens.count { it.status != SlotStatus.OK }
        return da < db
    }

    private fun compare(exp: List<String>, got: List<String>, hintCost: Int): Result {
        val tokens = align(exp, got)
        var weighted = 0.0
        var correct = 0
        for (t in tokens) {
            when (t.status) {
                SlotStatus.OK -> { weighted += 1.0; correct++ }
                SlotStatus.NEAR -> weighted += 0.6
                else -> Unit
            }
        }
        val extraCount = tokens.count { it.status == SlotStatus.EXTRA }
        // 允许少量口语填充词（I like it / I really like it），明显灌水才罚
        val freeExtra = maxOf(1, exp.size / 3)
        val extraPenalty = maxOf(0, extraCount - freeExtra) * 0.4
        val denom = maxOf(exp.size, 1)
        val accuracy = ((weighted - extraPenalty) / denom).toFloat().coerceIn(0f, 1f)
        val raw = (accuracy * 100).toInt()
        val score = (raw - hintCost).coerceIn(0, 100)
        val weak = tokens
            .filter { it.status == SlotStatus.WRONG || it.status == SlotStatus.NEAR || it.status == SlotStatus.MISSING }
            .mapNotNull { it.expected }
            .distinct()
        val extra = tokens
            .filter { it.status == SlotStatus.EXTRA }
            .mapNotNull { it.got }
            .distinct()

        return Result(
            tokens = tokens,
            total = exp.size,
            correct = correct,
            accuracy = accuracy,
            hintPenalty = hintCost,
            score = score,
            passed = score >= 80 && tokens.none { it.status == SlotStatus.MISSING },
            weakWords = weak,
            extraWords = extra,
        )
    }

    /** 编辑距离回溯对齐（Needleman-Wunsch，代价 1/1/1）。 */
    private fun align(expected: List<String>, got: List<String>): List<TokenDiff> {
        val n = expected.size
        val m = got.size
        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in 0..n) dp[i][0] = i
        for (j in 0..m) dp[0][j] = j
        for (i in 1..n) {
            for (j in 1..m) {
                val cost = if (expected[i - 1] == got[j - 1]) 0 else 1
                dp[i][j] = minOf(
                    dp[i - 1][j - 1] + cost,
                    dp[i - 1][j] + 1,
                    dp[i][j - 1] + 1,
                )
            }
        }

        val out = ArrayList<TokenDiff>()
        var i = n
        var j = m
        while (i > 0 || j > 0) {
            if (i > 0 && j > 0 && expected[i - 1] == got[j - 1]) {
                // 完全相同的词优先吃掉：以前这里会因为 dp 平手把 your 配给 is
                out.add(TokenDiff(expected[i - 1], got[j - 1], SlotStatus.OK))
                i--; j--
                continue
            }
            when {
                i > 0 && j > 0 -> {
                    val e = expected[i - 1]
                    val g = got[j - 1]
                    if (dp[i][j] == dp[i - 1][j - 1] + 1) {
                        out.add(
                            TokenDiff(
                                expected = e,
                                got = g,
                                status = if (editDistance(e, g) <= 1) SlotStatus.NEAR else SlotStatus.WRONG,
                            )
                        )
                        i--; j--
                    } else if (dp[i][j] == dp[i - 1][j] + 1) {
                        out.add(TokenDiff(e, null, SlotStatus.MISSING)); i--
                    } else {
                        out.add(TokenDiff(null, g, SlotStatus.EXTRA)); j--
                    }
                }
                i > 0 -> { out.add(TokenDiff(expected[i - 1], null, SlotStatus.MISSING)); i-- }
                else -> { out.add(TokenDiff(null, got[j - 1], SlotStatus.EXTRA)); j-- }
            }
        }
        return out.reversed()
    }

    fun editDistance(a: String, b: String): Int {
        if (a == b) return 0
        val prev = IntArray(b.length + 1) { it }
        val cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(prev[j - 1] + cost, prev[j] + 1, cur[j - 1] + 1)
            }
            System.arraycopy(cur, 0, prev, 0, cur.size)
        }
        return prev[b.length]
    }

    /**
     * 四级提示，逐级扣分。设计意图：提示必须“有成本”，否则用户会一路点提示，
     * 形成“看着答案打对”的假掌握。
     */
    enum class Hint(val level: Int, val cost: Int, val label: String) {
        FIRST_LETTER(1, 5, "给出首字母"),
        WORD_COUNT(2, 10, "给出有几个词"),
        BLANKS(3, 20, "给出字母骨架 t_ _k"),
        ANSWER(4, 40, "直接看答案"),
    }

    /** 第 3 级提示：只露首字母和长度。 */
    fun skeleton(words: List<String>): String = words.joinToString(" ") { w ->
        if (w.isEmpty()) w
        else buildString {
            append(w.first())
            repeat(w.length - 1) { append('_') }
        }
    }
}
