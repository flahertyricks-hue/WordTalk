package com.wordtalk.app.ui.dictation

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wordtalk.app.AppContainer
import com.wordtalk.app.domain.Lexicon
import com.wordtalk.app.ui.components.Pill
import com.wordtalk.app.ui.components.WIcon
import com.wordtalk.app.ui.components.WIconView
import com.wordtalk.app.ui.theme.WT
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.wordtalk.app.ui.components.rememberSay

private val ROW1 = listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P")
private val ROW2 = listOf("A", "S", "D", "F", "G", "H", "J", "K", "L")
private val ROW3 = listOf("Z", "X", "C", "V", "B", "N", "M")

/**
 * 默写页：只给中文、词性、音标和朗读，绝不给英文本身。
 *
 * 这里不用系统输入框，改用自绘 QWERTY 键盘——
 * 1) 系统输入法会在候选栏直接推送答案（实测 Gboard 会给出 come），等于开卷；
 * 2) 自绘键盘固定在底部，错误提示永远不会把「提交」顶出屏幕。
 */
@Composable
fun DictationScreen(
    container: AppContainer,
    kind: String,
    refId: Int,
    accent: Color,
    onBack: () -> Unit,
    onPassed: (firstTry: Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    // 点发音：轻震 + TTS；拼错/拼对各有一记
    val say = rememberSay(container)

    var expected by remember { mutableStateOf("") }
    var zh by remember { mutableStateOf("") }
    var extra by remember { mutableStateOf("") }
    var ipa by remember { mutableStateOf("") }
    var pos by remember { mutableStateOf("") }
    var typed by remember { mutableStateOf("") }
    var tries by remember { mutableStateOf(0) }
    var passed by remember { mutableStateOf(false) }
    var wrong by remember { mutableStateOf(false) }
    var blankHit by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(kind, refId) {
        when (kind) {
            "word" -> container.repo.word(refId)?.let {
                expected = it.headword
                zh = Lexicon.front(it.headword, it.zhCore, it.zhFull)
                extra = Lexicon.secondary(it.headword, it.zhCore, it.zhFull).orEmpty()
                ipa = it.ipaUs
                pos = Lexicon.pos(it.pos)
            }

            "phrase" -> container.repo.phrase(refId)?.let {
                expected = it.phrase
                zh = it.zh
                ipa = it.ipaUs
            }

            else -> container.repo.sentence(refId)?.let {
                expected = it.sentenceEn
                zh = it.sentenceZh
            }
        }
        loaded = true
    }

    // 只比字母：连字符、撇号、空格的写法差异不算错
    fun norm(s: String): String = s.lowercase().filter { it.isLetter() }

    fun submit() {
        if (!loaded || expected.isBlank() || passed) return
        if (typed.isBlank()) {
            blankHit = true
            wrong = false
            container.haptics.soft()
            return
        }
        val first = tries == 0
        tries += 1
        if (norm(typed) == norm(expected)) {
            passed = true
            wrong = false
            blankHit = false
            container.haptics.ok()
            scope.launch {
                delay(850)
                onPassed(first)
            }
        } else {
            wrong = true
            blankHit = false
            container.haptics.fail()
        }
    }

    fun type(ch: String) {
        if (passed || typed.length >= 32) return
        typed += ch.lowercase()
        wrong = false
        blankHit = false
    }

    fun speak(rate: Float) {
        if (expected.isBlank()) return
        say(expected, rate)
    }

    val label = when (kind) {
        "word" -> "单词"
        "phrase" -> "短语"
        else -> "句子"
    }

    Column(Modifier.fillMaxSize().background(WT.Bg)) {
        // 顶栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                WIconView(WIcon.Close, WT.Sub, size = 18.dp)
            }
            Spacer(Modifier.weight(1f))
            Text("默写 · 看中文写英文", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = WT.Sub)
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(40.dp))
        }

        // 提示区：垂直居中在顶栏和键盘之间
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(label, accent.copy(alpha = 0.16f), accent)
                if (pos.isNotBlank()) Pill(pos, WT.Card2, WT.Sub)
            }
            Spacer(Modifier.height(18.dp))
            Text(
                zh.ifBlank { "（这条没有中文提示）" },
                fontSize = if (kind == "sentence") 20.sp else 27.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.3).sp,
                textAlign = TextAlign.Center,
                color = WT.Text,
                modifier = Modifier.fillMaxWidth(),
            )
            if (extra.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    extra,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center,
                    color = WT.Sub,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (ipa.isNotBlank()) {
                    Text(ipa, fontSize = 15.sp, color = WT.Sub, fontFamily = FontFamily.Serif)
                    Spacer(Modifier.width(14.dp))
                }
                RoundIconButton(icon = WIcon.Speaker, tint = accent) { speak(1.0f) }
                Spacer(Modifier.width(10.dp))
                RoundTextButton("慢读") { speak(0.55f) }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "写不对也可以先点发音再听一遍",
                fontSize = 11.sp,
                color = WT.Sub.copy(alpha = 0.8f),
            )
            Spacer(Modifier.height(10.dp))
            }
        }

        // 输入预览
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .height(58.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (wrong) WT.Red.copy(alpha = 0.10f) else WT.Card)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (typed.isEmpty()) {
                Text(
                    "点下面的键盘输入",
                    fontSize = 14.sp,
                    color = WT.Sub.copy(alpha = 0.7f),
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        typed,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 3.sp,
                        fontFamily = FontFamily.Monospace,
                        color = if (wrong) WT.Red else WT.Text,
                    )
                    val carets = rememberInfiniteTransition(label = "caret")
                    val a by carets.animateFloat(
                        initialValue = 0.15f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
                        label = "caretAlpha",
                    )
                    if (!passed) {
                        Box(
                            Modifier
                                .padding(start = 2.dp)
                                .width(2.dp)
                                .height(22.dp)
                                .alpha(a)
                                .background(accent),
                        )
                    }
                }
            }
        }

        // 反馈条：固定高度，出现错误也不会顶动键盘
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            when {
                passed -> Text(
                    "✓ 拼写正确 · 马上进入下一个",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = WT.Green,
                )

                blankHit -> Text(
                    "先写出这个单词，再提交",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = WT.Orange,
                )

                wrong -> Column {
                    Text(
                        "拼写还不对（第 $tries 次）",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WT.Red,
                    )
                    Text(
                        "一个字母都不能少，再听一遍发音",
                        fontSize = 11.sp,
                        color = WT.Sub,
                    )
                }

                else -> Text(
                    if (expected.isBlank()) "" else "",
                    fontSize = 11.sp,
                    color = WT.Sub,
                )
            }
        }

        // 自绘键盘
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(WT.Bar)
                .padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            KeyRow(ROW1, accent, passed, ::type) { container.haptics.soft() }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.weight(0.5f))
                ROW2.forEach { ch ->
                    KeyCap(ch, Modifier.weight(1f), enabled = !passed) { type(ch) }
                }
                Spacer(Modifier.weight(0.5f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.weight(1f))
                ROW3.forEach { ch -> KeyCap(ch, Modifier.weight(1f), enabled = !passed) { type(ch) } }
                KeyCap(
                    label = "⌫",
                    modifier = Modifier.weight(1.5f),
                    enabled = !passed,
                    tone = KeyTone.Muted,
                ) {
                    if (typed.isNotEmpty()) typed = typed.dropLast(1)
                    wrong = false
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KeyCap(
                    label = "清空",
                    modifier = Modifier.weight(1.6f),
                    enabled = !passed,
                    tone = KeyTone.Muted,
                    textSize = 14,
                ) {
                    typed = ""
                    wrong = false
                    blankHit = false
                }
                KeyCap(
                    label = "提交",
                    modifier = Modifier.weight(3.4f),
                    enabled = !passed,
                    tone = KeyTone.Primary,
                    accent = accent,
                    textSize = 16,
                ) { submit() }
            }
        }
    }
}

private enum class KeyTone { Normal, Muted, Primary }

@Composable
private fun RoundIconButton(icon: WIcon, tint: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(WT.Card2)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        WIconView(icon, tint, size = 18.dp)
    }
}

@Composable
private fun RoundTextButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(42.dp)
            .clip(RoundedCornerShape(21.dp))
            .background(WT.Card2)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = WT.Sub)
    }
}

@Composable
private fun KeyRow(
    keys: List<String>,
    accent: Color,
    passed: Boolean,
    onKey: (String) -> Unit,
    onTapKey: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        keys.forEach { ch ->
            KeyCap(ch, Modifier.weight(1f), enabled = !passed) {
                onTapKey()
                onKey(ch)
            }
        }
    }
}

@Composable
private fun KeyCap(
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tone: KeyTone = KeyTone.Normal,
    accent: Color = WT.Blue,
    textSize: Int = 17,
    onClick: () -> Unit,
) {
    val bg = when (tone) {
        KeyTone.Normal -> WT.Card2
        KeyTone.Muted -> WT.Card.copy(alpha = 0.9f)
        KeyTone.Primary -> accent
    }
    Box(
        modifier = modifier
            .height(if (tone == KeyTone.Primary || label == "清空") 46.dp else 44.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (enabled) bg else bg.copy(alpha = 0.35f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            fontSize = textSize.sp,
            fontWeight = if (tone == KeyTone.Primary) FontWeight.Bold else FontWeight.Medium,
            color = if (tone == KeyTone.Primary) Color.White else WT.Text,
        )
    }
}
