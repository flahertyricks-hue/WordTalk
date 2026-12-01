package com.wordtalk.app.ui.components

import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 转盘皮肤（2026-12-01）。
 *
 * 用户的原话：给转盘加几个皮肤 —— 救生圈（中间水会动）、月历那种碟（可以转），
 * 再自己发挥几个。现在按页面分配，不额外占设置项：
 *
 *   首页 / 读单词 / 待做页 → 经典（原装盘 + 很淡的刻度，转起来能看出在动）
 *   选择题                → 救生圈（红白圈、麻绳、中间一汪会起伏的水）
 *   日历                  → 月历盘（31 格日期齿、红色窗口，随档位转）
 *   我的                  → 黑胶（唱片纹、金标，随档位转）
 *
 * 所有皮肤只画"环 + 中心底"，按键、MENU、箭头、中心内容仍由 WtWheel 统一叠在上层，
 * 这样换肤不会改变任何操作位置。
 */
enum class WheelSkin { Classic, Lifebuoy, Calendar, Vinyl }

/** 画转盘的外环。spinDeg 是该皮肤自己的装饰转角，phase 用于水波。 */
fun DrawScope.drawWheelRing(
    skin: WheelSkin,
    outerR: Float,
    innerR: Float,
    spinDeg: Float,
    phase: Float,
    base: Color,
) {
    val mid = center
    val ringW = outerR - innerR
    val ring = Path().apply {
        addOval(Rect(mid, outerR))
        addOval(Rect(mid, innerR))
        fillType = PathFillType.EvenOdd
    }
    when (skin) {
        WheelSkin.Classic -> {
            drawPath(
                ring,
                Brush.verticalGradient(
                    listOf(lerp(base, Color.White, 0.07f), base, lerp(base, Color.Black, 0.24f)),
                    startY = mid.y - outerR,
                    endY = mid.y + outerR,
                ),
            )
            // 极淡的一圈刻度：不抢戏，但转动时能看见盘在走
            rotate(spinDeg, mid) {
                repeat(24) { i ->
                    val a = i * 15.0 * PI / 180.0
                    val r0 = innerR + ringW * 0.24f
                    val r1 = innerR + ringW * 0.36f
                    drawLine(
                        color = Color.White.copy(alpha = 0.10f),
                        start = Offset(mid.x + (cos(a) * r0).toFloat(), mid.y + (sin(a) * r0).toFloat()),
                        end = Offset(mid.x + (cos(a) * r1).toFloat(), mid.y + (sin(a) * r1).toFloat()),
                        strokeWidth = 1.2.dp.toPx(),
                    )
                }
            }
        }

        WheelSkin.Lifebuoy -> drawLifebuoyRing(mid, outerR, innerR, ringW)
        WheelSkin.Calendar -> drawCalendarRing(mid, outerR, innerR, ringW, spinDeg)
        WheelSkin.Vinyl -> drawVinylRing(mid, outerR, innerR, ringW, spinDeg)
    }
}

/** 画中心键底。Classic 不动（保留原来的主题键色），其余皮肤覆盖自己的底。 */
fun DrawScope.drawWheelCore(
    skin: WheelSkin,
    keyR: Float,
    phase: Float,
) {
    val mid = center
    when (skin) {
        WheelSkin.Classic -> Unit
        WheelSkin.Lifebuoy -> drawWater(mid, keyR, phase)
        WheelSkin.Calendar -> {
            // 米色纸环 + 深色日期窗：月号压在深窗上，反白才看得清
            drawCircle(Color(0xFFFFF9E8), keyR, mid)
            drawCircle(Color(0xFF4A4438).copy(alpha = 0.55f), keyR, mid, style = Stroke(2.5.dp.toPx()))
            drawCircle(Color(0xFF2B2A26), keyR * 0.84f, mid)
            drawCircle(
                Color(0xFF8C826C).copy(alpha = 0.55f),
                keyR * 0.84f,
                mid,
                style = Stroke(1.dp.toPx()),
            )
            // 纸环上 12 个装订孔
            val holeR = keyR * 0.93f
            repeat(12) { i ->
                val a = (i * 30.0 - 90.0) * PI / 180.0
                drawCircle(
                    color = Color(0xFF8C826C).copy(alpha = 0.45f),
                    radius = 1.4.dp.toPx(),
                    center = Offset(mid.x + (cos(a) * holeR).toFloat(), mid.y + (sin(a) * holeR).toFloat()),
                )
            }
        }
        WheelSkin.Vinyl -> {
            drawCircle(Color(0xFF111111), keyR, mid)
            drawCircle(
                color = Color(0xFFC9A227).copy(alpha = 0.85f),
                radius = keyR * 0.88f,
                center = mid,
                style = Stroke(2.5.dp.toPx()),
            )
            drawCircle(Color(0xFFC9A227).copy(alpha = 0.35f), keyR * 0.22f, mid)
            drawCircle(Color(0xFF0A0A0A), keyR * 0.05f + 1.dp.toPx(), mid)
        }
    }
}

/* ── 救生圈 ───────────────────────────────────────────────── */

private fun DrawScope.drawLifebuoyRing(mid: Offset, outerR: Float, innerR: Float, ringW: Float) {
    val ring = Path().apply {
        addOval(Rect(mid, outerR))
        addOval(Rect(mid, innerR))
        fillType = PathFillType.EvenOdd
    }
    drawPath(
        ring,
        Brush.verticalGradient(
            listOf(Color(0xFFEA6453), Color(0xFFC93E2E), Color(0xFF8F2018)),
            startY = mid.y - outerR,
            endY = mid.y + outerR,
        ),
    )

    // 八段白漆
    val bandR = (outerR + innerR) / 2f
    val bandW = ringW * 0.99f
    repeat(8) { i ->
        rotate(i * 45f, mid) {
            drawArc(
                color = Color(0xFFF4EEDC),
                startAngle = -13f,
                sweepAngle = 26f,
                useCenter = false,
                topLeft = Offset(mid.x - bandR, mid.y - bandR),
                size = Size(bandR * 2f, bandR * 2f),
                style = Stroke(bandW),
            )
        }
    }

    // 外圈麻绳
    drawCircle(
        color = Color(0xFFD8B173),
        radius = bandR,
        center = mid,
        style = Stroke(
            width = 2.2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(
                floatArrayOf(7.dp.toPx(), 5.dp.toPx()),
                0f,
            ),
        ),
    )
    repeat(4) { i ->
        rotate(22.5f + i * 90f, mid) {
            drawLine(
                color = Color(0xFFD8B173),
                start = Offset(mid.x, mid.y - bandR - ringW * 0.16f),
                end = Offset(mid.x, mid.y - bandR + ringW * 0.16f),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }

    drawCircle(Color.Black.copy(alpha = 0.30f), outerR, mid, style = Stroke(2.dp.toPx()))
    drawCircle(Color.White.copy(alpha = 0.14f), innerR, mid, style = Stroke(1.5.dp.toPx()))
}

private fun DrawScope.drawWater(mid: Offset, keyR: Float, phase: Float) {
    val clip = Path().apply { addOval(Rect(mid, keyR)) }
    clipPath(clip) {
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF36A6C9), Color(0xFF127399), Color(0xFF0A4A66)),
                startY = mid.y - keyR,
                endY = mid.y + keyR,
            ),
            topLeft = Offset(mid.x - keyR, mid.y - keyR),
            size = Size(keyR * 2f, keyR * 2f),
        )

        // 三层水波，错开相位
        for (k in 0..2) {
            val baseY = mid.y + keyR * (0.02f + k * 0.19f)
            val amp = keyR * (0.055f + k * 0.014f)
            val water = Path()
            var x = -keyR
            var first = true
            while (x <= keyR) {
                val y = baseY + sin(
                    (x / keyR * 2.3f + phase * 2f * PI.toFloat() + k * 1.9f).toDouble(),
                ).toFloat() * amp
                if (first) {
                    water.moveTo(mid.x + x, y)
                    first = false
                } else {
                    water.lineTo(mid.x + x, y)
                }
                x += keyR / 20f
            }
            water.lineTo(mid.x + keyR, mid.y + keyR)
            water.lineTo(mid.x - keyR, mid.y + keyR)
            water.close()
            drawPath(water, Color(0xFF8FE6F4).copy(alpha = 0.13f + k * 0.07f))
        }

        // 水面反光
        drawCircle(
            color = Color.White.copy(alpha = 0.16f),
            radius = keyR * 0.52f,
            center = Offset(mid.x - keyR * 0.26f, mid.y - keyR * 0.34f),
        )
    }
    // 水面内沿收边：一圈暗影 + 上缘高光，像嵌在圈里的水
    drawCircle(
        color = Color.Black.copy(alpha = 0.30f),
        radius = keyR - 1.dp.toPx(),
        center = mid,
        style = Stroke(2.5.dp.toPx()),
    )
    drawArc(
        color = Color.White.copy(alpha = 0.16f),
        startAngle = 200f,
        sweepAngle = 70f,
        useCenter = false,
        topLeft = Offset(mid.x - keyR + 2.dp.toPx(), mid.y - keyR + 2.dp.toPx()),
        size = Size((keyR - 2.dp.toPx()) * 2f, (keyR - 2.dp.toPx()) * 2f),
        style = Stroke(1.5.dp.toPx()),
    )
}

/* ── 月历盘 ───────────────────────────────────────────────── */

private fun DrawScope.drawCalendarRing(
    mid: Offset,
    outerR: Float,
    innerR: Float,
    ringW: Float,
    spinDeg: Float,
) {
    val ring = Path().apply {
        addOval(Rect(mid, outerR))
        addOval(Rect(mid, innerR))
        fillType = PathFillType.EvenOdd
    }
    drawPath(
        ring,
        Brush.verticalGradient(
            listOf(Color(0xFFF5EEDA), Color(0xFFE2D8C1), Color(0xFFC8BCA2)),
            startY = mid.y - outerR,
            endY = mid.y + outerR,
        ),
    )

    rotate(spinDeg, mid) {
        // 31 个日期齿：每 5 个一根红齿
        repeat(31) { i ->
            val a = (i * 360.0 / 31.0 - 90.0) * PI / 180.0
            val long = i % 5 == 0
            val r0 = innerR + ringW * (if (long) 0.20f else 0.30f)
            val r1 = innerR + ringW * (if (long) 0.56f else 0.44f)
            drawLine(
                color = if (long) Color(0xFF9E3B2A) else Color(0xFF4A4438).copy(alpha = 0.55f),
                start = Offset(mid.x + (cos(a) * r0).toFloat(), mid.y + (sin(a) * r0).toFloat()),
                end = Offset(mid.x + (cos(a) * r1).toFloat(), mid.y + (sin(a) * r1).toFloat()),
                strokeWidth = if (long) 2.2.dp.toPx() else 1.2.dp.toPx(),
            )
        }

        // 一圈细小的日号点，像印在纸上的日历格
        repeat(31) { i ->
            val a = (i * 360.0 / 31.0 - 90.0) * PI / 180.0
            val rr = innerR + ringW * 0.72f
            drawCircle(
                color = Color(0xFF4A4438).copy(alpha = 0.28f),
                radius = 1.1.dp.toPx(),
                center = Offset(mid.x + (cos(a) * rr).toFloat(), mid.y + (sin(a) * rr).toFloat()),
            )
        }
    }

    // 顶部固定的一格红窗，像日历上"今天"的窗口
    val winW = ringW * 0.34f
    val winH = ringW * 0.24f
    val winTop = mid.y - innerR - ringW * 0.52f
    drawRoundRect(
        color = Color(0xFFB5432F),
        topLeft = Offset(mid.x - winW / 2f, winTop),
        size = Size(winW, winH),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
    )
    val winPaint = Paint().apply {
        isAntiAlias = true
        color = android.graphics.Color.parseColor("#FFF4E2")
        textSize = 8.sp.toPx()
        textAlign = Paint.Align.CENTER
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    drawContext.canvas.nativeCanvas.drawText("今天", mid.x, winTop + winH * 0.68f, winPaint)
    drawCircle(Color.Black.copy(alpha = 0.22f), outerR, mid, style = Stroke(2.dp.toPx()))
    drawCircle(Color.White.copy(alpha = 0.35f), innerR, mid, style = Stroke(1.2.dp.toPx()))
}

/* ── 黑胶 ─────────────────────────────────────────────────── */

private fun DrawScope.drawVinylRing(
    mid: Offset,
    outerR: Float,
    innerR: Float,
    ringW: Float,
    spinDeg: Float,
) {
    val ring = Path().apply {
        addOval(Rect(mid, outerR))
        addOval(Rect(mid, innerR))
        fillType = PathFillType.EvenOdd
    }
    drawPath(
        ring,
        Brush.radialGradient(
            listOf(Color(0xFF2C2C2C), Color(0xFF121212), Color(0xFF070707)),
            center = mid,
            radius = outerR,
        ),
    )

    rotate(spinDeg, mid) {
        for (i in 1..24) {
            val rr = innerR + ringW * i / 25f
            drawCircle(
                color = Color.White.copy(alpha = 0.045f),
                radius = rr,
                center = mid,
                style = Stroke(1.dp.toPx()),
            )
        }
        // 一道转起来才明显的光泽
        val bandR = (outerR + innerR) / 2f
        drawArc(
            color = Color.White.copy(alpha = 0.055f),
            startAngle = 205f,
            sweepAngle = 40f,
            useCenter = false,
            topLeft = Offset(mid.x - bandR, mid.y - bandR),
            size = Size(bandR * 2f, bandR * 2f),
            style = Stroke(ringW * 0.26f, cap = StrokeCap.Round),
        )
    }

    drawCircle(
        color = Color(0xFFC9A227).copy(alpha = 0.75f),
        radius = innerR + ringW * 0.10f,
        center = mid,
        style = Stroke(2.5.dp.toPx()),
    )
    drawCircle(Color.Black.copy(alpha = 0.65f), outerR, mid, style = Stroke(2.5.dp.toPx()))
}
