package com.wordtalk.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wordtalk.app.ui.theme.WT

/* ──────────────────────────────────────────────────────────────────────────
   掌机外壳配色：这一页唯一允许出现的颜色系统，不跟主题 token 走。
   机器的颜色是固定的，不随主题换。
   ────────────────────────────────────────────────────────────────────────── */

private val ShellLight = Color(0xFFE9E6DC)
private val ShellBase = Color(0xFFD6D2C4)
private val ShellDeep = Color(0xFFB8B4A6)
private val ShellEdge = Color(0xFF8F8B7E)
private val Bezel = Color(0xFF4A4A4E)
private val BezelDeep = Color(0xFF2E2E32)
private val LcdBg = Color(0xFFC9D2B8)
private val LcdInk = Color(0xFF2B3326)
private val LcdMid = Color(0xFF5A6650)
private val LcdDim = Color(0xFF8E987E)
val LcdRev = Color(0xFF3A4334)
private val LcdShadow = Color(0xFFAEB8A0)
private val DpadColor = Color(0xFF3A3A3E)
private val DpadHi = Color(0xFF55555A)
private val DpadLo = Color(0xFF26262A)
// 四颗大键：比十字键再深一档，压在米灰壳上才有分量
private val KeyHi = Color(0xFF5A5A60)
private val KeyFace = Color(0xFF3C3C41)
private val KeyLo = Color(0xFF232327)
private val BtnA = Color(0xFFB5474A)
private val BtnHi = Color(0xFFD87073)
private val BtnLo = Color(0xFF7C2C2F)
private val PillColor = Color(0xFF8F8B84)
private val PillHi = Color(0xFFB4B0A8)
private val PillLo = Color(0xFF5E5B56)
private val LabelInk = Color(0xFF5B5A55)

/** 液晶屏三色，LearnScreen 直接拿去用，保证整页只有这一套色。 */
object Lcd {
    val Bg = LcdBg
    val Ink = LcdInk
    val Mid = LcdMid
    val Dim = LcdDim
}

/**
 * 学新词页：一台竖版掌机，铺满整屏。
 *
 * 上一版机器是固定宽度居中，上下两截空着，像一张贴纸。这一版用 BoxWithConstraints
 * 拿到真实屏宽屏高，机身填满，屏幕按剩余高度自动拉伸，四个键沉在底部。
 * 这是"所有界面自适应"的底线：不再写死任何一个 dp 宽度。
 *
 * 键位（2026-11-30 按用户手绘改）：
 *   左上 听   而右上 ↑
 *   左下 确定 右下 ↓
 * 左右键不再切词——切词只在"确定"上，↑↓ 只负责在选项之间挪光标。
 * 图标是线条符号，像掌机上的丝印，不是彩色图标。
 */
/**
 * 屏幕下半区的键位布局。
 *
 * Four 是学新词页的四颗键（听 / ↑ / 确定 / ↓），也是默认值；
 * Pair 是热词页用的：左"读"右"换一张"，返回走最底下那颗 MENU。
 * 加这个枚举是为了不动 Four 的既有排版。
 */
enum class ConsoleKeys { Four, Pair, Duo }

/**
 * Duo 两颗键的配置：键面左上角一行小字 + 中间线条图标 + 点击动作。
 * 学新词页用它：看词时"读 / 下一个"，做题时"换选项 / 确定"。
 */
class DuoSpec(
    val label: String,
    val glyph: KeyGlyph,
    val onClick: () -> Unit,
)

@Composable
fun WtConsole(
    modifier: Modifier = Modifier,
    screen: @Composable () -> Unit,
    onConfirm: () -> Unit,
    onListen: () -> Unit,
    onPrevOption: () -> Unit,
    onNextOption: () -> Unit,
    onMenu: () -> Unit,
    confirmGlow: Boolean = false,
    listenGlow: Boolean = false,
    keys: ConsoleKeys = ConsoleKeys.Four,
    duoLeft: DuoSpec? = null,
    duoRight: DuoSpec? = null,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // 先取出来：Column 里 maxHeight 会被 ColumnScope 遮住
        val shellH = maxHeight
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(ShellLight, ShellBase, ShellBase, ShellDeep),
                    ),
                ),
        ) {
            // 顶部：品牌凹印 + 电源灯
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "WORDTALK",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.4.sp,
                    color = LabelInk.copy(alpha = 0.85f),
                )
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Brush.radialGradient(listOf(Color(0xFFFF7A5C), Color(0xFFB5382A))))
                        .border(1.dp, Color.Black.copy(alpha = 0.35f), CircleShape),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "POWER",
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.3.sp,
                    color = LabelInk.copy(alpha = 0.65f),
                )
            }

            // 屏幕黑框
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.verticalGradient(listOf(Bezel, BezelDeep)))
                    .border(1.dp, Color.Black.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                    .padding(9.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(7.dp))
                        .background(LcdBg)
                        .border(1.dp, Color.Black.copy(alpha = 0.55f), RoundedCornerShape(7.dp)),
                ) {
                    LcdTexture()
                    Box(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 12.dp)) {
                        screen()
                    }
                }
            }

            // 屏框下沿丝印
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "DOT MATRIX · 8-BIT VOCAB",
                    fontSize = 7.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.5.sp,
                    color = LabelInk.copy(alpha = 0.75f),
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "WORDTALK",
                    fontSize = 7.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.5.sp,
                    color = LabelInk.copy(alpha = 0.75f),
                )
            }

            // 下半区：四颗大键，2×2 排开
            //   左上 听   右上 ↑
            //   左下 确定 右下 ↓
            // 键面不印字，只有线条图标；尺寸跟着屏高走，小屏也不会挤出屏幕。
            val gridH = (shellH * 0.38f).coerceIn(196.dp, 336.dp)
            when (keys) {
                ConsoleKeys.Four -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(gridH),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ConsoleKey(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            glyph = KeyGlyph.Speak,
                            glow = listenGlow,
                            onClick = onListen,
                        )
                        ConsoleKey(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            glyph = KeyGlyph.Up,
                            onClick = onPrevOption,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ConsoleKey(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            glyph = KeyGlyph.Confirm,
                            glow = confirmGlow,
                            onClick = onConfirm,
                        )
                        ConsoleKey(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            glyph = KeyGlyph.Down,
                            onClick = onNextOption,
                        )
                    }
                }

                // 热词页：下半区两颗键 —— 左"读"右"换一张"，返回还是最底下那颗 MENU。
                // 两颗就够了：这页没有对错，也没有上一张下一张。
                ConsoleKeys.Pair -> Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(gridH)
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ConsoleKey(
                        modifier = Modifier.weight(1f).fillMaxHeight(0.56f),
                        glyph = KeyGlyph.Speak,
                        glow = listenGlow,
                        iconSize = 48.dp,
                        corner = 26.dp,
                        silk = "SPEAK",
                        onClick = onListen,
                    )
                    ConsoleKey(
                        modifier = Modifier.weight(1f).fillMaxHeight(0.56f),
                        glyph = KeyGlyph.Refresh,
                        iconSize = 48.dp,
                        corner = 26.dp,
                        silk = "RANDOM",
                        onClick = onConfirm,
                    )
                }

                // 学新词页：两块键盘键。键床比键帽深一档，键帽是米白塑料，
                // 左上角刻字、中间印图标，按下去会真的往下沉一点。
                ConsoleKeys.Duo -> {
                    val l = duoLeft
                    val r = duoRight
                    if (l != null && r != null) {
                        KeyboardDeck(
                            left = l,
                            right = r,
                            height = (gridH * 0.54f).coerceIn(118.dp, 172.dp),
                        )
                    }
                }
            }

            // 最底：MENU 居中，喇叭孔在右下角
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 10.dp),
            ) {
                PillKey(
                    label = "MENU",
                    onClick = onMenu,
                    wide = true,
                    modifier = Modifier.align(Alignment.Center),
                )
                Row(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(6) { i ->
                        Box(
                            modifier = Modifier
                                .padding(start = if (i > 0) 4.dp else 0.dp)
                                .size(width = 3.dp, height = 14.dp)
                                .clip(RoundedCornerShape(1.5.dp))
                                .background(Color.Black.copy(alpha = 0.28f)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LcdTexture() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val step = 3.dp.toPx()
        val path = Path()
        var x = 0f
        while (x < size.width) { path.moveTo(x, 0f); path.lineTo(x, size.height); x += step }
        var y = 0f
        while (y < size.height) { path.moveTo(0f, y); path.lineTo(size.width, y); y += step }
        drawPath(path, LcdDim.copy(alpha = 0.10f), style = Stroke(width = 0.6f))
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        LcdShadow.copy(alpha = 0.42f),
                        Color.Transparent,
                        Color.Transparent,
                        LcdShadow.copy(alpha = 0.22f),
                    ),
                ),
            ),
    )
}

enum class KeyGlyph { Up, Down, Confirm, Speak, Refresh, Next }

/* ──────────────────────────────────────────────────────────────────────────
   大键（2×2）：键帽是一块厚塑料，顶面有高光、下沿有暗边，按下去会缩一点点。
   键面不印字，只有一根线宽一致的图标。
   ────────────────────────────────────────────────────────────────────────── */

@Composable
private fun ConsoleKey(
    modifier: Modifier = Modifier,
    glyph: KeyGlyph,
    glow: Boolean = false,
    iconSize: Dp = 40.dp,
    corner: Dp = 18.dp,
    silk: String? = null,
    onClick: () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(
        targetValue = if (pressed) 0.962f else 1f,
        animationSpec = spring(dampingRatio = 0.42f, stiffness = 1100f),
        label = "consoleKey",
    )
    val r = corner
    Box(
        modifier = modifier
            .graphicsLayer { scaleX = s; scaleY = s }
            .clip(RoundedCornerShape(r))
            .background(
                Brush.verticalGradient(
                    0f to KeyHi,
                    0.55f to KeyFace,
                    1f to KeyLo,
                ),
            )
            .border(1.1.dp, Color.Black.copy(alpha = 0.45f), RoundedCornerShape(r))
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        // 顶面高光 + 底部内阴影，做出键帽的厚度
        Canvas(Modifier.fillMaxSize()) {
            val rp = r.toPx()
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.13f),
                    0.42f to Color.Transparent,
                ),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(rp, rp),
            )
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0.72f to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.28f),
                ),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(rp, rp),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            KeyIcon(
                glyph = glyph,
                tint = if (glow) Color.White else Color.White.copy(alpha = 0.54f),
                iconSize = iconSize,
            )
            if (silk != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = silk,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp,
                    color = Color.White.copy(alpha = 0.34f),
                )
            }
        }
    }
}

/* ──────────────────────────────────────────────────────────────────────────
   键盘键：一块深色键床，上面两颗米白键帽。
   键帽有厚度（底下露出一圈深色键裙），按下去整块下沉，像真的键盘。
   ────────────────────────────────────────────────────────────────────────── */

@Composable
private fun KeyboardDeck(left: DuoSpec, right: DuoSpec, height: Dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.verticalGradient(
                    0f to Color(0xFF3C3C41),
                    1f to Color(0xFF202024),
                ),
            )
            .border(1.dp, Color.Black.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(height),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            KeyboardKey(Modifier.weight(1f).fillMaxHeight(), left)
            KeyboardKey(Modifier.weight(1f).fillMaxHeight(), right)
        }
    }
}

@Composable
private fun KeyboardKey(modifier: Modifier = Modifier, spec: DuoSpec) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sink by animateFloatAsState(
        targetValue = if (pressed) 4f else 0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 1400f),
        label = "kbSink",
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.986f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 1400f),
        label = "kbScale",
    )
    val capShape = RoundedCornerShape(11.dp)
    val ink = Color(0xFF3E3A32)

    Box(modifier = modifier) {
        // 键裙：键帽下面那圈厚厚的塑料
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(y = 5.dp)
                .clip(capShape)
                .background(Color(0xFF111114)),
        )
        // 键帽
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 6.dp)
                .graphicsLayer {
                    translationY = sink.dp.toPx()
                    scaleX = scale
                    scaleY = scale
                }
                .clip(capShape)
                .background(
                    Brush.verticalGradient(
                        0f to Color(0xFFF5F1E5),
                        0.55f to Color(0xFFE4DDCB),
                        1f to Color(0xFFD2CAB6),
                    ),
                )
                .border(1.dp, Color(0xFF8B8577), capShape)
                .clickable(interactionSource = src, indication = null, onClick = spec.onClick),
        ) {
            // 顶面高光 / 下沿阴影，做出塑料的弧面
            Canvas(Modifier.fillMaxSize()) {
                val rr = 11.dp.toPx()
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.6f),
                        0.28f to Color.Transparent,
                    ),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(rr, rr),
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        0.72f to Color.Transparent,
                        1f to Color(0xFF7E7868).copy(alpha = 0.30f),
                    ),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(rr, rr),
                )
            }
            Box(Modifier.fillMaxSize().padding(12.dp)) {
                Text(
                    text = spec.label,
                    modifier = Modifier.align(Alignment.TopStart),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = ink.copy(alpha = 0.72f),
                )
                KeyIcon(
                    glyph = spec.glyph,
                    tint = ink,
                    iconSize = 42.dp,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
    }
}

@Composable
private fun KeyIcon(glyph: KeyGlyph, tint: Color, iconSize: Dp = 40.dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(iconSize)) {
        val w = size.width
        val h = size.height
        val sw = 2.2.dp.toPx()
        fun x(v: Float) = w * v
        fun y(v: Float) = h * v
        when (glyph) {
            KeyGlyph.Up -> {
                drawLine(tint, Offset(x(0.50f), y(0.74f)), Offset(x(0.50f), y(0.28f)), sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(x(0.30f), y(0.46f)), Offset(x(0.50f), y(0.24f)), sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(x(0.70f), y(0.46f)), Offset(x(0.50f), y(0.24f)), sw, cap = StrokeCap.Round)
            }

            KeyGlyph.Down -> {
                drawLine(tint, Offset(x(0.50f), y(0.26f)), Offset(x(0.50f), y(0.72f)), sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(x(0.30f), y(0.54f)), Offset(x(0.50f), y(0.76f)), sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(x(0.70f), y(0.54f)), Offset(x(0.50f), y(0.76f)), sw, cap = StrokeCap.Round)
            }

            KeyGlyph.Confirm -> {
                drawLine(tint, Offset(x(0.22f), y(0.52f)), Offset(x(0.42f), y(0.72f)), sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(x(0.42f), y(0.72f)), Offset(x(0.78f), y(0.28f)), sw, cap = StrokeCap.Round)
            }

            KeyGlyph.Speak -> {
                val cone = Path().apply {
                    moveTo(x(0.14f), y(0.40f))
                    lineTo(x(0.28f), y(0.40f))
                    lineTo(x(0.44f), y(0.22f))
                    lineTo(x(0.44f), y(0.78f))
                    lineTo(x(0.28f), y(0.60f))
                    lineTo(x(0.14f), y(0.60f))
                    close()
                }
                drawPath(cone, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
                // 两道声波
                val cx = x(0.50f)
                val cy = y(0.50f)
                listOf(0.16f, 0.28f).forEach { r ->
                    val rr = w * r
                    drawArc(
                        color = tint,
                        startAngle = -52f,
                        sweepAngle = 104f,
                        useCenter = false,
                        topLeft = Offset(cx - rr, cy - rr),
                        size = androidx.compose.ui.geometry.Size(rr * 2f, rr * 2f),
                        style = Stroke(sw * 0.92f, cap = StrokeCap.Round),
                    )
                }
            }

            // 下一个：一根横线加箭头，键盘上"回车/继续"的意思
            KeyGlyph.Next -> {
                drawLine(tint, Offset(x(0.24f), y(0.50f)), Offset(x(0.72f), y(0.50f)), sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(x(0.52f), y(0.30f)), Offset(x(0.74f), y(0.50f)), sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(x(0.52f), y(0.70f)), Offset(x(0.74f), y(0.50f)), sw, cap = StrokeCap.Round)
            }

            // 换一个：一圈缺口 + 一个箭头，跟掌机上"重抽"的丝印一个意思
            KeyGlyph.Refresh -> {
                val cx = x(0.50f)
                val cy = y(0.50f)
                val rr = w * 0.29f
                drawArc(
                    color = tint,
                    startAngle = -50f,
                    sweepAngle = 282f,
                    useCenter = false,
                    topLeft = Offset(cx - rr, cy - rr),
                    size = Size(rr * 2f, rr * 2f),
                    style = Stroke(sw, cap = StrokeCap.Round),
                )
                val a = Math.toRadians(232.0)
                val cosA = kotlin.math.cos(a)
                val sinA = kotlin.math.sin(a)
                val tipX = cx + (rr * cosA).toFloat()
                val tipY = cy + (rr * sinA).toFloat()
                // 切线方向（顺时针），箭头往回偏 ±28° 张开两根
                val tx = -sinA
                val ty = cosA
                val len = w * 0.17f
                listOf(0.5, -0.5).forEach { off ->
                    val rx = -tx * kotlin.math.cos(off) + ty * kotlin.math.sin(off)
                    val ry = -tx * kotlin.math.sin(off) - ty * kotlin.math.cos(off)
                    drawLine(
                        tint,
                        Offset(tipX, tipY),
                        Offset(tipX + len * rx.toFloat(), tipY + len * ry.toFloat()),
                        sw,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}


/* ──────────────────────────────────────────────────────────────────────────
   胶囊键
   ────────────────────────────────────────────────────────────────────────── */

@Composable
private fun PillKey(
    label: String,
    onClick: () -> Unit,
    wide: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 900f),
        label = "pill",
    )
    Box(
        modifier = modifier
            .graphicsLayer { scaleX = s; scaleY = s }
            .width(if (wide) 86.dp else 58.dp)
            .height(20.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.verticalGradient(listOf(PillHi, PillColor, PillLo)))
            .border(1.dp, Color.Black.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            color = Color.White.copy(alpha = 0.9f),
        )
    }
}
