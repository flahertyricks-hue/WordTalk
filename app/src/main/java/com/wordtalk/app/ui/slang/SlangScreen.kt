package com.wordtalk.app.ui.slang

import android.widget.Toast

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wordtalk.app.AppContainer
import com.wordtalk.app.data.SlangEntity
import com.wordtalk.app.ui.components.ConsoleKeys
import com.wordtalk.app.ui.components.WtConsole
import com.wordtalk.app.ui.theme.WT
import kotlinx.coroutines.launch

/**
 * 热词（2026-11-30）。
 *
 * 定位：不是做题。进来就给你一张卡 —— 一个网络热词、它什么意思、
 * 以及"老美遇到这场景会怎么说"。它不进 FSRS、不记对错、不影响今日进度，
 * 所以这一页没有"答对/答错"，只有翻下一张。
 *
 * 键位（2026-11-30 按用户要求改）：下半区只留一颗大键 —— 按一下换一张；
 * 返回是最底下那颗 MENU。想再听一遍英文，点屏里的卡片。
 * 屏里有一层一直在动的底纹（整列活字块随波起伏 + 水波纹），像待机动画，不抢字。
 */
private val LcdInk = Color(0xFF2B3326)
private val LcdMid = Color(0xFF5A6650)
private val LcdDim = Color(0xFF8E987E)

private const val HISTORY_CAP = 40

@Composable
fun SlangScreen(
    container: AppContainer,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val cards = remember { mutableStateListOf<SlangEntity>() }
    var at by remember { mutableIntStateOf(0) }

    val total by produceState(0) {
        value = runCatching { container.repo.slangCount() }.getOrDefault(0)
    }

    val card = cards.getOrNull(at)

    /** 抽一张新的：接到历史后面，并把"前进"那截丢掉（跟浏览器一个道理）。 */
    fun drawNext() {
        scope.launch {
            val cur = cards.getOrNull(at)
            val next = runCatching { container.repo.randomSlang(cur?.id ?: 0) }.getOrNull()
                ?: return@launch
            if (at < cards.lastIndex) {
                cards.subList(at + 1, cards.size).clear()
            }
            cards.add(next)
            at = cards.lastIndex
            if (cards.size > HISTORY_CAP) {
                cards.removeAt(0)
                at = (at - 1).coerceAtLeast(0)
            }
        }
    }

    // 进门先抽一张。抽不到（表空）就停在空态，不做假数据。
    LaunchedEffect(Unit) {
        if (cards.isEmpty()) drawNext()
    }

    // 首次装机的词表是异步灌的：刚进这一页时可能还是 0 条，
    // 灌完这里自动补抽一张，不用用户退出去重进。
    LaunchedEffect(total) {
        if (cards.isEmpty() && total > 0) drawNext()
    }

    // 每换一张，念那句英文 —— 热词的价值一半在"听起来是什么调"。
    LaunchedEffect(at) {
        val s = cards.getOrNull(at) ?: return@LaunchedEffect
        if (s.enSay.isNotBlank()) runCatching { container.tts.speak(s.enSay) }
    }

    WtConsole(
        keys = ConsoleKeys.Pair,
        screen = {
            Box(Modifier.fillMaxSize()) {
                // 屏里一直在动的底纹：活字块慢慢起伏 + 一圈圈水波，
                // 像掌机待机时的小动画，不抢字，只是让屏"活着"。
                LcdLivePaper()

                Column(modifier = Modifier.fillMaxSize()) {
                    // 屏内状态行：左边是栏目名，右边是库里条数
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "SLANG",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.2.sp,
                            color = LcdMid,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = if (total > 0) "$total 条" else "",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = LcdMid,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    ) {
                        // 卡片只是显示，不再兼职按钮：读英文交给左下那颗 SPEAK。
                        Box(
                            Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (card == null) {
                                EmptyBody(loaded = total > 0)
                            } else {
                                SlangBody(card = card)
                            }
                        }

                        // 提示条压在内容区底部，而不是排在 Column 最后：
                        // 排在最后时这几 dp 会被 LCD 的圆角裁掉半行字。
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(15.dp)
                                .background(LcdInk.copy(alpha = 0.06f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (card == null) "NO DATA" else "SPEAK · DRAW · MENU EXIT",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 0.5.sp,
                                color = LcdMid,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        },
        onConfirm = {
            container.haptics.light()
            drawNext()
        },
        onListen = {
            container.haptics.soft()
            cards.getOrNull(at)?.let { s ->
                if (s.enSay.isNotBlank()) {
                    scope.launch {
                        val ok = runCatching { container.tts.speakChecked(s.enSay) }.getOrDefault(false)
                        if (!ok) {
                            // 以前这里静默失败，用户只会觉得"按了没声"。现在明确告诉他缺什么。
                            Toast.makeText(
                                context,
                                "这台机器没有可用的英文语音：系统设置 → 文字转语音，启用一个引擎（国内手机自带的也行）",
                                Toast.LENGTH_LONG,
                            ).show()
                        }
                    }
                }
            }
        },
        onPrevOption = {},
        onNextOption = {},
        onMenu = { onBack() },
    )
}

@Composable
private fun SlangBody(card: SlangEntity) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(horizontal = 6.dp),
    ) {
        // 词本身：字数越多字越小，别把屏撑破
        val termSize = when {
            card.term.length <= 3 -> 56
            card.term.length <= 5 -> 46
            card.term.length <= 7 -> 38
            else -> 30
        }
        Text(
            text = card.term,
            fontSize = termSize.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace,
            letterSpacing = (-1).sp,
            color = LcdInk,
            textAlign = TextAlign.Center,
        )

        if (card.meaning.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            // 老词条的解释是整段话，新补的是短句；长段落收一下字号和行数，
            // 不然会把下面的英文和场景 chip 顶出 LCD。
            val longMeaning = card.meaning.length > 36
            Text(
                text = card.meaning,
                fontSize = if (longMeaning) 11.sp else 12.sp,
                lineHeight = if (longMeaning) 17.sp else 18.sp,
                color = LcdMid,
                textAlign = TextAlign.Center,
                maxLines = if (longMeaning) 6 else 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }

        Spacer(Modifier.height(14.dp))
        Box(
            Modifier
                .width(46.dp)
                .height(1.dp)
                .background(LcdInk.copy(alpha = 0.18f)),
        )
        Spacer(Modifier.height(12.dp))

        Text(
            text = "老美会这么说",
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp,
            color = LcdDim,
        )
        Spacer(Modifier.height(6.dp))
        val saySize = when {
            card.enSay.length <= 16 -> 24
            card.enSay.length <= 28 -> 20
            else -> 17
        }
        Text(
            text = card.enSay,
            fontSize = saySize.sp,
            fontWeight = FontWeight.Black,
            color = LcdInk,
            textAlign = TextAlign.Center,
            lineHeight = (saySize + 6).sp,
            modifier = Modifier.padding(horizontal = 8.dp),
        )

        if (card.chips.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                card.chips.forEach { c ->
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .clip(RoundedCornerShape(WT.RadiusSm))
                            .border(1.dp, LcdInk.copy(alpha = 0.22f), RoundedCornerShape(WT.RadiusSm))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(text = c, fontSize = 9.sp, color = LcdMid)
                    }
                }
            }
        }
    }
}

/**
 * 屏里的常动底纹（2026-11-30 第二版：加彩）。
 *
 * 四层叠在一起：
 *  1) 活字块 —— 整列一起升降，一道波从左往右扫；颜色按列在青绿/草绿/琥珀/砖红/蓝之间轮换，
 *     亮度跟着波峰走，波到哪里哪里亮一下；
 *  2) 斜向光带 —— 每 12 秒一道很淡的白光斜着扫过整块屏，像 LCD 的反光；
 *  3) 水波纹 —— 三圈彩色细环，同速往外扩，扩到边上淡掉；
 *  4) 星点 —— 十几颗固定位置的小亮点，错开节奏闪。
 *
 * 都压在很低的透明度上（最亮 0.13 左右），字还是最黑的那层，不抢阅读。
 */
private val PaperTints = listOf(
    Color(0xFF2F7F6A), // 青绿
    Color(0xFF3E7A35), // 草绿
    Color(0xFFB58A2B), // 琥珀
    Color(0xFFB45C5C), // 砖红
    Color(0xFF4A6EA8), // 蓝
)

@Composable
private fun LcdLivePaper() {
    val transition = rememberInfiniteTransition(label = "lcdPaper")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        val twoPi = (Math.PI * 2).toFloat()

        // 1) 活字块：9 列 × 12 行，相位只跟列走
        val cols = 9
        val rows = 12
        val cw = size.width / cols
        val ch = size.height / rows
        val blockW = cw * 0.54f
        val blockH = ch * 0.22f
        val cr = CornerRadius(blockW * 0.12f, blockW * 0.12f)
        for (c in 0 until cols) {
            val p = (phase + c * 0.083f) % 1f
            val s = kotlin.math.sin(p * twoPi)
            val dy = s * ch * 0.24f
            val alpha = 0.060f + 0.100f * (s * 0.5f + 0.5f)
            for (r in 0 until rows) {
                val tint = PaperTints[(c + r / 3) % PaperTints.size]
                drawRoundRect(
                    color = tint.copy(alpha = alpha),
                    topLeft = Offset(c * cw + cw * 0.21f, r * ch + ch * 0.36f + dy),
                    size = Size(blockW, blockH),
                    cornerRadius = cr,
                )
            }
        }

        // 2) 斜向光带：每圈扫一次，rotation 让它是斜的
        val sweep = ((phase * 1.45f) % 1f) * (size.width * 1.5f) - size.width * 0.25f
        rotate(degrees = 16f, pivot = center) {
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.13f),
                        Color.Transparent,
                    ),
                    startX = sweep - size.width * 0.09f,
                    endX = sweep + size.width * 0.09f,
                ),
                topLeft = Offset(-size.width * 0.2f, -size.height * 0.2f),
                size = Size(size.width * 1.4f, size.height * 1.4f),
            )
        }

        // 3) 水波纹：三圈彩色细环
        val ringCenter = Offset(size.width * 0.5f, size.height * 0.44f)
        for (i in 0..2) {
            val p = (phase + i / 3f) % 1f
            val rad = size.minDimension * (0.10f + p * 0.55f)
            val tint = PaperTints[(i * 2) % PaperTints.size]
            drawCircle(
                color = tint.copy(alpha = 0.11f * (1f - p)),
                radius = rad,
                center = ringCenter,
                style = Stroke(width = 1.2.dp.toPx()),
            )
        }

        // 4) 星点：固定位置的小方点，各自错开闪
        val sparks = listOf(
            0.09f to 0.12f, 0.86f to 0.08f, 0.18f to 0.72f, 0.74f to 0.66f,
            0.92f to 0.42f, 0.06f to 0.48f, 0.38f to 0.16f, 0.62f to 0.20f,
            0.30f to 0.88f, 0.80f to 0.90f, 0.50f to 0.06f, 0.44f to 0.60f,
        )
        sparks.forEachIndexed { i, (fx, fy) ->
            val p = (phase * 3f + i * 0.37f) % 1f
            val a = 0.16f * (1f - kotlin.math.abs(p * 2f - 1f))
            if (a > 0.01f) {
                val tint = PaperTints[i % PaperTints.size]
                val sp = 2.6.dp.toPx()
                drawRect(
                    color = tint.copy(alpha = a),
                    topLeft = Offset(size.width * fx, size.height * fy),
                    size = Size(sp, sp),
                )
            }
        }
    }
}

@Composable
private fun EmptyBody(loaded: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = if (loaded) "还没抽到" else "热词表还没进来",
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
            color = LcdInk,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (loaded) "按 RANDOM 再抽一次" else "退出重进一次，让词表灌进来",
            fontSize = 11.sp,
            color = LcdMid,
            textAlign = TextAlign.Center,
        )
    }
}
