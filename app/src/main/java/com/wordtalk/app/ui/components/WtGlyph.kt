package com.wordtalk.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 首页六档图标：全部用 Path 手绘，不引任何图片资源。
 *
 * 为什么手绘：一套主题换色只需要改 tint，不需要重画 6 张 PNG；
 * 6 个图标加起来不到 6KB 代码，而 6 张 @3x PNG 至少 30KB，还得为三套主题各出一版。
 * 坐标系统一是 12×12，画的时候按目标尺寸等比缩放。
 */
enum class WtGlyphKind { Book, Pencil, Check, Cross, Blocks, Tv, Gear, Fire, Grid, Calendar, Mic, Speaker, Bubble }

@Composable
fun WtGlyph(
    kind: WtGlyphKind,
    tint: Color,
    size: Dp,
    stroke: Dp = 1.9.dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 12f
        if (s <= 0f) return@Canvas
        val sw = (stroke.value * density) / s
        withTransform({ scale(s, s, Offset.Zero) }) {
            when (kind) {
                WtGlyphKind.Book -> {
                    val p = Path().apply {
                        moveTo(6f, 3.3f)
                        cubicTo(4.9f, 2.3f, 3.2f, 2.1f, 1.8f, 2.5f)
                        lineTo(1.8f, 10.7f)
                        cubicTo(3.2f, 10.3f, 4.9f, 10.5f, 6f, 11.5f)
                        cubicTo(7.1f, 10.5f, 8.8f, 10.3f, 10.2f, 10.7f)
                        lineTo(10.2f, 2.5f)
                        cubicTo(8.8f, 2.1f, 7.1f, 2.3f, 6f, 3.3f)
                        close()
                    }
                    drawPath(p, tint, style = done(sw))
                    drawLine(tint, Offset(6f, 3.3f), Offset(6f, 11.5f), strokeWidth = sw, cap = StrokeCap.Round)
                }

                WtGlyphKind.Pencil -> {
                    val p = Path().apply {
                        moveTo(2f, 10f)
                        lineTo(2.6f, 7.6f)
                        lineTo(8f, 2.4f)
                        lineTo(9.6f, 4f)
                        lineTo(4.4f, 9.4f)
                        close()
                    }
                    drawPath(p, tint, style = done(sw))
                    drawLine(tint, Offset(7.2f, 3.2f), Offset(8.8f, 4.8f), strokeWidth = sw, cap = StrokeCap.Round)
                }

                WtGlyphKind.Check -> {
                    val p = Path().apply {
                        moveTo(2f, 6.4f)
                        lineTo(5f, 9.4f)
                        lineTo(10f, 3.4f)
                    }
                    drawPath(p, tint, style = done(sw))
                }

                WtGlyphKind.Cross -> {
                    drawLine(tint, Offset(3f, 3f), Offset(9f, 9f), strokeWidth = sw, cap = StrokeCap.Round)
                    drawLine(tint, Offset(9f, 3f), Offset(3f, 9f), strokeWidth = sw, cap = StrokeCap.Round)
                }

                WtGlyphKind.Blocks -> {
                    val r = CornerRadius(1f)
                    drawRoundRect(tint, Offset(1.5f, 1.5f), Size(4f, 4f), r, style = done(sw))
                    drawRoundRect(tint, Offset(6.5f, 1.5f), Size(4f, 4f), r, style = done(sw))
                    drawRoundRect(tint, Offset(4f, 6.5f), Size(4f, 4f), r, style = done(sw))
                }

                WtGlyphKind.Tv -> {
                    drawRoundRect(
                        tint,
                        Offset(1f, 3.5f),
                        Size(10f, 7f),
                        CornerRadius(1.5f),
                        style = done(sw),
                    )
                    val p = Path().apply {
                        moveTo(4f, 0.8f)
                        lineTo(6f, 3.3f)
                        lineTo(8f, 0.8f)
                    }
                    drawPath(p, tint, style = done(sw))
                }

                // 调节：三条滑杆 + 三个旋钮（读起来比同心圆更像"设置"）
                WtGlyphKind.Gear -> {
                    val rails = floatArrayOf(3.2f, 6f, 8.8f)
                    val knobs = floatArrayOf(7.6f, 4.2f, 8.4f)
                    rails.forEachIndexed { i, y ->
                        drawLine(tint, Offset(1.6f, y), Offset(10.4f, y), sw)
                        drawCircle(tint, radius = 1.25f, center = Offset(knobs[i], y))
                    }
                }

                WtGlyphKind.Fire -> {
                    val p = Path().apply {
                        moveTo(6f, 1.2f)
                        cubicTo(7.4f, 3.2f, 9.6f, 4.6f, 9.6f, 7.2f)
                        cubicTo(9.6f, 9.6f, 7.9f, 11f, 6f, 11f)
                        cubicTo(4.1f, 11f, 2.4f, 9.6f, 2.4f, 7.2f)
                        cubicTo(2.4f, 5.4f, 3.6f, 4.4f, 4.6f, 3f)
                        cubicTo(4.9f, 4.2f, 5.2f, 4.8f, 5.8f, 5.2f)
                        cubicTo(6.1f, 3.8f, 6.1f, 2.4f, 6f, 1.2f)
                        close()
                    }
                    drawPath(p, tint, style = done(sw))
                }

                WtGlyphKind.Calendar -> {
                    drawRoundRect(
                        tint,
                        Offset(1.4f, 2.6f),
                        Size(9.2f, 8.4f),
                        CornerRadius(1.3f),
                        style = done(sw),
                    )
                    drawLine(tint, Offset(1.4f, 5.2f), Offset(10.6f, 5.2f), sw)
                    drawLine(tint, Offset(3.6f, 0.9f), Offset(3.6f, 3.4f), sw)
                    drawLine(tint, Offset(8.4f, 0.9f), Offset(8.4f, 3.4f), sw)
                    drawCircle(tint, radius = 0.85f, center = Offset(6f, 8f))
                }

                WtGlyphKind.Grid -> {
                    val r = CornerRadius(0.8f)
                    drawRoundRect(tint, Offset(1.2f, 1.2f), Size(4f, 4f), r, style = done(sw))
                    drawRoundRect(tint, Offset(6.8f, 1.2f), Size(4f, 4f), r, style = done(sw))
                    drawRoundRect(tint, Offset(1.2f, 6.8f), Size(4f, 4f), r, style = done(sw))
                    drawRoundRect(tint, Offset(6.8f, 6.8f), Size(4f, 4f), r, style = done(sw))
                }

                // 话筒：读单词入口。胶囊麦头 + U 形托 + 立杆，线条版不填色。
                WtGlyphKind.Mic -> {
                    drawRoundRect(
                        tint,
                        Offset(4.4f, 1.1f),
                        Size(3.2f, 6.0f),
                        CornerRadius(1.6f),
                        style = done(sw),
                    )
                    val p = Path().apply {
                        moveTo(2.3f, 5.4f)
                        lineTo(2.3f, 6.6f)
                        cubicTo(2.3f, 8.6f, 3.9f, 10.0f, 6f, 10.0f)
                        cubicTo(8.1f, 10.0f, 9.7f, 8.6f, 9.7f, 6.6f)
                        lineTo(9.7f, 5.4f)
                    }
                    drawPath(p, tint, style = done(sw))
                    drawLine(tint, Offset(6f, 10.0f), Offset(6f, 11.4f), sw, StrokeCap.Round)
                }

                // 对话气泡：热词入口。气泡里点两个点，读起来像"有人在说话"，
                // 和台词那台电视、读单词那支麦都区分得开。
                WtGlyphKind.Bubble -> {
                    val body = Path().apply {
                        moveTo(2.2f, 2.6f)
                        lineTo(9.8f, 2.6f)
                        cubicTo(11.0f, 2.6f, 11.2f, 3.4f, 11.2f, 4.2f)
                        lineTo(11.2f, 7.4f)
                        cubicTo(11.2f, 8.2f, 10.8f, 8.8f, 9.8f, 8.8f)
                        lineTo(5.6f, 8.8f)
                        lineTo(3.2f, 10.9f)
                        lineTo(3.4f, 8.8f)
                        lineTo(2.2f, 8.8f)
                        cubicTo(1.2f, 8.8f, 0.8f, 8.2f, 0.8f, 7.4f)
                        lineTo(0.8f, 4.2f)
                        cubicTo(0.8f, 3.4f, 1.2f, 2.6f, 2.2f, 2.6f)
                        close()
                    }
                    drawPath(body, tint, style = done(sw))
                    drawCircle(tint, radius = 0.62f, center = Offset(4.0f, 5.7f))
                    drawCircle(tint, radius = 0.62f, center = Offset(6.0f, 5.7f))
                    drawCircle(tint, radius = 0.62f, center = Offset(8.0f, 5.7f))
                }

                // 喇叭：听音。锥形箱体 + 两道声波弧，不用文字也能读成"出声"。
                WtGlyphKind.Speaker -> {
                    val body = Path().apply {
                        moveTo(1.6f, 4.6f)
                        lineTo(3.8f, 4.6f)
                        lineTo(6.4f, 2.2f)
                        lineTo(6.4f, 9.8f)
                        lineTo(3.8f, 7.4f)
                        lineTo(1.6f, 7.4f)
                        close()
                    }
                    drawPath(body, tint, style = done(sw))
                    val arc1 = Path().apply {
                        moveTo(8.1f, 4.4f)
                        cubicTo(9.0f, 5.2f, 9.0f, 6.8f, 8.1f, 7.6f)
                    }
                    drawPath(arc1, tint, style = Stroke(sw, cap = StrokeCap.Round))
                    val arc2 = Path().apply {
                        moveTo(9.6f, 3.2f)
                        cubicTo(11.0f, 4.7f, 11.0f, 7.3f, 9.6f, 8.8f)
                    }
                    drawPath(arc2, tint, style = Stroke(sw, cap = StrokeCap.Round))
                }
            }
        }
    }
}

private fun done(w: Float): Stroke = Stroke(
    width = w,
    cap = StrokeCap.Round,
    join = StrokeJoin.Round,
)
