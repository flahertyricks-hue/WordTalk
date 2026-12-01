package com.wordtalk.app.ui.quiz

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wordtalk.app.ui.components.Bar
import com.wordtalk.app.ui.components.WIcon
import com.wordtalk.app.ui.components.WIconView
import com.wordtalk.app.ui.theme.WT
import kotlinx.coroutines.delay
import com.wordtalk.app.speech.Haptics

/** 配对题的词：带 id，做错时要能回报「具体是哪几个词」。 */
data class MatchQuizWord(val id: Int, val en: String, val zh: String)

/**
 * 学完 10 个词就来一局「选择配对」：左列中文、右列英文，5 组一屏、点一对算一组。
 * 只考刚刚学过的这 10 个，不掺旧词——目的是把当场的记忆立刻用一次。
 */
@Composable
fun MatchQuizScreen(
    words: List<MatchQuizWord>,
    onClose: () -> Unit,
    onDone: () -> Unit,
    onWrong: (Int) -> Unit = {},
    haptics: Haptics? = null,
) {
    val pairs = words
    val rounds = remember(pairs) { pairs.chunked(5).filter { it.isNotEmpty() } }
    val total = pairs.size

    var round by remember { mutableStateOf(0) }
    var matchedIdx by remember { mutableStateOf(setOf<Int>()) }
    var totalMatched by remember { mutableStateOf(0) }
    var errors by remember { mutableStateOf(0) }
    var selLeft by remember { mutableStateOf<Int?>(null) }
    var selRight by remember { mutableStateOf<Int?>(null) }
    var wrongPair by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var solved by remember { mutableStateOf(false) }

    val current = rounds.getOrNull(round).orEmpty()

    // 右列顺序每轮重排，免得「位置对应」白送分
    val rightOrder = remember(round, current.hashCode()) { current.indices.shuffled() }

    // 点一对 → 判对错（两列各点一个之后才判定）
    fun resolve() {
        val l = selLeft
        val r = selRight
        if (l == null || r == null) return
        if (l == r) {
            haptics?.ok()
            matchedIdx = matchedIdx + r
            totalMatched += 1
            selLeft = null
            selRight = null
        } else {
            haptics?.fail()
            errors += 1
            wrongPair = l to r
            // 左列点的是中文，它的 id 就是这个词的 id
            current.getOrNull(l)?.let { onWrong(it.id) }
        }
    }

    // 错的那对闪红 480ms 后复位
    LaunchedEffect(wrongPair) {
        if (wrongPair != null) {
            delay(480)
            wrongPair = null
            selLeft = null
            selRight = null
        }
    }

    // 整屏配完 → 停顿 520ms 再进下一屏（让最后一对的绿框被看见）
    LaunchedEffect(matchedIdx, current.size) {
        if (current.isNotEmpty() && matchedIdx.size >= current.size) {
            delay(520)
            if (round + 1 >= rounds.size) solved = true else {
                round += 1
                matchedIdx = emptySet()
                selLeft = null
                selRight = null
                wrongPair = null
            }
        }
    }

    if (solved || (rounds.isEmpty())) {
        QuizDone(total = total, errors = errors, onDone = onDone)
        return
    }

    Column(Modifier.fillMaxSize().background(WT.Bg)) {
        // 顶栏：关掉 + 进度 + 计数
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) { WIconView(WIcon.Close, WT.Text, size = 20.dp) }
            Spacer(Modifier.width(6.dp))
            Box(Modifier.weight(1f)) {
                Bar(
                    progress = if (total == 0) 0f else totalMatched.toFloat() / total,
                    color = WT.Orange,
                    height = 8.dp,
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                "$totalMatched / $total",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = WT.Sub,
            )
        }

        Column(Modifier.padding(horizontal = 20.dp)) {
            Text(
                "选择配对",
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.4).sp,
                color = WT.Text,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "刚学的 $total 个词 · 左边中文，右边英文，点一对算一组",
                fontSize = 12.sp,
                color = WT.Sub,
            )
        }

        Spacer(Modifier.height(18.dp))

        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                current.forEachIndexed { i, p ->
                    MatchChip(
                        text = p.zh,
                        state = chipState(i, i in matchedIdx, selLeft, wrongPair?.first),
                        onClick = {
                            if (i !in matchedIdx) {
                                selLeft = i
                                wrongPair = null
                                resolve()
                            }
                        },
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rightOrder.forEach { src ->
                    MatchChip(
                        text = current[src].en,
                        state = chipState(src, src in matchedIdx, selRight, wrongPair?.second),
                        onClick = {
                            if (src !in matchedIdx) {
                                selRight = src
                                wrongPair = null
                                resolve()
                            }
                        },
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Text(
            when {
                errors == 0 -> "一对都没错，继续保持"
                else -> "错了 $errors 次 · 错的那对会重新亮起来"
            },
            fontSize = 12.sp,
            color = if (errors == 0) WT.Green else WT.Orange,
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.weight(1f))
    }
}

private enum class ChipState { Idle, Selected, Matched, Wrong }

private fun chipState(index: Int, matched: Boolean, selected: Int?, wrong: Int?): ChipState = when {
    matched -> ChipState.Matched
    wrong == index -> ChipState.Wrong
    selected == index -> ChipState.Selected
    else -> ChipState.Idle
}

@Composable
private fun MatchChip(text: String, state: ChipState, onClick: () -> Unit) {
    val border by animateColorAsState(
        targetValue = when (state) {
            ChipState.Selected -> WT.Blue
            ChipState.Wrong -> WT.Red
            ChipState.Matched -> WT.Green
            ChipState.Idle -> WT.Hair.copy(alpha = 0.75f)
        },
        animationSpec = tween(160),
        label = "chipBorder",
    )
    val bg by animateColorAsState(
        targetValue = when (state) {
            ChipState.Selected -> WT.Blue.copy(alpha = 0.12f)
            ChipState.Wrong -> WT.Red.copy(alpha = 0.12f)
            ChipState.Matched -> WT.Green.copy(alpha = 0.10f)
            ChipState.Idle -> WT.Card
        },
        animationSpec = tween(160),
        label = "chipBg",
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.4.dp, border, RoundedCornerShape(12.dp))
            .clickable(enabled = state != ChipState.Matched, onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            fontSize = 15.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.Medium,
            color = if (state == ChipState.Matched) WT.Sub else WT.Text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun QuizDone(total: Int, errors: Int, onDone: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().background(WT.Bg).padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier.size(76.dp).clip(CircleShape).background(WT.Green.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) { WIconView(WIcon.Check, WT.Green, size = 34.dp) }
        Spacer(Modifier.height(18.dp))
        Text("配对完成", fontSize = 26.sp, fontWeight = FontWeight.Black, color = WT.Text)
        Spacer(Modifier.height(8.dp))
        Text(
            if (errors == 0) "$total 个词全对，一个没错" else "$total 个词 · 错了 $errors 次",
            fontSize = 13.sp,
            color = WT.Sub,
        )
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(WT.Blue)
                .clickable(onClick = onDone),
            contentAlignment = Alignment.Center,
        ) {
            Text("继续学", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = WT.OnAccent)
        }
        Spacer(Modifier.height(26.dp))
    }
}
