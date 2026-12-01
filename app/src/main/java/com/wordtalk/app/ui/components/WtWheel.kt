package com.wordtalk.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wordtalk.app.ui.theme.WT
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.roundToInt

/** 兜底直径（旧骨架还在用）。实际页面由 AppNav 按屏宽算：屏宽 × 0.86。 */
val WtWheelSize: Dp = 340.dp

/** 转盘占屏宽的比例。UltraPod 那颗盘差不多就是这个数，两侧各留 7%。 */
const val WtWheelWidthRatio = 0.86f

/** 中心键上的内容色：键面都是深色孔，所以默认给一层暖白；浅键自动翻成墨色。 */
val WtWheelKeyInk: Color
    get() = if (WT.WheelKey.luminance() < 0.5f) Color(0xFFF3F0E6) else Color(0xFF14161A)

/** 转盘底边到屏幕底边的固定留白。 */
val WtWheelGap: Dp = 10.dp

/**
 * 常驻转盘的状态（2026-11-30）。
 *
 * 用户的要求：换页面的时候转盘不许动，只有上半部分换。
 * 所以转盘从"每个页面自己画一个"变成"AppNav 底部画一个、页面只登记参数"。
 * 页面在 [SideEffect] 里把 count / index / 各种回调写进来，转盘本体不参与转场动画。
 */
class WtWheelHost {
    var count by mutableIntStateOf(8)
    var index by mutableIntStateOf(0)
    var onIndex: (Int) -> Unit = {}
    var onCommit: () -> Unit = {}
    var onPrev: () -> Unit = {}
    var onMenu: () -> Unit = {}
    var onTick: (() -> Unit)? = null

    /**
     * 中心键里嵌的内容。页面在这里放"当前指向的东西"（图标 / 单词首字母 / 日期），
     * 像录音机键面上那格小窗。读的是快照状态，所以内容会跟着档位自己变。
     */
    var center: (@Composable () -> Unit)? = null
}

/**
 * 页面顶部区域。转盘已经被 AppNav 拿走常驻，这里只负责上半部分铺满。
 * 换页动画只作用于这一块，底下的盘一直待在原地。
 */
@Composable
fun WtWheelTop(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxSize(), content = content)
}

/**
 * 旧骨架（保留给不参与常驻转盘的页面）。
 *
 * 整屏切成两段：上面 [topContent] 吃掉所有剩余高度，下面固定留
 * [WtWheelSize] + [WtWheelGap]。
 */
@Composable
fun WtWheelPage(
    modifier: Modifier = Modifier,
    showWheel: Boolean = true,
    topContent: @Composable ColumnScope.() -> Unit,
    wheel: @Composable () -> Unit,
) {
    Column(modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            content = topContent,
        )
        if (showWheel) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(WtWheelSize),
                contentAlignment = Alignment.Center,
            ) {
                wheel()
            }
            Spacer(Modifier.height(WtWheelGap))
        }
    }
}

/**
 * 转盘（2026-11-30 第四版）。
 *
 * 三条硬规则：
 * 1. 尺寸全局统一：占满屏宽的 86%，页面之间不许出现大小差；
 * 2. 盘面上没有刻度、没有弧、没有指针——它是实体装置，不是仪表；
 *    只有 MENU（上）、双三角（左右）、▼（下）和一颗中心键；
 * 3. 中心键里放"当前指向的东西"（图标 / 单词首字母 / 日期），像录音机里那格小窗。
 *
 * 手感靠三件事：手指角度增量驱动（不是滚动距离）、每过一格一次震动、
 * 以及每格一次极短的外缘高光脉冲（160ms 衰减）。盘本身不转。
 */
@Composable
fun WtWheel(
    count: Int,
    index: Int = 0,
    onIndex: (Int) -> Unit = {},
    onCommit: () -> Unit = {},
    onPrev: () -> Unit = {},
    onMenu: () -> Unit = {},
    onTick: () -> Unit = {},
    modifier: Modifier = Modifier,
    diameter: Dp = WtWheelSize,
    skin: WheelSkin = WheelSkin.Classic,
    centerContent: (@Composable () -> Unit)? = null,
) {
    val n = count.coerceAtLeast(1)
    val step = 360f / n
    val scope = rememberCoroutineScope()
    val idxState = rememberUpdatedState(index)
    val indexCb = rememberUpdatedState(onIndex)
    val tickCb = rememberUpdatedState(onTick)
    var touching by remember { mutableStateOf(false) }

    // 连续累计档位：8→0 不是倒退 8 格，而是顺着再走 1 格。
    // 所有“盘在转”的观感都靠这个值，不能再用 index 直接乘角度。
    var spinTurns by remember { mutableFloatStateOf(index.toFloat()) }
    var spinLastIndex by remember { mutableIntStateOf(index) }
    var spinLastCount by remember { mutableIntStateOf(n) }

    LaunchedEffect(index, n) {
        if (n != spinLastCount) {
            // 换页面（档数变了）：重新对齐，不跨页乱转
            spinLastCount = n
            spinLastIndex = index
            spinTurns = index.toFloat()
        } else if (index != spinLastIndex) {
            // 外部改档（箭头 / 页面逻辑）：按最短方向补一格
            var d = index - spinLastIndex
            if (d > n / 2) d -= n
            if (d < -n / 2) d += n
            spinTurns += d
            spinLastIndex = index
        }
    }

    val flash = remember { Animatable(0f) }

    fun pulse() {
        scope.launch {
            flash.snapTo(1f)
            flash.animateTo(0f, tween(170))
        }
    }

    fun stepBy(dir: Int) {
        if (n <= 1) return
        val next = ((idxState.value + dir) % n + n) % n
        // 先把盘转过去，再改档：最后一格继续往前时，盘是顺着一格走
        spinTurns += dir
        spinLastIndex = next
        indexCb.value(next)
        tickCb.value()
        pulse()
    }

    // 皮肤自己的慢速动画：水波一直在动，唱片/日历的刻度随档位转
    val skinPhase by rememberInfiniteTransition(label = "wheelSkin").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "skinPhase",
    )
    val spin by animateFloatAsState(
        targetValue = spinTurns * 360f / n,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 150f),
        label = "spin",
    )

    // 黑胶盘太黑，深色图标会消失，单独给一套米白
    val ink = if (skin == WheelSkin.Vinyl) Color(0xFFF2EBD9) else WT.WheelInk
    val wheel = WT.Wheel
    val keyColor = WT.WheelKey
    val glow = 0.10f + 0.22f * flash.value

    Box(modifier = modifier.size(diameter), contentAlignment = Alignment.Center) {

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(n) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        touching = true
                        val base = idxState.value
                        var lastAng = angleAt(down.position, c)
                        var lastT = down.uptimeMillis
                        // 累积角位移（不是每帧重算绝对差）：转过 180° 以上也不会翻回去，
                        // 快速甩动时更不会因为角度取模而抖一格。
                        var acc = 0f
                        var turned = 0
                        var vel = 0f   // 平滑后的角速度，deg/s，抬手后给惯性用
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            val a = angleAt(ch.position, c)
                            var d = a - lastAng
                            if (d > 180f) d -= 360f
                            if (d < -180f) d += 360f
                            lastAng = a
                            val dt = (ch.uptimeMillis - lastT).coerceAtLeast(1L)
                            lastT = ch.uptimeMillis
                            // 指数平滑：单帧的抖动压掉，真实甩动保留
                            vel = vel * 0.68f + (d / dt * 1000f) * 0.32f
                            acc += d

                            // 四舍五入而不是截断：截断会让手指"走了一格半还不换档"，
                            // 这是之前手感发滞的主因。
                            val want = (acc / step).roundToInt()
                            if (want != turned) {
                                val delta = want - turned
                                turned = want
                                val next = ((base + want) % n + n) % n
                                // 拖拽也要累计，哪怕转满一圈回到同一档，盘也得走完整圈
                                spinTurns += delta
                                spinLastIndex = next
                                if (next != idxState.value) {
                                    indexCb.value(next)
                                    tickCb.value()
                                    if (abs(delta) >= 1) pulse()
                                }
                            }
                            if (!ch.pressed) break
                        }
                        touching = false

                        // 抬手还有余速：按 0.16s 的滑行时间折算成剩余格数，最多再走 3 格。
                        // 这样"轻轻一拨"就能多跳两档，是"丝滑"最直接的来源。
                        val coast = (vel / step * 0.16f).roundToInt().coerceIn(-3, 3)
                        if (coast != 0) {
                            scope.launch {
                                val dir = if (coast > 0) 1 else -1
                                repeat(abs(coast)) {
                                    delay(64)
                                    stepBy(dir)
                                }
                            }
                        }
                    }
                },
        ) {
            val r = size.minDimension / 2f
            val cx = size.width / 2f
            val cy = size.height / 2f
            val keyR = r * 0.36f
            val outerR = r - 0.5.dp.toPx()
            val mid = Offset(cx, cy)

            drawWheelRing(
                skin = skin,
                outerR = outerR,
                innerR = keyR,
                spinDeg = spin,
                phase = skinPhase,
                base = wheel,
            )

            // 外缘高光：平时极淡，手指按上去变亮，每过一格再脉冲一次
            drawCircle(
                color = Color.White.copy(alpha = if (touching) glow + 0.10f else glow),
                radius = outerR - 0.8.dp.toPx(),
                center = mid,
                style = Stroke(1.4.dp.toPx()),
            )
            drawCircle(
                color = Color.Black.copy(alpha = 0.32f),
                radius = keyR + 2.dp.toPx(),
                center = mid,
                style = Stroke(4.5.dp.toPx()),
            )
        }

        // ── MENU：环上唯一一个"退一层"的按键，点击区只包住图标本身，
        //    不能再覆盖整个上半环，否则每次想转都会误退。──
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = diameter * 0.035f)
                .size(width = diameter * 0.26f, height = diameter * 0.15f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { onMenu() },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(width = diameter * 0.15f, height = diameter * 0.040f)) {
                // MENU 不用文字，画三条渐短的横线：它读起来像"收起/返回列表"
                val w = size.width
                val h = size.height
                for (i in 0..2) {
                    val y = h * (0.18f + i * 0.32f)
                    drawLine(
                        color = ink,
                        start = Offset(w * 0.08f, y),
                        end = Offset(w * (0.92f - i * 0.14f), y),
                        strokeWidth = 2.2.dp.toPx(),
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = diameter * 0.030f)
                .size(width = diameter * 0.16f, height = diameter * 0.28f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { stepBy(-1) },
            contentAlignment = Alignment.Center,
        ) {
            WtDoubleTri(dir = -1f, tint = ink, box = diameter * 0.062f)
        }

        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = diameter * 0.030f)
                .size(width = diameter * 0.16f, height = diameter * 0.28f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { stepBy(1) },
            contentAlignment = Alignment.Center,
        ) {
            WtDoubleTri(dir = 1f, tint = ink, box = diameter * 0.062f)
        }

        // ── ▼：退一件（上一页 / 上一个词）──
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = diameter * 0.035f)
                .size(width = diameter * 0.26f, height = diameter * 0.15f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { onPrev() },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(diameter * 0.045f)) {
                val p = Path().apply {
                    moveTo(size.width * 0.10f, size.height * 0.28f)
                    lineTo(size.width * 0.90f, size.height * 0.28f)
                    lineTo(size.width * 0.50f, size.height * 0.80f)
                    close()
                }
                drawPath(p, ink)
            }
        }

        // ── 中心键：一颗可按的键，里面嵌着"当前指向的东西"。
        //    没给内容时只留一个虚线圈（旧版观感），给了内容就以内容为主。──
        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        val keyScale by animateFloatAsState(
            targetValue = if (pressed) 0.945f else 1f,
            animationSpec = spring(dampingRatio = 0.55f, stiffness = 900f),
            label = "key",
        )
        Box(
            modifier = Modifier
                .size(diameter * 0.36f)
                .scale(keyScale)
                .clip(CircleShape)
                .background(keyColor)
                .clickable(interactionSource = interaction, indication = null) { onCommit() },
            contentAlignment = Alignment.Center,
        ) {
            // 皮肤的中心底：救生圈的水、月历纸、黑胶金标。经典盘不画，保留原键色。
            if (skin != WheelSkin.Classic) {
                Canvas(Modifier.fillMaxSize()) {
                    drawWheelCore(skin, size.minDimension / 2f, skinPhase)
                }
            }
            // 键面外沿一圈极淡的高光，让键看起来是嵌进去的，不是贴上去的
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(
                    color = Color.White.copy(alpha = if (pressed) 0.16f else 0.09f),
                    radius = size.minDimension / 2f - 1.dp.toPx(),
                    style = Stroke(1.2.dp.toPx()),
                )
            }
            if (centerContent == null) {
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(
                        color = Color(0xFFF2EFE6).copy(alpha = if (pressed) 0.42f else 0.22f),
                        radius = size.minDimension * 0.155f,
                        style = Stroke(
                            width = 1.3.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 7f), 0f),
                        ),
                    )
                    drawCircle(
                        color = Color(0xFFF2EFE6).copy(alpha = 0.9f),
                        radius = 1.6.dp.toPx(),
                    )
                }
            } else {
                centerContent()
            }
        }
    }
}

@Composable
private fun WtDoubleTri(dir: Float, tint: Color, box: Dp = 22.dp) {
    Canvas(Modifier.size(box)) {
        val h = size.height * 0.46f
        val w = size.width * 0.24f
        val my = size.height / 2f
        for (k in 0..1) {
            val tipX = if (dir < 0) size.width * (0.21f + k * 0.34f)
            else size.width * (0.79f - k * 0.34f)
            val baseX = if (dir < 0) tipX + w else tipX - w
            val p = Path().apply {
                moveTo(baseX, my - h / 2f)
                lineTo(tipX, my)
                lineTo(baseX, my + h / 2f)
                close()
            }
            drawPath(p, tint)
        }
    }
}

private fun angleAt(p: Offset, center: Offset): Float {
    val dx = p.x - center.x
    val dy = p.y - center.y
    return Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
}
