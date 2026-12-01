package com.wordtalk.app.ui.session

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wordtalk.app.AppContainer
import com.wordtalk.app.data.Db
import com.wordtalk.app.data.Prefs
import com.wordtalk.app.data.WordEntity
import com.wordtalk.app.domain.Lexicon
import com.wordtalk.app.ui.components.Bar
import com.wordtalk.app.ui.components.Hairline
import com.wordtalk.app.ui.components.Pill
import com.wordtalk.app.ui.components.WIcon
import com.wordtalk.app.ui.components.WIconView
import com.wordtalk.app.ui.dictation.DictationScreen
import com.wordtalk.app.ui.quiz.MatchQuizScreen
import com.wordtalk.app.ui.quiz.MatchQuizWord
import androidx.compose.ui.window.Dialog
import com.wordtalk.app.ui.theme.WT
import kotlinx.coroutines.launch
import com.wordtalk.app.ui.components.rememberSay

/** 例句里点中的词：原文 token + 命中词条 + 变形说明（smoking → smoke）。 */
private data class Pick(val token: String, val word: WordEntity?, val note: String?)

private data class Item(
    val id: Int,
    val main: String,
    val zh: String,
    val extra: String,
    val ipa: String,
    val pos: String,
    val level: String,
    val exampleEn: String,
    val exampleZh: String,
    val review: Boolean = false,
    /** 这张卡是「错题回炉」补进来的第二次机会。 */
    val retry: Boolean = false,
)

private val ACCENT = WT.Blue

/** 一轮最多多少张卡：复习优先占位，新词按用户配额补进来。 */
private const val ROUND_SIZE = 24

/** 同一轮里，错题最多回炉几遍；走完还没对就放行到明天。 */
private const val MAX_RETRY = 2

/**
 * 学习流：一次一张卡，读一遍 → 默写 → 写对才记进 FSRS。
 * 一轮 = 到期词优先占位 + 用户设定的新词配额（默认 8 个/天，首页当场可调）。
 *
 * 错题闭环：默写写错的、点了「不认识」的、配对局点错的词，全部记进 wrong；
 * 一轮走完立刻把这些词再补一遍（回炉，最多 MAX_RETRY 遍）。
 * 错的词按短间隔（HARD / AGAIN）排进 FSRS，第二天会自己回到待复习里。
 */
@Composable
fun SessionScreen(
    container: AppContainer,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    // 点一下就朗读：轻震 + 系统 TTS，缺语音包时给提示
    val say = rememberSay(container)

    var items by remember { mutableStateOf<List<Item>>(emptyList()) }
    var index by remember { mutableStateOf(0) }
    var learned0 by remember { mutableStateOf(0) }
    var total by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var dictating by remember { mutableStateOf<Item?>(null) }
    var picked by remember { mutableStateOf<Pick?>(null) }

    var learnedNow by remember { mutableStateOf(0) }
    var firstTryCount by remember { mutableStateOf(0) }
    var skipped by remember { mutableStateOf(0) }
    var askExit by remember { mutableStateOf(false) }
    // 再来一轮：值一变就重新取词并清空本轮统计。
    var round by remember { mutableStateOf(0) }

    /** 本轮出过错的词 id（默写写错 / 点了不认识 / 配对点错），写对即移除。 */
    var wrong by remember { mutableStateOf(listOf<Int>()) }
    /** 已经回炉过几遍。 */
    var retried by remember { mutableStateOf(0) }
    /** 回炉一共补了几张卡、其中这一次写对了几张。 */
    var retryTotal by remember { mutableStateOf(0) }
    var retryFixed by remember { mutableStateOf(0) }
    /** 首轮有多少张卡（结算页「学了 N 个」用它，不含回炉补的卡）。 */
    var firstRoundSize by remember { mutableStateOf(0) }

    /** 本轮真正默写通过的词，按先后顺序；每到 10 个就抽最近 10 个出一局配对。 */
    var passed by remember { mutableStateOf(listOf<Item>()) }
    var quiz by remember { mutableStateOf<List<Item>?>(null) }

    LaunchedEffect(round) {
        index = 0
        skipped = 0
        firstTryCount = 0
        learnedNow = 0
        passed = emptyList()
        quiz = null
        picked = null
        wrong = emptyList()
        retried = 0
        retryTotal = 0
        retryFixed = 0
        loading = true

        learned0 = runCatching { container.db.countLearned("write") }.getOrDefault(0)
        total = runCatching { container.db.countWords() }.getOrDefault(0)

        val newCap = runCatching { container.prefs.newWordsPerDay() }.getOrDefault(Prefs.DEFAULT_NEW)
        val now = System.currentTimeMillis()
        val reviewQuota = (ROUND_SIZE - newCap).coerceAtLeast(0)
        val due = runCatching { container.db.dueEntries(now, "write", ROUND_SIZE) }
            .getOrDefault(emptyList()).filter { it.first == "word" }.map { it.second }
        val takeDue = due.take(reviewQuota)
        // 到期欠账多时，新词减半，把位置让给复习。
        val capNow = if (due.size > reviewQuota && newCap > 0) (newCap / 2).coerceAtLeast(1) else newCap
        val fresh = runCatching { container.db.unlearnedWordIds(capNow * 2 + 6) }.getOrDefault(emptyList())
        // 新词之间没有先后之分，打乱一下，免得每轮开场都是同样的几个词。
        val takeNew = fresh.take(capNow).shuffled()
        val ids = (takeDue + takeNew).distinct().take(ROUND_SIZE)
        val dueSet = takeDue.toSet()

        items = ids.mapNotNull { id ->
            container.repo.word(id)?.let {
                Item(
                    id = id,
                    main = it.headword,
                    zh = Lexicon.front(it.headword, it.zhCore, it.zhFull),
                    extra = Lexicon.secondary(it.headword, it.zhCore, it.zhFull).orEmpty(),
                    ipa = it.ipaUs,
                    pos = Lexicon.pos(it.pos),
                    level = it.level,
                    exampleEn = it.exampleEn,
                    exampleZh = it.exampleZh,
                    review = id in dueSet,
                )
            }
        }
        firstRoundSize = items.size
        loading = false
    }

    // 一轮走完 → 把这一轮出过错的词单独再过一遍（最多 MAX_RETRY 遍）。
    LaunchedEffect(index, items.size, wrong.size, retried) {
        if (items.isNotEmpty() && index >= items.size && wrong.isNotEmpty() && retried < MAX_RETRY) {
            val extra = wrong.mapNotNull { id -> items.firstOrNull { it.id == id } }
            if (extra.isNotEmpty()) {
                retried += 1
                retryTotal += extra.size
                items = items + extra.map { it.copy(retry = true, review = false) }
            }
        }
    }

    val d = dictating
    if (d != null) {
        BackHandler { dictating = null }
        DictationScreen(
            container = container,
            kind = "word",
            refId = d.id,
            accent = ACCENT,
            onBack = { dictating = null },
            onPassed = { firstTry ->
                scope.launch {
                    runCatching {
                        container.repo.recordDictation(
                            kind = "word",
                            ref = d.id,
                            // 回炉写对只给 HARD（1 天）：今天补过一遍，明天还会再见到。
                            // EASY 只留给首轮一次写对。
                            accuracy = when {
                                d.retry -> 0.7f
                                firstTry -> 1.0f
                                else -> 0.85f
                            },
                            hintUsed = false,
                            secondTry = !firstTry,
                        )
                    }
                    if (d.retry) {
                        retryFixed += 1
                        wrong = wrong - d.id
                    } else {
                        if (firstTry) firstTryCount += 1 else wrong = wrong + d.id
                        learnedNow += 1
                    }
                    dictating = null
                    picked = null
                    index += 1
                    // 每学满 10 个词，当场用这 10 个词做一局「选择配对」（回炉的卡不算）
                    if (!d.retry) {
                        val newPassed = passed + d
                        passed = newPassed
                        if (newPassed.size % 10 == 0) {
                            quiz = newPassed.takeLast(10)
                        }
                    }
                }
            },
        )
        return
    }

    val quizWords = quiz
    if (quizWords != null) {
        BackHandler { quiz = null }
        MatchQuizScreen(
            words = quizWords.map { MatchQuizWord(it.id, it.main, it.zh) },
            onClose = { quiz = null },
            onDone = { quiz = null },
            // 配对点错的词也进回炉队列
            onWrong = { id -> if (id !in wrong) wrong = wrong + id },
            haptics = container.haptics,
        )
        return
    }

    if (askExit) {
        Dialog(onDismissRequest = { askExit = false }) {
            Column(
                modifier = Modifier
                    .width(292.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(WT.Card2),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 24.dp, bottom = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("现在退出？", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = WT.Text)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "这一轮还没学完，已学过的词会保留，但本轮进度不会记下来。",
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = WT.Sub,
                        textAlign = TextAlign.Center,
                    )
                }
                Hairline()
                Row(Modifier.height(48.dp)) {
                    Box(
                        Modifier.weight(1f).fillMaxHeight().clickable { askExit = false },
                        contentAlignment = Alignment.Center,
                    ) { Text("继续学", fontSize = 16.sp, color = WT.Blue) }
                    Box(Modifier.width(0.5.dp).fillMaxHeight().background(WT.Hair))
                    Box(
                        Modifier.weight(1f).fillMaxHeight().clickable { askExit = false; onBack() },
                        contentAlignment = Alignment.Center,
                    ) { Text("退出", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = WT.Red) }
                }
            }
        }
        BackHandler { askExit = false }
    }

    val item = items.getOrNull(index)
    val done = items.isNotEmpty() && index >= items.size
    Column(Modifier.fillMaxSize().background(WT.Bg)) {
        // 顶栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable {
                        if (items.isNotEmpty() && index < items.size) askExit = true else onBack()
                    },
                contentAlignment = Alignment.Center,
            ) {
                WIconView(WIcon.Back, WT.Text, size = 22.dp)
            }
            Spacer(Modifier.weight(1f))
            Text(
                if (done) "本轮结束" else "${(index + 1).coerceAtMost(items.size)} / ${items.size}",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = WT.Sub,
                fontFamily = FontFamily.Monospace,
            )
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                WIconView(WIcon.Check, WT.Green, size = 14.dp)
                Spacer(Modifier.width(4.dp))
                Text("写对 ${passed.size}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = WT.Green)
            }
        }

        // 本轮进度
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Bar(
                progress = if (items.isEmpty()) 0f else index.toFloat() / items.size,
                color = ACCENT,
                height = 4.dp,
            )
            Spacer(Modifier.height(8.dp))
            Row {
                Text(
                    "已学 ${learned0 + learnedNow} / 共 $total",
                    fontSize = 11.sp,
                    color = WT.Sub,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    if (skipped > 0) "跳过 $skipped" else "",
                    fontSize = 11.sp,
                    color = WT.Sub,
                )
            }
        }

        if (done) {
            Box(Modifier.weight(1f)) {
                FinishPane(
                    total = firstRoundSize,
                    learned = firstRoundSize - skipped,
                    firstTry = firstTryCount,
                    skipped = skipped,
                    retryTotal = retryTotal,
                    retryFixed = retryFixed,
                    wrongLeft = wrong.size,
                    retried = retried,
                    onAgain = { round += 1 },
                    onBack = onBack,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            return@Column
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(start = 20.dp, end = 20.dp, top = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            when {
                loading -> Text("正在准备这一轮…", fontSize = 13.sp, color = WT.Sub)
                items.isEmpty() -> EmptyHint()
                else -> AnimatedContent(
                    targetState = index,
                    modifier = Modifier.fillMaxWidth(),
                    transitionSpec = {
                        (slideInHorizontally(tween(240)) { it / 5 } + fadeIn(tween(240))) togetherWith
                            (slideOutHorizontally(tween(180)) { -it / 8 } + fadeOut(tween(180)))
                    },
                    label = "wordcard",
                ) { i ->
                    val cur = items.getOrNull(i)
                    if (cur != null) {
                        WordCard(
                            container = container,
                            item = cur,
                            picked = picked,
                            onPick = { picked = it },
                        )
                    }
                }
            }
        }

        if (item != null) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                SessionDots(index = index, total = items.size)
                Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "不认识",
                    fontSize = 13.sp,
                    color = WT.Sub,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            container.haptics.light()
                            picked = null
                            if (!item.retry) {
                                skipped += 1
                                learnedNow += 1
                                if (item.id !in wrong) wrong = wrong + item.id
                            }
                            // 没记住也要留一条记录：按 AGAIN 排到明天，
                            // 不能「点了不认识就悄悄消失」。
                            scope.launch {
                                runCatching {
                                    container.repo.recordDictation(
                                        kind = "word",
                                        ref = item.id,
                                        accuracy = 0.4f,
                                        hintUsed = false,
                                        secondTry = true,
                                    )
                                }
                            }
                            index += 1
                        }
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                )
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(WT.Card2)
                        .clickable { say(item.main, 1f) },
                    contentAlignment = Alignment.Center,
                ) {
                    WIconView(WIcon.Speaker, ACCENT, size = 20.dp)
                }
                Button(
                    onClick = {
                        container.haptics.light()
                        picked = null
                        dictating = item
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ACCENT),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                ) {
                    Text("记住了，去默写", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
            }
        }
    }
}

/** 一轮 24 个点，学过的变蓝，当前那颗半透明。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SessionDots(index: Int, total: Int) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        repeat(total) { i ->
            Box(
                Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            i < index -> WT.Blue
                            i == index -> WT.Blue.copy(alpha = 0.45f)
                            else -> WT.Hair.copy(alpha = 0.55f)
                        },
                    ),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordCard(
    // 默认值必须是裸 Modifier（Compose 约定），满宽放到使用处生效
    modifier: Modifier = Modifier,
    container: AppContainer,
    item: Item,
    picked: Pick?,
    onPick: (Pick) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val say = rememberSay(container)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(WT.Card)
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when {
                item.retry -> Pill("回炉", WT.Orange.copy(alpha = 0.18f), WT.Orange)
                item.review -> Pill("复习", ACCENT.copy(alpha = 0.16f), ACCENT)
                else -> Pill("新词", ACCENT.copy(alpha = 0.16f), ACCENT)
            }
            if (item.level.isNotBlank()) Pill(item.level, WT.Card2, WT.Sub)
            Spacer(Modifier.weight(1f))
            if (item.pos.isNotBlank()) Text(item.pos, fontSize = 11.sp, color = WT.Sub)
        }

        Spacer(Modifier.height(16.dp))
        // 单词整块可点：不用去找那个小喇叭，点词本身就读
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { say(item.main, 1f) }
                .padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                item.main,
                fontSize = 40.sp,
                lineHeight = 46.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.5).sp,
                textAlign = TextAlign.Center,
                color = WT.Text,
            )
            if (item.ipa.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(item.ipa, fontSize = 15.sp, color = WT.Sub, fontFamily = FontFamily.Serif)
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                WIconView(WIcon.Speaker, WT.Sub, size = 12.dp)
                Spacer(Modifier.width(4.dp))
                Text("点一下听发音", fontSize = 10.sp, color = WT.Sub.copy(alpha = 0.8f))
            }
        }

        Spacer(Modifier.height(18.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(WT.Hair.copy(alpha = 0.6f)),
        )
        Spacer(Modifier.height(18.dp))

        Text(
            item.zh,
            fontSize = 18.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            color = WT.Text,
            modifier = Modifier.fillMaxWidth(),
        )
        if (item.extra.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                item.extra,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                textAlign = TextAlign.Center,
                color = WT.Sub,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (item.exampleEn.isNotBlank()) {
            Spacer(Modifier.height(18.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(WT.Card2.copy(alpha = 0.55f))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("例句 · 点任一词查它", fontSize = 10.sp, letterSpacing = 0.6.sp, color = WT.Sub)
                FlowRow(
                    horizontalArrangement = Arrangement.Start,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    sentenceTokens(item.exampleEn).forEach { (text, isWord) ->
                        if (isWord) {
                            Text(
                                text,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ACCENT,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        scope.launch {
                                            val hit = runCatching { container.db.lookupToken(text) }.getOrNull()
                                            onPick(Pick(text, hit?.word, hit?.note))
                                        }
                                        say(text, 1f)
                                    }
                                    .padding(horizontal = 2.dp, vertical = 2.dp),
                            )
                        } else {
                            Text(
                                text,
                                fontSize = 16.sp,
                                color = WT.Sub,
                                modifier = Modifier.padding(vertical = 2.dp),
                            )
                        }
                    }
                }
                if (item.exampleZh.isNotBlank()) {
                    Text(item.exampleZh, fontSize = 12.sp, lineHeight = 18.sp, color = WT.Sub)
                }
            }
        }

        if (picked != null) {
            Spacer(Modifier.height(14.dp))
            PickPane(picked)
        }
    }
}

/** 点词弹层：深卡底 + 白字（原来深灰压深蓝几乎看不见）。 */
@Composable
private fun PickPane(p: Pick) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(WT.Card2)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                p.token,
                fontSize = 19.sp,
                fontWeight = FontWeight.Black,
                color = WT.Text,
                modifier = Modifier.weight(1f),
            )
            val posText = p.word?.pos.orEmpty().let { Lexicon.pos(it) }
            if (posText.isNotBlank()) Pill(posText, WT.Card, WT.Sub)
        }
        val w = p.word
        if (w == null) {
            Text(
                "词库里没有这一条，可能是人名或专有名词。",
                fontSize = 12.sp,
                color = WT.Sub,
            )
        } else {
            if (p.note != null) {
                Text(p.note, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = WT.Orange)
            } else if (w.ipaUs.isNotBlank()) {
                // 变形词的音标不能拿原形顶替，只有原形才显示
                Text(w.ipaUs, fontSize = 12.sp, color = WT.Sub, fontFamily = FontFamily.Serif)
            }
            Text(
                Lexicon.front(w.headword, w.zhCore, w.zhFull),
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = WT.Text,
            )
        }
        Text("已朗读 · 点词可重听", fontSize = 10.sp, color = WT.Sub.copy(alpha = 0.8f))
    }
}

@Composable
private fun EmptyHint() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(WT.Card)
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("词库里没有可学的内容", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = WT.Text)
        Text("回到首页点「开始学习」，或者先去音标馆把音练熟。", fontSize = 13.sp, color = WT.Sub, textAlign = TextAlign.Center)
    }
}

@Composable
private fun FinishPane(
    total: Int,
    learned: Int,
    firstTry: Int,
    skipped: Int,
    retryTotal: Int,
    retryFixed: Int,
    wrongLeft: Int,
    retried: Int,
    onAgain: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val secondTry = (learned - firstTry).coerceAtLeast(0)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(WT.Green.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            WIconView(WIcon.Check, WT.Green, size = 30.dp)
        }
        Text("本轮完成", fontSize = 26.sp, fontWeight = FontWeight.Black, color = WT.Text)
        Text(
            when {
                learned == 0 -> "这一轮都跳过了，下次再来"
                secondTry > 0 -> "学了 $learned 个词，一次写对 $firstTry 个"
                else -> "学了 $learned 个词，全部一次写对"
            },
            fontSize = 13.sp,
            color = WT.Sub,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(WT.Card)
                .padding(vertical = 16.dp),
        ) {
            MiniStat(learned.toString(), "本轮学了", WT.Text, Modifier.weight(1f))
            MiniStat(firstTry.toString(), "一次写对", WT.Green, Modifier.weight(1f))
            MiniStat(skipped.toString(), "跳过", if (skipped > 0) WT.Orange else WT.SubDim, Modifier.weight(1f))
        }

        if (secondTry > 0) {
            Text(
                "有 $secondTry 个词是第二次才写对的，已按短间隔排进复习队列。",
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = WT.Sub,
                textAlign = TextAlign.Center,
            )
        }

        if (retryTotal > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (wrongLeft == 0) WT.Green.copy(alpha = 0.10f) else WT.Orange.copy(alpha = 0.10f))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WIconView(
                    if (wrongLeft == 0) WIcon.Check else WIcon.Clock,
                    if (wrongLeft == 0) WT.Green else WT.Orange,
                    size = 18.dp,
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        if (wrongLeft == 0) "错题已经全部清掉" else "错题回炉 $retryTotal 个，还差 $wrongLeft 个",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WT.Text,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        if (wrongLeft == 0) "这一轮的错词当场补了 $retryFixed 个" 
                        else "这 $wrongLeft 个词已经排到明天，待复习里会先出现",
                        fontSize = 11.sp,
                        color = WT.Sub,
                    )
                }
            }
        }

        Spacer(Modifier.height(2.dp))
        Button(
            onClick = onAgain,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = WT.AnimeViolet),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
        ) { Text("再学一轮", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
        TextButton(onClick = onBack) {
            Text("回到首页", fontSize = 14.sp, color = WT.Sub)
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun MiniStat(value: String, label: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.Black, color = color)
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 11.sp, color = WT.Sub)
    }
}

/** 把例句切成「词」和「标点/空格」两类，词可点。 */
private fun sentenceTokens(text: String): List<Pair<String, Boolean>> {
    val out = ArrayList<Pair<String, Boolean>>()
    Regex("[A-Za-z][A-Za-z'’]*|[^A-Za-z]+").findAll(text).forEach { m ->
        val s = m.value
        if (s.isEmpty()) return@forEach
        out.add(s to s.first().isLetter())
    }
    return out
}
