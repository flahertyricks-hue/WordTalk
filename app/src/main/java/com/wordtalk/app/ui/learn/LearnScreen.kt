package com.wordtalk.app.ui.learn

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wordtalk.app.AppContainer
import com.wordtalk.app.data.WordEntity
import com.wordtalk.app.ui.components.ConsoleKeys
import com.wordtalk.app.ui.components.DuoSpec
import com.wordtalk.app.ui.components.KeyGlyph
import com.wordtalk.app.ui.components.WtConsole
import com.wordtalk.app.ui.theme.WT
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

/**
 * 学新词（2026-11-29 第二版）。
 *
 * 三条规则改自上一版：
 * · 答对不再要人按：正确就往下走，错的才停下等人看答案；
 * · ▼ 退回上一个词，回去看到的那个词如果已经答过，直接显示成绩，不重做；
 * · MENU 直接退回首页，页面上不再放"返回"两个字。
 */
private enum class Stage { REVEAL, QUIZ, DONE }

// 液晶屏配色：整页只用这几个色，不跟主题 token 走，这才是"一块屏"
private val LcdBg = androidx.compose.ui.graphics.Color(0xFFC9D2B8)
private val LcdInk = androidx.compose.ui.graphics.Color(0xFF2B3326)
private val LcdMid = androidx.compose.ui.graphics.Color(0xFF5A6650)
private val LcdDim = androidx.compose.ui.graphics.Color(0xFF8E987E)
private val LcdRev = androidx.compose.ui.graphics.Color(0xFF3A4334)

private data class Quiz(val options: List<String>, val answer: Int)

/**
 * 词性前缀（a. / n. / vt. / adj. / ad. / prep. …）不属于释义，混进选项里会变成
 * "B a. 有抱负的"这种半截东西，看着像背词典而不是背单词。
 */
private val POS_HEAD = Regex("^(?:[a-zA-Z]{1,5}\\.\\s*)+")

private fun shortZh(w: WordEntity): String =
    w.zhCore.split('；', ';', '/', '，', ',').firstOrNull()?.trim().orEmpty()
        .ifEmpty { w.zhCore }
        .replace(POS_HEAD, "")
        .trim()
        .ifEmpty { w.zhCore.trim() }

private fun buildQuizzes(
    word: WordEntity,
    pool: List<WordEntity>,
    seed: Int,
    n: Int = 3,
): List<Quiz> {
    val correct = shortZh(word)
    if (correct.isEmpty()) return emptyList()
    // 同一个词条在词库里可能有多个义项（lights = 灯 / 家畜的肺脏），
    // 只按 id 排会把这些同形义项当成干扰项——等于把"正确但没抽中的答案"放进选项里。
    // 另外释义互相包含的（"光" / "灯光"）也算重复，一并排掉。
    val distractors = pool.asSequence()
        .filter { it.id != word.id && !it.headword.equals(word.headword, ignoreCase = true) }
        .map { shortZh(it) }
        .filter { it.isNotEmpty() && it != correct && it.length in 1..8 }
        .filter { !correct.contains(it) && !it.contains(correct) }
        .distinct()
        .toList()
    if (distractors.isEmpty()) return emptyList()

    // 同一个词以前每次都出同一套题、同一个顺序，翻来覆去只有那三个干扰项。
    // 现在带一个本次会话的随机种子：进来一次换一套，但同一屏内重组不会换题。
    val rnd = Random(word.id * 31 + seed)
    return (0 until n).map {
        val wrong = distractors[rnd.nextInt(distractors.size)]
        val options = if (rnd.nextBoolean()) listOf(correct, wrong) else listOf(wrong, correct)
        Quiz(options, options.indexOf(correct))
    }
}

/** 三个词一组：看完三个再出题。 */
private const val BLOCK_SIZE = 3

private data class BlockQuestion(val word: WordEntity, val quiz: Quiz)

/**
 * 用同一组的三个词出一组题：
 * · 每个词各一道；
 * · 题目顺序打乱；
 * · 选项就是这三个词的释义（也打乱），所以三个选项都"看着眼熟"，
 *   必须真记住这个词对应的意思才选得对，比之前从邻居词里抓干扰项更狠。
 */
private fun buildBlockQuestions(
    words: List<WordEntity>,
    pool: List<WordEntity>,
    seed: Int,
): List<BlockQuestion> {
    if (words.isEmpty()) return emptyList()
    val rnd = Random(seed + words.first().id * 17)
    val meanings = words.map { shortZh(it) }
    return words.shuffled(rnd).map { w ->
        val correct = shortZh(w)
        var options = (listOf(correct) + meanings.filter { it != correct }).distinct()
        if (options.size < 2) {
            // 三个词释义完全撞车（或释义为空）时，退回邻居词兜底，别出"只有一个选项"的题
            val extra = buildQuizzes(w, pool.ifEmpty { words }, seed, n = 1).firstOrNull()
            if (extra != null) return@map BlockQuestion(w, extra)
        }
        options = options.shuffled(rnd)
        BlockQuestion(w, Quiz(options, options.indexOf(correct).coerceAtLeast(0)))
    }
}


@Composable
fun LearnScreen(
    container: AppContainer,
    review: Boolean = false,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val newCap = remember { container.prefs.newWordsPerDay() }

    // 2026-11-30：不再"从第 N 个往下学"，改成从全词表里随机抽没学过的词。
    // 学过的词已经在待复习里，这一页永远只给新词；退出再进也是新的一组，
    // 不会像以前那样一早上一万人都背同一个开头。
    // 一节 = 今天还剩多少个新词额度。额度是"每天累计"的：学完 8 个这一天就不再给新的，
    // 想接着背只能去复习；明天零点自然回满。所以 deck 里最多 newCap - 今天已学。
    val deck by produceState(emptyList<WordEntity>()) {
        value = runCatching {
            if (review) {
                // 复习模式：只取"到期"的词，取完还按到期先后排
                container.repo.dueWordList(limit = newCap.coerceAtLeast(1) * 3)
            } else {
                val left = container.repo.newWordsLeftToday(newCap)
                if (left == 0) emptyList() else container.repo.randomNewWords(left)
            }
        }.getOrDefault(emptyList())
    }

    var wi by remember { mutableIntStateOf(0) }
    var stage by remember { mutableStateOf(Stage.REVEAL) }
    var choice by remember { mutableIntStateOf(0) }
    var picked by remember { mutableStateOf<Int?>(null) }
    var qi by remember { mutableIntStateOf(0) }

    /**
     * 2026-11-30：改成"三个词一组"。
     * 先把这三个词挨个看一遍（每换一个词自动读一遍），三个都看完，
     * 再一口气出三道选择题：这三个词各一道，题目顺序打乱，选项就是这三个词的释义。
     */
    var blockStart by remember { mutableIntStateOf(0) }
    var blockEnd by remember { mutableIntStateOf(-1) }

    /** wordId -> 这个词这回答对了几题（0 / 1）。 */
    val results = remember { mutableStateMapOf<Int, Int>() }

    val hitsByWord = remember { mutableStateMapOf<Int, Int>() }

    // 本次会话的出题种子：同一节课里翻来覆去看到的是同一套干扰项，是以前的一个坑
    val quizSeed = remember { Random.nextInt(1, 999_983) }

    val word = deck.getOrNull(wi)

    // 干扰项：从目标词所在频段的邻居里随机取（只在同组词释义不够用时兜底）
    val nearby by produceState(emptyList<WordEntity>(), word?.freqRank) {
        val rank = word?.freqRank ?: 0
        value = runCatching { container.repo.neighbourPool(rank) }.getOrDefault(emptyList())
    }

    val blockWords = remember(deck, blockStart, blockEnd) {
        if (blockEnd in blockStart until deck.size) {
            deck.subList(blockStart, blockEnd + 1).toList()
        } else {
            emptyList()
        }
    }
    val blockQuestions = remember(blockWords, nearby, quizSeed) {
        buildBlockQuestions(blockWords, nearby, quizSeed)
    }
    val question = blockQuestions.getOrNull(qi)
    val quizWord = question?.word
    val quiz = question?.quiz
    val blockHits = blockWords.sumOf { hitsByWord[it.id] ?: 0 }

    // 例句里每个词的音标 / 词性 / 释义：给下面的"词—卡"对照图用
    val exampleTokens by produceState(emptyList<SentenceToken>(), word?.id) {
        val w = word
        if (w == null || w.exampleEn.isBlank()) {
            value = emptyList()
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            tokenizeSentence(w.exampleEn).map { raw ->
                val hit = runCatching { container.db.lookupToken(raw) }.getOrNull()
                SentenceToken(
                    display = raw,
                    ipa = hit?.word?.ipaUs?.trim('/').orEmpty(),
                    pos = hit?.word?.pos.orEmpty(),
                    zh = hit?.word
                        ?.let { shortZh(it) }
                        ?.substringBefore("（")
                        ?.substringBefore("(")
                        ?.trim()
                        .orEmpty(),
                )
            }
        }
    }

    // 换一个词就重新读一遍：第一次进来第一个词也自己读
    LaunchedEffect(wi, stage, word?.id) {
        val w = deck.getOrNull(wi)
        if (stage == Stage.REVEAL && w != null) {
            runCatching { container.tts.speak(w.headword) }
        }
    }

    fun enterWord(i: Int) {
        wi = i
        stage = Stage.REVEAL
        choice = 0
        picked = null
    }

    /** 把这些词的答题结果写进 FSRS + 日历日志。 */
    fun recordWord(w: WordEntity) {
        val h = hitsByWord[w.id] ?: 0
        results[w.id] = h
        scope.launch {
            runCatching {
                container.repo.recordDictation(
                    kind = "word",
                    ref = w.id,
                    accuracy = h.toFloat(),
                    hintUsed = false,
                    secondTry = false,
                )
                runCatching { container.db.addLearnLog(w.id, h, 1) }
            }
        }
    }

    /** 一组三道题答完 → 结算这一组。 */
    fun finishBlock() {
        blockWords.forEach { recordWord(it) }
        stage = Stage.DONE
        choice = 0
        picked = null
    }

    fun advanceQuestion() {
        if (qi < blockQuestions.lastIndex) {
            qi++
            choice = 0
            picked = null
        } else {
            finishBlock()
        }
    }

    // 答对自动往下走；答错要停住让人看正确答案
    LaunchedEffect(picked, qi, blockEnd) {
        val p = picked ?: return@LaunchedEffect
        if (quiz != null && p == quiz.answer) {
            delay(620)
            advanceQuestion()
        }
    }

    // 走完一组停在成绩页，等"确定"再走下一组
    fun commit() {
        container.haptics.light()
        when (stage) {
            Stage.REVEAL -> {
                val last = wi >= deck.lastIndex
                val full = wi - blockStart + 1 >= BLOCK_SIZE
                if (last || full) {
                    blockEnd = wi
                    stage = Stage.QUIZ
                    qi = 0
                    choice = 0
                    picked = null
                } else {
                    enterWord(wi + 1)
                }
            }

            Stage.QUIZ -> {
                if (quiz == null) {
                    finishBlock()
                } else if (picked == null) {
                    picked = choice
                    val w = quizWord
                    if (choice == quiz.answer) {
                        if (w != null) hitsByWord[w.id] = (hitsByWord[w.id] ?: 0) + 1
                        container.haptics.ok()
                    } else {
                        container.haptics.fail()
                    }
                } else {
                    advanceQuestion()
                }
            }

            Stage.DONE -> {
                val next = blockEnd + 1
                if (next <= deck.lastIndex) {
                    blockStart = next
                    blockEnd = -1
                    wi = next
                    qi = 0
                    choice = 0
                    picked = null
                    stage = Stage.REVEAL
                } else {
                    onBack()
                }
            }
        }
    }

    fun speakNow() {
        val w = word ?: return
        container.haptics.light()
        scope.launch { runCatching { container.tts.speak(w.headword) } }
    }

    /**
     * 答题时 ↑ ↓ 只挪选项光标，不换词；换词只走"确定"。
     */
    fun moveChoice(delta: Int) {
        val q = quiz ?: return
        if (picked != null) return
        val size = q.options.size.coerceAtLeast(1)
        val next = ((choice + delta) % size + size) % size
        if (next != choice) {
            choice = next
            container.haptics.soft()
        }
    }

    /**
     * 两颗键盘键，动作跟当前阶段走：
     *  看词：左"读"重读一遍，右"下一个"；
     *  做题：左"换选项"在 A/B/C 之间循环，右"确定"；
     *  结算：左"重听"最后一个词，右"下一组"。
     */
    val duoLeft = when (stage) {
        Stage.REVEAL -> DuoSpec("读", KeyGlyph.Speak) { speakNow() }
        Stage.QUIZ -> DuoSpec("换选项", KeyGlyph.Refresh) {
            if (picked == null) moveChoice(1)
        }
        Stage.DONE -> DuoSpec("重听", KeyGlyph.Speak) {
            val w = blockWords.lastOrNull() ?: return@DuoSpec
            container.haptics.light()
            scope.launch { runCatching { container.tts.speak(w.headword) } }
        }
    }
    val duoRight = when (stage) {
        Stage.REVEAL -> DuoSpec("下一个", KeyGlyph.Next) { commit() }
        Stage.QUIZ -> DuoSpec(
            if (picked == null) "确定" else "下一题",
            KeyGlyph.Confirm,
        ) { commit() }
        Stage.DONE -> DuoSpec("下一组", KeyGlyph.Next) { commit() }
    }

    val inQuizPick = stage == Stage.QUIZ && picked == null

    WtConsole(
        screen = {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // 屏内状态栏
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (deck.isEmpty()) "" else "${wi + 1}/${deck.size}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            color = LcdMid,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = when (stage) {
                                Stage.QUIZ -> "Q${qi + 1}/${blockQuestions.size}"
                                Stage.DONE -> "RESULT"
                                else -> "NEW"
                            },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            color = LcdMid,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            word == null -> EmptyBody(review = review)

                        stage == Stage.REVEAL -> RevealBody(word = word, onSpeak = { speakNow() }, tokens = exampleTokens)

                        stage == Stage.QUIZ && quiz != null -> QuizBody(
                            headword = quizWord?.headword ?: word.headword,
                            quiz = quiz,
                            choice = choice,
                            picked = picked,
                            onPick = { i ->
                                if (picked == null) {
                                    container.haptics.soft()
                                    choice = i
                                }
                            },
                        )

                            stage == Stage.DONE -> DoneBody(hits = blockHits, total = blockQuestions.size)

                            else -> EmptyBody()
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    // 屏内底部只留一条细状态行，像老 LCD 的 caption
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .background(LcdInk.copy(alpha = 0.06f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = when (stage) {
                                Stage.REVEAL -> "READ · NEXT"
                                Stage.QUIZ -> if (picked == null) "CYCLE · OK" else "OK · NEXT"
                                Stage.DONE -> "NEXT GROUP"
                            },
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            letterSpacing = 0.5.sp,
                            color = LcdMid,
                        )
                    }
                }
            },
            onConfirm = { commit() },
            onListen = { speakNow() },
            onPrevOption = { if (inQuizPick) moveChoice(-1) },
            onNextOption = { if (inQuizPick) moveChoice(1) },
            onMenu = { onBack() },
            keys = ConsoleKeys.Duo,
            duoLeft = duoLeft,
            duoRight = duoRight,
        )
}

@Composable
private fun RevealBody(
    word: WordEntity,
    onSpeak: () -> Unit,
    tokens: List<SentenceToken> = emptyList(),
) {
    val size = when {
        word.headword.length <= 6 -> 52
        word.headword.length <= 10 -> 42
        else -> 34
    }
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 上半区保持原来的释义版式，垂直居中
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = word.headword,
                fontSize = size.sp,
                fontWeight = FontWeight.Black,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                letterSpacing = (-2).sp,
                color = LcdInk,
                modifier = Modifier
                    .clip(RoundedCornerShape(WT.RadiusMd))
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            )
            if (word.ipaUs.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "/${word.ipaUs.trim('/')}/",
                    fontSize = 15.sp,
                    color = LcdMid,
                    modifier = Modifier
                        .clip(RoundedCornerShape(WT.RadiusSm))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
            if (word.pos.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(text = word.pos, fontSize = 11.sp, color = LcdDim)
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = shortZh(word),
                fontSize = 21.sp,
                fontWeight = FontWeight.SemiBold,
                color = LcdInk,
                textAlign = TextAlign.Center,
            )
            if (word.exampleEn.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                // 例句回到原来：整句一行，下面接这句的中文
                Text(
                    text = word.exampleEn,
                    fontSize = 12.sp,
                    lineHeight = 19.sp,
                    color = LcdMid,
                    textAlign = TextAlign.Center,
                )
                if (word.exampleZh.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = word.exampleZh,
                        fontSize = 11.sp,
                        color = LcdDim,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        // 下半区：黑白俄罗斯方块，钉在屏幕最下面
        if (tokens.isNotEmpty()) {
            WordTetris(tokens = tokens)
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun QuizBody(
    headword: String,
    quiz: Quiz,
    choice: Int,
    picked: Int?,
    onPick: (Int) -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = headword,
            fontSize = 36.sp,
            fontWeight = FontWeight.Black,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
            letterSpacing = (-1.5).sp,
            color = LcdInk,
        )
        Spacer(Modifier.height(6.dp))
        Text(text = "它是什么意思", fontSize = 12.sp, color = LcdDim)
        Spacer(Modifier.height(22.dp))

        quiz.options.forEachIndexed { i, text ->
            val isPicked = picked == i
            val isAnswer = picked != null && quiz.answer == i
            val border = when {
                isAnswer -> LcdInk
                isPicked -> LcdInk
                choice == i -> LcdInk
                else -> LcdDim
            }
            val bg = when {
                isAnswer -> LcdRev
                isPicked -> LcdRev.copy(alpha = 0.5f)
                choice == i -> LcdRev
                else -> androidx.compose.ui.graphics.Color.Transparent
            }
            val fg = if (choice == i || isAnswer) LcdBg else LcdInk
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(bg)
                    .border(
                        1.5.dp,
                        border,
                        RoundedCornerShape(4.dp),
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = ('A' + i).toString(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    color = fg,
                    modifier = Modifier.padding(start = 16.dp, end = 14.dp),
                )
                Text(
                    text = text,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = fg,
                )
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun DoneBody(hits: Int, total: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = if (total == 0) "看过" else "$hits / $total",
            fontSize = 44.sp,
            fontWeight = FontWeight.Black,
            color = if (total > 0 && hits == total) WT.Accent else WT.Text,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = when {
                total == 0 -> "这个词先看一眼"
                hits == total -> "记住了"
                hits >= total / 2 -> "差一点，还会再见"
                else -> "这个要重点记"
            },
            fontSize = 13.sp,
            color = LcdMid,
        )
    }
}

@Composable
private fun EmptyBody(review: Boolean = false) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            if (review) "没有到期的词" else "今天的词都学完了",
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = LcdInk,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (review) "按 MENU 回首页，学几个新词" else "在设置里把每天新词数调大一点",
            fontSize = 12.sp,
            color = LcdMid,
        )
    }
}

@Composable
private fun HintRow(
    stage: Stage,
    picked: Int?,
    quiz: Quiz?,
    hits: Int,
    total: Int,
    autoNext: Boolean,
) {
    val text = when (stage) {
        Stage.REVEAL -> "读一遍，按确定继续"
        Stage.QUIZ -> when {
            picked == null -> "选一个，按确定"
            picked == quiz?.answer -> "对了"
            else -> "正确答案是 " + (quiz?.options?.getOrNull(quiz?.answer ?: 0) ?: "")
        }

        Stage.DONE -> when {
            total > 0 && hits == total -> "全对"
            autoNext -> "下一个马上来"
            else -> "按中间，去下一个"
        }
    }
    val color = when {
        stage == Stage.QUIZ && picked != null && picked == quiz?.answer -> WT.Green
        stage == Stage.QUIZ && picked != null -> WT.Red
        else -> WT.SubDim
    }
    Text(
        text = text,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = color,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

