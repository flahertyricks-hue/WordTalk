package com.wordtalk.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wordtalk.app.ui.theme.WT
import kotlin.math.cos
import kotlin.math.sin

/**
 * 页内小转盘（2026-12-01 重做）。
 *
 * 上一版的问题：环是纯色平涂、答案药丸贴在环上但底太透（深色主题下几乎看不见），
 * 中心汉语字号固定，长释义会溢出中心键；而且选答案时盘面没有任何"转"的感觉。
 *
 * 这一版：
 *   · 和底部大盘共用 [drawWheelRing] / [drawWheelCore]，材质、皮肤完全一致；
 *   · 四个答案做成实心键帽：未选=米白底黑字，选中=黑底米白字 + 金边 + 抬起；
 *   · 选答案时整圈装饰刻度转 90°，能看出"盘在换档"；
 *   · 中心释义按字数自动缩字号，最多三行，绝不溢出键面；
 *   · 仍保持"只看不摸"：所有操作走下面那颗大盘。
 */
@Composable
fun WtMiniWheel(
    diameter: Dp,
    centerText: String,
    options: List<String>,
    selected: Int,
    correctIndex: Int? = null,
    wrongIndex: Int? = null,
    modifier: Modifier = Modifier,
    skin: WheelSkin = WheelSkin.Lifebuoy,
) {
    val ink = WT.WheelInk
    val wheel = WT.Wheel
    val keyColor = WT.WheelKey
    val lightWheel = wheel.luminance() > 0.5f
    val rDp = diameter / 2

    val phase by rememberInfiniteTransition(label = "miniSkin").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )
    // 选答案也顺着转：3→0 是再走一格，不是倒回 270°
    var spinTurns by remember { mutableFloatStateOf(selected.toFloat()) }
    var spinLast by remember { mutableIntStateOf(selected) }
    LaunchedEffect(selected) {
        if (selected != spinLast) {
            var d = selected - spinLast
            if (d > 2) d -= 4
            if (d < -2) d += 4
            spinTurns += d
            spinLast = selected
        }
    }
    val spin by animateFloatAsState(
        targetValue = -spinTurns * 90f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 220f),
        label = "miniSpin",
    )

    Box(
        modifier = modifier.size(diameter),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val keyR = r * 0.44f
            val outerR = r - 0.5.dp.toPx()
            val mid = center

            drawWheelRing(
                skin = skin,
                outerR = outerR,
                innerR = keyR,
                spinDeg = spin,
                phase = phase,
                base = wheel,
            )
            // 外缘细高光
            drawCircle(
                color = Color.White.copy(alpha = 0.10f),
                radius = outerR - 0.8.dp.toPx(),
                center = mid,
                style = androidx.compose.ui.graphics.drawscope.Stroke(1.2.dp.toPx()),
            )
            // 中心键：先铺键色，再叠皮肤底
            drawCircle(color = keyColor, radius = keyR, center = mid)
            drawWheelCore(skin, keyR, phase)
            // 救生圈的水面比较花，压一层暗纱保证汉语清楚
            if (skin == WheelSkin.Lifebuoy) {
                drawCircle(Color.Black.copy(alpha = 0.28f), keyR * 0.92f, mid)
            }
            // 内孔阴影，让键看起来嵌进去
            drawCircle(
                color = Color.Black.copy(alpha = 0.30f),
                radius = keyR + 1.5.dp.toPx(),
                center = mid,
                style = androidx.compose.ui.graphics.drawscope.Stroke(3.5.dp.toPx()),
            )
        }

        // 四个答案：上 / 右 / 下 / 左
        options.forEachIndexed { i, option ->
            val angle = Math.toRadians(90.0 * i)
            val rr = rDp.value * 0.70f
            val dx = (sin(angle) * rr).toFloat()
            val dy = (-cos(angle) * rr).toFloat()
            val isSel = i == selected
            val isRight = correctIndex == i
            val isWrong = wrongIndex == i

            val plate = when {
                isRight -> Color(0xFF2E8B57)
                isWrong -> Color(0xFFC75B2A)
                isSel -> Color(0xFF14161A)
                else -> Color(0xFFFCF7EA)
            }
            val fg = when {
                isRight || isWrong -> Color(0xFFF7F3E7)
                isSel -> Color(0xFFF5F0E1)
                else -> Color(0xFF17181A)
            }
            val edge = when {
                isRight -> Color(0xFF1E6B40)
                isWrong -> Color(0xFF8F3D18)
                isSel -> Color(0xFFD9A441)
                else -> Color.Black.copy(alpha = 0.30f)
            }
            val font = when {
                option.length <= 4 -> 15.sp
                option.length <= 6 -> 13.5.sp
                option.length <= 8 -> 12.sp
                else -> 10.5.sp
            }
            val lift by animateFloatAsState(
                targetValue = if (isSel) 1.07f else 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
                label = "pill$i",
            )

            Box(
                modifier = Modifier
                    .offset(dx.dp, dy.dp)
                    .widthIn(min = 48.dp, max = (diameter.value * 0.40f).dp)
                    .shadow(if (isSel) 7.dp else 2.dp, RoundedCornerShape(10.dp))
                    .clip(RoundedCornerShape(10.dp))
                    .background(plate)
                    .border(if (isSel) 2.dp else 1.dp, edge, RoundedCornerShape(10.dp))
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier.scale(lift),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = option,
                        fontSize = font,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = if (isSel || isRight || isWrong) FontWeight.Bold else FontWeight.Medium,
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        // 中心键：自动缩字号，长释义不再顶出键面
        val fs = when {
            centerText.length <= 3 -> 21.sp
            centerText.length <= 5 -> 19.sp
            centerText.length <= 8 -> 16.sp
            centerText.length <= 11 -> 14.sp
            else -> 12.sp
        }
        Box(
            modifier = Modifier.size(diameter * 0.38f),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = centerText,
                fontSize = fs,
                lineHeight = fs * 1.18f,
                fontWeight = FontWeight.Black,
                color = if (skin == WheelSkin.Lifebuoy) Color(0xFFF7F4E9) else WtWheelKeyInk.copy(alpha = 0.94f),
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
    }
}
