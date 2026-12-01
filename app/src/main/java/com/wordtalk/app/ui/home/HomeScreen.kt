package com.wordtalk.app.ui.home

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wordtalk.app.AppContainer
import com.wordtalk.app.ui.components.WtGlyph
import com.wordtalk.app.ui.components.WtGlyphKind
import com.wordtalk.app.ui.components.WtWheelHost
import com.wordtalk.app.ui.components.WtWheelKeyInk
import com.wordtalk.app.ui.components.WtWheelTop
import com.wordtalk.app.ui.theme.WT
import kotlin.math.abs

/**
 * 首页：图标带 + 实体盘。
 *
 * 2026-12-01：撤掉卡带试玩版，恢复六格：
 * 待复习/学新词、默写、构词、阅读、热词、我的。
 */
private data class HomeSlice(
    val title: String,
    val subtitle: String,
    val glyph: WtGlyphKind,
)

private const val SLICE_COUNT = 6

@Composable
fun HomeScreen(
    container: AppContainer,
    host: WtWheelHost,
    onStart: () -> Unit,
    onReview: () -> Unit,
    onRead: () -> Unit,
    onOpenSlang: () -> Unit,
    onOpenMine: () -> Unit,
    onSoon: (String, String, WtGlyphKind) -> Unit,
) {
    // 到期词、今日进度、掌握量：六格首页的底盘数据。
    val due by container.repo.dueWords().collectAsState(initial = 0)
    val newCap = remember { container.prefs.newWordsPerDay() }
    val todayLearned by produceState(0) {
        value = runCatching { container.repo.newWordsToday() }.getOrDefault(0)
    }
    val mastered by produceState(0) {
        value = runCatching { container.db.countMastered() }.getOrDefault(0)
    }

    val slices = remember(due, newCap, todayLearned) {
        listOf(
            // 有到期的词就先把它们过掉：这一档会变成“待复习”，点进去只过到期词。
            if (due > 0) HomeSlice("待复习", "$due 个词到期 · 过了再学新的", WtGlyphKind.Fire)
            else if (todayLearned >= newCap) HomeSlice("学新词", "今天 $newCap 个已学完", WtGlyphKind.Book)
            else HomeSlice(
                "学新词",
                "今天还剩 ${(newCap - todayLearned).coerceAtLeast(0)} 个 · 随机不重样",
                WtGlyphKind.Book,
            ),
            HomeSlice("默写", "看中文写英文", WtGlyphKind.Pencil),
            HomeSlice("构词", "一个词长出一串", WtGlyphKind.Blocks),
            HomeSlice("阅读", "短文 · 点词 · 读后三题", WtGlyphKind.Tv),
            HomeSlice("热词", "网络热词 · 老美怎么说", WtGlyphKind.Bubble),
            HomeSlice("我的", "节奏、发音、版本", WtGlyphKind.Gear),
        )
    }

    var index by remember { mutableIntStateOf(0) }

    val planLeft = (due + (newCap - todayLearned).coerceAtLeast(0)).coerceAtLeast(0)
    val planTotal = (todayLearned + planLeft).coerceAtLeast(1)
    val progress = (todayLearned.toFloat() / planTotal).coerceIn(0f, 1f)
    val progressAnim by animateFloatAsState(progress, tween(700), label = "todayProgress")

    // 转盘常驻在 AppNav 底下，这里只登记参数：换页面时盘不参与动画。
    SideEffect {
        host.count = SLICE_COUNT
        host.index = index
        host.onIndex = { v ->
            index = v
            host.index = v
        }
        host.onTick = { container.haptics.soft() }
        host.onPrev = {
            val v = (index - 1 + SLICE_COUNT) % SLICE_COUNT
            index = v
            host.index = v
        }
        host.onMenu = {}
        host.center = {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                WtGlyph(
                    kind = slices[index.coerceIn(0, SLICE_COUNT - 1)].glyph,
                    tint = WtWheelKeyInk.copy(alpha = 0.92f),
                    size = 46.dp,
                    stroke = 2.6.dp,
                )
            }
        }
        host.onCommit = {
            container.haptics.light()
            when (index) {
                0 -> if (due > 0) onReview() else onStart()
                1 -> onSoon(
                    "默写",
                    "看中文，把英文写出来。\n手写识别还没接，先把位置占住。",
                    WtGlyphKind.Pencil,
                )
                2 -> onSoon(
                    "构词",
                    "一个词长出一串：词根、前缀、同族词。\n词根库还在整。",
                    WtGlyphKind.Blocks,
                )
                3 -> onRead()
                4 -> onOpenSlang()
                else -> onOpenMine()
            }
        }
    }

    WtWheelTop(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(20.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "WordTalk",
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.6).sp,
                color = WT.Text,
                modifier = Modifier.padding(vertical = 6.dp),
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "今日 $todayLearned",
                fontSize = 11.sp,
                color = WT.SubDim,
            )
        }

        Spacer(Modifier.height(16.dp))

        WtIconStrip(slices = slices, index = index)

        Spacer(Modifier.height(4.dp))

        Text(
            text = slices[index].title,
            fontSize = 25.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-0.5).sp,
            color = WT.Text,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
        Text(
            text = slices[index].subtitle,
            fontSize = 11.sp,
            color = WT.SubDim,
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(14.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .width(150.dp)
                    .height(2.dp)
                    .clip(CircleShape)
                    .background(WT.Hair),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressAnim)
                        .fillMaxHeight()
                        .background(WT.Accent),
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "$todayLearned / $planTotal",
                fontSize = 10.sp,
                color = WT.SubDim,
            )
        }

        // 留白全部放在上面，卡片贴着转盘，整页重心就不会飘在中间。
        Spacer(Modifier.weight(1f))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(WT.Card)
                .padding(vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatCell("今日", "$todayLearned", WT.Text, Modifier.weight(1f))
            StatDivider()
            StatCell("待复习", "$due", if (due > 0) WT.Orange else WT.Text, Modifier.weight(1f))
            StatDivider()
            StatCell("已掌握", "$mastered", WT.Text, Modifier.weight(1f))
        }

        Spacer(Modifier.height(18.dp))
    }
}

/**
 * 图标带：中间完整、两侧缩小降透明，相邻各一档。
 * 再往外的档位不画——画了会在屏幕边缘露出半个卡片，像渲染出错。
 */
@Composable
private fun WtIconStrip(slices: List<HomeSlice>, index: Int) {
    val n = slices.size
    // 累计位移：最后一档再往前，是整条带子继续往前滑，不是倒着滑回去。
    var stripPos by remember { mutableFloatStateOf(index.toFloat()) }
    var stripLast by remember { mutableIntStateOf(index) }
    LaunchedEffect(index) {
        if (index != stripLast) {
            var d = index - stripLast
            if (d > n / 2) d -= n
            if (d < -n / 2) d += n
            stripPos += d
            stripLast = index
        }
    }
    val pos by animateFloatAsState(
        targetValue = stripPos,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
        label = "strip",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp)
            .clipToBounds(),
        contentAlignment = Alignment.Center,
    ) {
        for (i in 0 until n) {
            var d = i - pos
            d = ((d + n / 2f) % n + n) % n - n / 2f
            val ad = abs(d)
            if (ad > 1.45f) continue

            val boxSize = when {
                ad < 0.5f -> 88.dp
                ad < 1.5f -> 60.dp
                else -> 38.dp
            }
            val glyphSize = when {
                ad < 0.5f -> 40.dp
                ad < 1.5f -> 25.dp
                else -> 16.dp
            }
            val a = when {
                ad < 0.5f -> 1f
                ad < 1.0f -> 0.55f
                else -> 0.30f
            }
            val selected = ad < 0.5f

            Box(
                modifier = Modifier
                    .offset(x = (d * 92f).dp)
                    .size(boxSize)
                    .alpha(a)
                    .then(
                        if (ad < 1.5f) {
                            Modifier
                                .clip(RoundedCornerShape(boxSize * 0.30f))
                                .background(if (selected) WT.AccentSoft else WT.Card)
                                .border(
                                    width = if (selected) WT.Stroke else WT.Stroke * 0.6f,
                                    color = if (selected) WT.Accent.copy(alpha = 0.55f)
                                    else WT.Hair.copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(boxSize * 0.30f),
                                )
                        } else Modifier
                    ),
                contentAlignment = Alignment.Center,
            ) {
                WtGlyph(
                    kind = slices[i].glyph,
                    tint = if (selected) WT.Accent else WT.Sub,
                    size = glyphSize,
                    stroke = if (selected) 1.95.dp else 1.6.dp,
                )
            }
        }
    }
}

@Composable
private fun StatCell(label: String, value: String, tint: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 24.sp, fontWeight = FontWeight.Black, color = tint, letterSpacing = (-0.8).sp)
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 10.sp, color = WT.SubDim)
    }
}

@Composable
private fun StatDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(26.dp)
            .background(WT.Hair),
    )
}
