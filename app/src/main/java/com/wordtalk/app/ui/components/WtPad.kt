package com.wordtalk.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wordtalk.app.ui.theme.WT

private enum class ArrowDir { Up, Down, Left, Right }

/** 四键面板的占位边长。 */
val WtPadSize: Dp = 320.dp

/** 街机键的四张色卡：面亮、面暗。 */
private data class KeyPaint(val lit: Color, val deep: Color)

private val KEY_ORANGE = KeyPaint(Color(0xFFFFB252), Color(0xFFDE7E14))
private val KEY_GREEN = KeyPaint(Color(0xFF62CC62), Color(0xFF2C8A34))
private val KEY_RED = KeyPaint(Color(0xFFFF6A6A), Color(0xFFC22C2C))
private val KEY_BLUE = KeyPaint(Color(0xFF6FC7FF), Color(0xFF2A83C8))

/**
 * 学新词页的操作面板：四颗街机按键。
 *
 * 造型照着一张老式按钮图做：外面一圈浅灰厚壳，里面一块彩色面，
 * 面上半部压一道白高光——那层高光就是"光泽"的全部来源，没有它就成了四块塑料。
 *
 * 四色分工：橙=确定、绿=下一个、红=上一步、蓝=读。
 * 红绿各占进退，橙比蓝重，拇指优先够到的是确认。
 *
 * 箭头一律朝中心，四个箭头合起来是个收拢的十字。
 * 进场时四颗键从中心散开，边飞边由正圆拉成圆角方键，落位弹一下。
 */
@Composable
fun WtPad(
    modifier: Modifier = Modifier,
    onSpeak: () -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onCommit: () -> Unit,
    speakLabel: String = "读",
    backLabel: String = "上一步",
    nextLabel: String = "下一个",
    centerLabel: String = "确定",
    centerEnabled: Boolean = true,
    speakActive: Boolean = false,
) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        appear.animateTo(1f, tween(560, easing = FastOutSlowInEasing))
    }
    val p = appear.value

    val keyLong = 136.dp
    val keyShort = 84.dp
    val ring = 90.dp

    Box(modifier = modifier.size(WtPadSize), contentAlignment = Alignment.Center) {

        ArrowKey(
            label = centerLabel,
            dir = ArrowDir.Down,
            paint = KEY_ORANGE,
            w = keyLong,
            h = keyShort,
            tx = 0.dp,
            ty = -ring,
            progress = p,
            enabled = centerEnabled,
            onClick = onCommit,
        )

        ArrowKey(
            label = speakLabel,
            dir = ArrowDir.Up,
            paint = KEY_BLUE,
            w = keyLong,
            h = keyShort,
            tx = 0.dp,
            ty = ring,
            progress = p,
            glow = speakActive,
            onClick = onSpeak,
        )

        ArrowKey(
            label = backLabel,
            dir = ArrowDir.Right,
            paint = KEY_RED,
            w = keyShort,
            h = keyLong,
            tx = -ring,
            ty = 0.dp,
            progress = p,
            onClick = onBack,
        )

        ArrowKey(
            label = nextLabel,
            dir = ArrowDir.Left,
            paint = KEY_GREEN,
            w = keyShort,
            h = keyLong,
            tx = ring,
            ty = 0.dp,
            progress = p,
            onClick = onNext,
        )
    }
}

@Composable
private fun ArrowKey(
    label: String,
    dir: ArrowDir,
    paint: KeyPaint,
    w: Dp,
    h: Dp,
    tx: Dp,
    ty: Dp,
    progress: Float,
    onClick: () -> Unit,
    enabled: Boolean = true,
    glow: Boolean = false,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val press by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 900f),
        label = "keypress",
    )

    // 水滴 → 方键：圆角从"半边长"收到 20dp
    val maxR = maxOf(w.value, h.value) / 2f
    val outerR = (maxR + (20f - maxR) * progress).dp
    val outer = RoundedCornerShape(outerR)
    val inner = RoundedCornerShape((outerR - 7.dp).coerceAtLeast(2.dp))

    val slide = 1f - progress
    val scale = 0.50f + 0.50f * progress

    // 外壳：浅灰厚边，上亮下暗，做出注塑件的厚度
    val rimTop = if (enabled) Color(0xFFF7F7F4) else Color(0xFFE9E9E6)
    val rimBottom = if (enabled) Color(0xFFC6C6C1) else Color(0xFFDBDBD7)

    val lit = if (enabled) paint.lit else paint.lit.copy(alpha = 0.42f)
    val deep = if (enabled) paint.deep else paint.deep.copy(alpha = 0.35f)

    val textColor = Color.White.copy(alpha = if (enabled) 0.97f else 0.55f)
    val textShadow = Shadow(
        color = Color.Black.copy(alpha = 0.32f),
        offset = Offset(0f, 1.2f),
        blurRadius = 2f,
    )

    Box(
        modifier = Modifier
            .offset(x = tx, y = ty)
            .graphicsLayer {
                translationX = -tx.toPx() * slide
                translationY = -ty.toPx() * slide
                scaleX = scale * press
                scaleY = scale * press
            }
            .size(width = w, height = h)
            .shadow(
                elevation = if (enabled) 9.dp else 3.dp,
                shape = outer,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.30f),
                spotColor = Color.Black.copy(alpha = 0.30f),
            )
            .clip(outer)
            .background(Brush.verticalGradient(listOf(rimTop, rimBottom)))
            .padding(7.dp)
            .clickable(
                interactionSource = src,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
    ) {
        // 彩色面
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(inner)
                .background(Brush.verticalGradient(listOf(lit, deep))),
        ) {
            // 光泽：上半部的白渐变，边缘快速衰减
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(0.46f)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.42f),
                                Color.White.copy(alpha = 0.10f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )

            // 底部一道内阴影，面才不是平的
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(10.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.14f)),
                        ),
                    ),
            )

            if (glow) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(2.dp, Color.White.copy(alpha = 0.9f), inner),
                )
            }

            if (dir == ArrowDir.Up || dir == ArrowDir.Down) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    if (dir == ArrowDir.Down) {
                        Text(
                            text = label,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor,
                            style = TextStyle(shadow = textShadow),
                        )
                        Spacer(Modifier.height(5.dp))
                        Tri(dir, textColor.copy(alpha = 0.86f), 19.dp, textShadow)
                    } else {
                        Tri(dir, textColor.copy(alpha = 0.86f), 19.dp, textShadow)
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = label,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor,
                            style = TextStyle(shadow = textShadow),
                        )
                    }
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    Text(
                        text = label,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor,
                        style = TextStyle(shadow = textShadow),
                    )
                    Spacer(Modifier.height(7.dp))
                    Tri(dir, textColor.copy(alpha = 0.86f), 19.dp, textShadow)
                }
            }
        }
    }
}

@Composable
private fun Tri(dir: ArrowDir, color: Color, size: Dp, shadow: Shadow) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path()
        when (dir) {
            ArrowDir.Down -> {
                path.moveTo(0f, 0f); path.lineTo(w, 0f); path.lineTo(w / 2f, h); path.close()
            }

            ArrowDir.Up -> {
                path.moveTo(w / 2f, 0f); path.lineTo(w, h); path.lineTo(0f, h); path.close()
            }

            ArrowDir.Left -> {
                path.moveTo(w, 0f); path.lineTo(w, h); path.lineTo(0f, h / 2f); path.close()
            }

            ArrowDir.Right -> {
                path.moveTo(0f, 0f); path.lineTo(0f, h); path.lineTo(w, h / 2f); path.close()
            }
        }
        // 轻微下移阴影，让三角从面上浮起
        translate(0f, 1.2f) {
            drawPath(path, shadow.color)
        }
        drawPath(path, color)
    }
}
