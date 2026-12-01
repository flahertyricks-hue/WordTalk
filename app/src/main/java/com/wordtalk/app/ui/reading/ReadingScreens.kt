package com.wordtalk.app.ui.reading

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wordtalk.app.AppContainer
import com.wordtalk.app.data.Db
import com.wordtalk.app.ui.components.WtWheelHost
import com.wordtalk.app.ui.components.WtWheelKeyInk
import com.wordtalk.app.ui.components.WtWheelTop
import com.wordtalk.app.ui.theme.WT
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 阅读列表（2026-12-01）。
 *
 * 不下拉列表、不堆卡片：沿用掌机的一档一篇。转盘转一下换一篇，中心键进入，
 * MENU 返回。这样阅读模块和现有八个档位是同一种操作语言，不需要用户学新手势。
 */
@Composable
fun ReadingListScreen(
    container: AppContainer,
    host: WtWheelHost,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
) {
    val articles = ReadingLibrary.articles
    var index by remember { mutableIntStateOf(0) }
    val readIds = remember { container.prefs.readingReadIds() }
    val current = articles[index.coerceIn(0, articles.lastIndex)]

    SideEffect {
        host.count = articles.size
        host.index = index
        host.onIndex = { index = it }
        host.onTick = { container.haptics.soft() }
        host.onCommit = {
            container.haptics.light()
            onOpen(articles[index.coerceIn(0, articles.lastIndex)].id)
        }
        host.onPrev = { onBack() }
        host.onMenu = { onBack() }
        host.center = {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${index + 1}".padStart(2, '0'),
                        fontSize = 34.sp,
                        lineHeight = 34.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        color = WtWheelKeyInk.copy(alpha = 0.94f),
                    )
                    Text(
                        text = "READ",
                        fontSize = 8.sp,
                        letterSpacing = 1.6.sp,
                        fontWeight = FontWeight.Bold,
                        color = WtWheelKeyInk.copy(alpha = 0.55f),
                    )
                }
            }
        }
    }

    WtWheelTop(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "阅读",
                    fontSize = 30.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.Black,
                    color = WT.Text,
                )
                Text(
                    text = "READING CARTRIDGES",
                    fontSize = 10.sp,
                    letterSpacing = 2.2.sp,
                    fontWeight = FontWeight.Bold,
                    color = WT.SubDim,
                )
            }
            Text(
                text = "${readIds.size}/${articles.size} 已读",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = WT.Sub,
            )
        }

        Spacer(Modifier.height(14.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(WT.RadiusLg))
                .background(WT.Card)
                .border(WT.Stroke, WT.Hair, RoundedCornerShape(WT.RadiusLg))
                .padding(18.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MiniTag(current.level, solid = true)
                MiniTag(current.topic)
                MiniTag("${current.wordCount} 词")
                MiniTag("${current.minutes} 分钟")
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = current.title,
                fontSize = 25.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif,
                color = WT.Text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = current.titleZh,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = WT.Sub,
            )

            Spacer(Modifier.height(14.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(WT.Hair),
            )
            Spacer(Modifier.height(14.dp))

            Text(
                text = current.introZh,
                fontSize = 14.sp,
                lineHeight = 22.sp,
                color = WT.Sub,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.height(12.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(WT.Hair),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = remember(current.id) {
                    val first = current.paragraphs.first().en
                    val cut = first.indexOf(". ").let { if (it > 40) it + 1 else first.length }
                    val excerpt = first.take(cut)
                    if (excerpt.length > 150) {
                        excerpt.take(150).substringBeforeLast(' ').trimEnd() + "…"
                    } else excerpt
                },
                fontSize = 13.sp,
                lineHeight = 21.sp,
                fontFamily = FontFamily.Serif,
                fontStyle = FontStyle.Italic,
                color = WT.SubDim,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )

            if (current.focusWords.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "本篇重点词",
                    fontSize = 9.sp,
                    letterSpacing = 1.4.sp,
                    fontWeight = FontWeight.Bold,
                    color = WT.SubDim,
                )
                Spacer(Modifier.height(5.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    current.focusWords.take(4).forEach { word ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(5.dp))
                                .background(WT.AccentSoft)
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = word,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = WT.Accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (readIds.contains(current.id)) {
                        val score = container.prefs.readingScore(current.id)
                        if (score >= 0) "已读 · 读后题 $score/${current.questions.size}" else "已读"
                    } else {
                        "未读 · 点词可查义"
                    },
                    fontSize = 11.sp,
                    color = if (readIds.contains(current.id)) WT.Accent else WT.SubDim,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "${index + 1} / ${articles.size}",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = WT.SubDim,
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = "转盘选文章  ·  中心键进入  ·  MENU 返回",
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            fontSize = 10.sp,
            letterSpacing = 0.4.sp,
            color = WT.SubDim,
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun MiniTag(text: String, solid: Boolean = false) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(if (solid) WT.Accent else WT.AccentSoft)
            .padding(horizontal = 7.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = if (solid) WT.OnAccent else WT.Accent,
        )
    }
}

private enum class ReaderMode { READ, QUIZ }

/**
 * 单篇阅读：全屏书本模式。
 *
 * 这一页故意不挂底部转盘：转盘会吃掉近一半屏幕，正文只剩一条缝。
 * 退出这一页就回到阅读列表，转盘还在原来的位置。
 */
@Composable
fun ReadingArticleScreen(
    container: AppContainer,
    articleId: String,
    onBack: () -> Unit,
    articleOverride: ReadingArticle? = null,
    topTitle: String = "阅读",
    topSubtitle: String? = null,
    finishLabel: String = "完成并返回列表",
    doneNote: String = "完成后记作已读；这篇里点过的生词会进入复习队列。",
    onFinished: ((Int) -> Unit)? = null,
) {
    val article = remember(articleId, articleOverride) {
        articleOverride ?: ReadingLibrary.byId(articleId)
    }
    if (article == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("这篇文章不存在", color = WT.Sub)
        }
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(ReaderMode.READ) }
    var showZh by remember { mutableStateOf(false) }
    var speaking by remember { mutableStateOf(false) }
    var selectedWord by remember { mutableStateOf<String?>(null) }
    var lookup by remember { mutableStateOf<Db.TokenLookup?>(null) }
    var lookupLoading by remember { mutableStateOf(false) }
    var added by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { container.tts.stop() }
    }

    BackHandler(enabled = selectedWord != null) { selectedWord = null }
    BackHandler(enabled = selectedWord == null && mode == ReaderMode.QUIZ) { mode = ReaderMode.READ }

    LaunchedEffect(selectedWord) {
        val raw = selectedWord
        if (raw == null) {
            lookup = null
            added = false
            return@LaunchedEffect
        }
        lookupLoading = true
        val found = withContext(Dispatchers.IO) { container.db.lookupToken(raw) }
        lookup = found
        added = found?.let {
            container.repo.stateOf("word", it.word.id, "read") != null
        } ?: false
        lookupLoading = false
    }

    fun toggleSpeak() {
        if (speaking) {
            container.tts.stop()
            speaking = false
            return
        }
        container.haptics.light()
        speaking = true
        scope.launch {
            val ok = runCatching { container.tts.speakChecked(article.fullText, 0.95f) }
                .getOrDefault(false)
            if (!ok) {
                speaking = false
                Toast.makeText(
                    context,
                    "这台设备还没有英文语音，先到系统设置里启用文字转语音",
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(WT.Bg),
    ) {
        ReaderTopBar(
            title = if (mode == ReaderMode.QUIZ) "读后三题" else topTitle,
            subtitle = if (mode == ReaderMode.QUIZ) article.titleZh else (topSubtitle ?: article.title),
            level = article.level,
            onBack = {
                if (mode == ReaderMode.QUIZ) mode = ReaderMode.READ else onBack()
            },
        )

        if (mode == ReaderMode.READ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
            ) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = article.title,
                    fontSize = 28.sp,
                    lineHeight = 33.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif,
                    color = WT.Text,
                )
                Text(
                    text = article.titleZh,
                    fontSize = 16.sp,
                    color = WT.Sub,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MiniTag(article.level, solid = true)
                    MiniTag(article.topic)
                    MiniTag("${article.wordCount} 词")
                    MiniTag("${article.minutes} 分钟")
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = article.introZh,
                    fontSize = 13.sp,
                    lineHeight = 21.sp,
                    color = WT.SubDim,
                )
                Spacer(Modifier.height(20.dp))

                article.paragraphs.forEachIndexed { i, p ->
                    TappableParagraph(
                        text = p.en,
                        focusWords = article.focusWords,
                        onWord = { selectedWord = it },
                    )
                    if (showZh) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = p.zh,
                            fontSize = 13.sp,
                            lineHeight = 21.sp,
                            color = WT.Sub,
                        )
                    }
                    if (i != article.paragraphs.lastIndex) {
                        Spacer(Modifier.height(22.dp))
                    }
                }

                Spacer(Modifier.height(26.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(WT.RadiusMd))
                        .background(WT.Card)
                        .border(WT.Stroke, WT.Hair, RoundedCornerShape(WT.RadiusMd))
                        .padding(16.dp),
                ) {
                    Column {
                        Text(
                            text = "读完了？",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            color = WT.Text,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "三题检查一下有没有读懂。答完这篇文章会记成“已读”，点过的生词也会进复习队列。",
                            fontSize = 12.sp,
                            lineHeight = 19.sp,
                            color = WT.Sub,
                        )
                        Spacer(Modifier.height(12.dp))
                        ReaderKey(
                            label = "开始读后三题",
                            accent = true,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                container.haptics.light()
                                mode = ReaderMode.QUIZ
                            },
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
            }

            ReaderBottomBar(
                speaking = speaking,
                showZh = showZh,
                onSpeak = { toggleSpeak() },
                onToggleZh = {
                    container.haptics.soft()
                    showZh = !showZh
                },
                onQuiz = {
                    container.haptics.light()
                    mode = ReaderMode.QUIZ
                },
            )
        } else {
            ReadingQuiz(
                article = article,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                finishLabel = finishLabel,
                doneNote = doneNote,
                onHaptic = { container.haptics.soft() },
                onBackToRead = { mode = ReaderMode.READ },
                onDone = { score ->
                    container.haptics.ok()
                    val done = onFinished
                    if (done != null) done(score) else {
                        container.prefs.markReadingRead(article.id, score)
                        onBack()
                    }
                },
            )
        }
    }

    if (selectedWord != null) {
        WordCardOverlay(
            raw = selectedWord.orEmpty(),
            lookup = lookup,
            loading = lookupLoading,
            added = added,
            adding = adding,
            onClose = { selectedWord = null },
            onSpeak = {
                val w = lookup?.word?.headword ?: selectedWord.orEmpty()
                container.haptics.light()
                scope.launch { container.tts.speakChecked(w, 0.9f) }
            },
            onAdd = {
                val word = lookup?.word
                if (word != null && !adding && !added) {
                    adding = true
                    scope.launch {
                        val isNew = runCatching { container.repo.addReadingWord(word.id) }
                            .getOrDefault(false)
                        added = true
                        adding = false
                        Toast.makeText(
                            context,
                            if (isNew) "已加入复习 · 明天见" else "这个词已经在复习队列里",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            },
        )
    }
}

@Composable
private fun ReaderTopBar(
    title: String,
    subtitle: String,
    level: String,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(WT.Card)
                .clickable { onBack() },
            contentAlignment = Alignment.Center,
        ) {
            Text("‹", fontSize = 30.sp, lineHeight = 30.sp, color = WT.Text)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 10.sp,
                letterSpacing = 1.8.sp,
                fontWeight = FontWeight.Bold,
                color = WT.SubDim,
            )
            Text(
                text = subtitle,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = WT.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(WT.AccentSoft)
                .padding(horizontal = 8.dp, vertical = 5.dp),
        ) {
            Text(level, fontSize = 10.sp, fontWeight = FontWeight.Black, color = WT.Accent)
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(WT.Hair))
}

@Composable
private fun TappableParagraph(
    text: String,
    focusWords: List<String>,
    onWord: (String) -> Unit,
) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val focus = remember(focusWords) { focusWords.map { it.lowercase() }.toSet() }
    val annotated = remember(text, focus) {
        buildAnnotatedString {
            append(text)
            if (focus.isNotEmpty()) {
                val pattern = Regex("[A-Za-z][A-Za-z'’\\-]*")
                for (m in pattern.findAll(text)) {
                    if (focus.contains(m.value.lowercase())) {
                        addStyle(
                            SpanStyle(
                                color = WT.Accent,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            m.range.first,
                            m.range.last + 1,
                        )
                    }
                }
            }
        }
    }

    Text(
        text = annotated,
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(text) {
                detectTapGestures { pos ->
                    val l = layout ?: return@detectTapGestures
                    val offset = l.getOffsetForPosition(pos)
                    val word = wordAt(text, offset)
                    if (word.isNotBlank()) onWord(word)
                }
            },
        style = TextStyle(
            color = WT.Text,
            fontSize = 17.sp,
            lineHeight = 28.sp,
        ),
        onTextLayout = { layout = it },
    )
}

/** 从点击的字符位置向两边扩，拿到完整的英文单词（保留词尾的 ' / ’ / -）。 */
private fun wordAt(text: String, offset: Int): String {
    if (text.isEmpty()) return ""
    fun isWordChar(c: Char): Boolean = c.isLetter() || c == '\'' || c == '’' || c == '-'

    var start = offset.coerceIn(0, text.lastIndex)
    if (!isWordChar(text[start])) {
        var s = start
        var steps = 0
        while (s <= text.lastIndex && !isWordChar(text[s]) && steps < 3) {
            s++
            steps++
        }
        if (s > text.lastIndex) return ""
        start = s
    }
    var a = start
    while (a > 0 && isWordChar(text[a - 1])) a--
    var b = start
    while (b + 1 < text.length && isWordChar(text[b + 1])) b++
    return text.substring(a, b + 1).trim('-', '\'', '’')
}

@Composable
private fun ReaderBottomBar(
    speaking: Boolean,
    showZh: Boolean,
    onSpeak: () -> Unit,
    onToggleZh: () -> Unit,
    onQuiz: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(WT.Deck)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ReaderKey(
            label = if (speaking) "■ 停止" else "▶ 朗读",
            modifier = Modifier.weight(1f),
            onClick = onSpeak,
            darkDeck = true,
        )
        ReaderKey(
            label = if (showZh) "隐藏中文" else "显示中文",
            modifier = Modifier.weight(1f),
            onClick = onToggleZh,
            darkDeck = true,
        )
        ReaderKey(
            label = "读后 3 题",
            modifier = Modifier.weight(1.1f),
            accent = true,
            darkDeck = true,
            onClick = onQuiz,
        )
    }
}

@Composable
private fun ReaderKey(
    label: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    darkDeck: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(shape)
            .background(
                when {
                    accent -> WT.Accent
                    darkDeck -> WT.DeckInk.copy(alpha = 0.10f)
                    else -> WT.Card
                },
            )
            .border(
                1.dp,
                when {
                    accent -> WT.Accent
                    darkDeck -> WT.DeckInk.copy(alpha = 0.18f)
                    else -> WT.Hair
                },
                shape,
            )
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = when {
                accent -> WT.OnAccent
                darkDeck -> WT.DeckInk
                else -> WT.Text
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ReadingQuiz(
    article: ReadingArticle,
    modifier: Modifier = Modifier,
    finishLabel: String = "完成并返回列表",
    doneNote: String = "完成后记作已读；这篇里点过的生词会进入复习队列。",
    onHaptic: () -> Unit,
    onBackToRead: () -> Unit,
    onDone: (Int) -> Unit,
) {
    var qIndex by remember { mutableIntStateOf(0) }
    var selected by remember { mutableIntStateOf(-1) }
    var score by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }

    if (finished) {
        Column(
            modifier = modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            Text(
                text = "${score} / ${article.questions.size}",
                fontSize = 58.sp,
                lineHeight = 60.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                color = WT.Accent,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = when {
                    score == article.questions.size -> "全对。这篇你已经读透了。"
                    score >= article.questions.size - 1 -> "很不错，只差一点。"
                    else -> "可以再读一遍，第二遍会快很多。"
                },
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = WT.Text,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = doneNote,
                fontSize = 12.sp,
                color = WT.Sub,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(22.dp))
            ReaderKey(
                label = finishLabel,
                accent = true,
                modifier = Modifier.fillMaxWidth(),
                onClick = { onDone(score) },
            )
            Spacer(Modifier.height(10.dp))
            ReaderKey(
                label = "再读一遍文章",
                modifier = Modifier.fillMaxWidth(),
                onClick = onBackToRead,
            )
            Spacer(Modifier.weight(1f))
        }
        return
    }

    val q = article.questions[qIndex]
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "读后三题",
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                color = WT.Text,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "${qIndex + 1} / ${article.questions.size}",
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                color = WT.Sub,
            )
        }
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(WT.Hair),
        ) {
            Box(
                Modifier
                    .fillMaxWidth((qIndex + 1f) / article.questions.size)
                    .height(4.dp)
                    .background(WT.Accent),
            )
        }
        Spacer(Modifier.height(22.dp))
        Text(
            text = q.prompt,
            fontSize = 19.sp,
            lineHeight = 27.sp,
            fontWeight = FontWeight.Bold,
            color = WT.Text,
        )
        Spacer(Modifier.height(16.dp))

        q.options.forEachIndexed { i, option ->
            val answered = selected >= 0
            val isPicked = selected == i
            val isAnswer = i == q.answer
            val shape = RoundedCornerShape(WT.RadiusMd)
            val bg = when {
                !answered -> WT.Card
                isAnswer -> WT.AccentSoft
                isPicked -> Color(0x22FF4A3D)
                else -> WT.Card
            }
            val border = when {
                !answered -> WT.Hair
                isAnswer -> WT.Accent
                isPicked -> Color(0x66FF4A3D)
                else -> WT.Hair
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 9.dp)
                    .clip(shape)
                    .background(bg)
                    .border(if (answered && (isAnswer || isPicked)) 1.6.dp else WT.Stroke, border, shape)
                    .clickable(enabled = !answered) {
                        selected = i
                        if (i == q.answer) score++
                        onHaptic()
                    }
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(if (answered && isAnswer) WT.Accent else WT.AccentSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = ('A' + i).toString(),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        color = if (answered && isAnswer) WT.OnAccent else WT.Accent,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = option,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = WT.Text,
                    modifier = Modifier.weight(1f),
                )
                if (answered && isAnswer) {
                    Text("✓", fontSize = 18.sp, fontWeight = FontWeight.Black, color = WT.Accent)
                } else if (answered && isPicked) {
                    Text("×", fontSize = 18.sp, fontWeight = FontWeight.Black, color = Color(0xFFD9483B))
                }
            }
        }

        if (selected >= 0) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (selected == q.answer) "答对了。" else "正确答案是 ${('A' + q.answer)}。",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected == q.answer) WT.Accent else Color(0xFFD9483B),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = q.explain,
                fontSize = 12.sp,
                lineHeight = 19.sp,
                color = WT.Sub,
            )
            Spacer(Modifier.height(14.dp))
            ReaderKey(
                label = if (qIndex == article.questions.lastIndex) "看结果" else "下一题",
                accent = true,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    if (qIndex == article.questions.lastIndex) {
                        finished = true
                    } else {
                        qIndex++
                        selected = -1
                    }
                },
            )
        }

        Spacer(Modifier.height(14.dp))
        Text(
            text = "← 回到文章",
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onBackToRead() }
                .padding(vertical = 10.dp),
            textAlign = TextAlign.Center,
            fontSize = 12.sp,
            color = WT.Sub,
        )
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun WordCardOverlay(
    raw: String,
    lookup: Db.TokenLookup?,
    loading: Boolean,
    added: Boolean,
    adding: Boolean,
    onClose: () -> Unit,
    onSpeak: () -> Unit,
    onAdd: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.42f))
            .clickable { onClose() },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(WT.Card)
                .border(WT.Stroke, WT.Hair, RoundedCornerShape(24.dp))
                .clickable { }
                .padding(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "WORD CARD",
                    fontSize = 9.sp,
                    letterSpacing = 2.sp,
                    fontWeight = FontWeight.Bold,
                    color = WT.SubDim,
                )
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(WT.AccentSoft)
                        .clickable { onClose() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("×", fontSize = 18.sp, color = WT.Text)
                }
            }
            Spacer(Modifier.height(6.dp))

            when {
                loading -> {
                    Text("查词中…", fontSize = 16.sp, color = WT.Sub)
                }
                lookup == null -> {
                    Text(
                        text = raw,
                        fontSize = 26.sp,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        color = WT.Text,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "词库里暂时没有这个词。换一个词试试。",
                        fontSize = 12.sp,
                        color = WT.Sub,
                    )
                }
                else -> {
                    val w = lookup.word
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = w.headword,
                            fontSize = 28.sp,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            color = WT.Text,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = w.pos,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = WT.Accent,
                            modifier = Modifier.padding(bottom = 5.dp),
                        )
                    }
                    if (w.ipaUs.isNotBlank()) {
                        Text(
                            text = "/${w.ipaUs}/",
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace,
                            color = WT.Sub,
                        )
                    }
                    lookup.note?.let {
                        Spacer(Modifier.height(4.dp))
                        Text(it, fontSize = 10.sp, color = WT.Accent)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = w.zhCore.ifBlank { w.zhFull },
                        fontSize = 17.sp,
                        lineHeight = 24.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WT.Text,
                    )
                    if (w.zhFull.isNotBlank() && w.zhFull != w.zhCore) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = w.zhFull,
                            fontSize = 12.sp,
                            lineHeight = 19.sp,
                            color = WT.Sub,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReaderKey(
                    label = "朗读",
                    modifier = Modifier.weight(1f),
                    onClick = onSpeak,
                )
                ReaderKey(
                    label = when {
                        adding -> "加入中…"
                        added -> "已在复习"
                        else -> "加入复习"
                    },
                    modifier = Modifier.weight(1.35f),
                    accent = true,
                    enabled = lookup != null && !added && !adding,
                    onClick = onAdd,
                )
            }
        }
    }
}

