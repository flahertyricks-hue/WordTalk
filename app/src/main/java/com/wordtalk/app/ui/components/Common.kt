package com.wordtalk.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wordtalk.app.ui.theme.WT

/**
 * 全 App 的矢量图标。系统 emoji 在不同机器上渲染差异太大（深色底上常常糊成一块色斑），
 * 所以底栏、按钮、列表行统一用 Canvas 画的这套。
 */
enum class WIcon { Home, Plus, Person, Back, Forward, Speaker, Card, Check, Close, Info, Clock, Sun, Ticket, Phonetic, Sparkle, Cloud }

@Composable
fun WIconView(
    icon: WIcon,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
) {
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension
        val sw = s * 0.11f
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
            drawLine(
                color = tint,
                start = Offset(s * x1, s * y1),
                end = Offset(s * x2, s * y2),
                strokeWidth = sw,
                cap = StrokeCap.Round,
            )
        }

        when (icon) {
            WIcon.Home -> {
                val roof = Path().apply {
                    moveTo(s * 0.08f, s * 0.50f)
                    lineTo(s * 0.50f, s * 0.14f)
                    lineTo(s * 0.92f, s * 0.50f)
                }
                drawPath(roof, tint, style = Stroke(sw, cap = StrokeCap.Round))
                val body = Path().apply {
                    moveTo(s * 0.19f, s * 0.46f)
                    lineTo(s * 0.19f, s * 0.88f)
                    lineTo(s * 0.81f, s * 0.88f)
                    lineTo(s * 0.81f, s * 0.46f)
                }
                drawPath(body, tint, style = Stroke(sw, cap = StrokeCap.Round))
            }

            WIcon.Plus -> {
                line(0.5f, 0.12f, 0.5f, 0.88f)
                line(0.12f, 0.5f, 0.88f, 0.5f)
            }

            WIcon.Person -> {
                drawCircle(tint, radius = s * 0.15f, center = Offset(s * 0.5f, s * 0.30f))
                drawArc(
                    color = tint,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(s * 0.16f, s * 0.52f),
                    size = Size(s * 0.68f, s * 0.52f),
                    style = Stroke(sw, cap = StrokeCap.Round),
                )
            }

            WIcon.Back -> {
                line(0.62f, 0.14f, 0.32f, 0.5f)
                line(0.32f, 0.5f, 0.62f, 0.86f)
            }

            WIcon.Forward -> {
                line(0.38f, 0.14f, 0.68f, 0.5f)
                line(0.68f, 0.5f, 0.38f, 0.86f)
            }

            WIcon.Speaker -> {
                val body = Path().apply {
                    moveTo(s * 0.14f, s * 0.38f)
                    lineTo(s * 0.30f, s * 0.38f)
                    lineTo(s * 0.48f, s * 0.20f)
                    lineTo(s * 0.48f, s * 0.80f)
                    lineTo(s * 0.30f, s * 0.62f)
                    lineTo(s * 0.14f, s * 0.62f)
                    close()
                }
                drawPath(body, tint)
                drawArc(
                    color = tint,
                    startAngle = -55f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = Offset(s * 0.42f, s * 0.26f),
                    size = Size(s * 0.40f, s * 0.48f),
                    style = Stroke(sw * 0.85f, cap = StrokeCap.Round),
                )
                drawArc(
                    color = tint,
                    startAngle = -50f,
                    sweepAngle = 100f,
                    useCenter = false,
                    topLeft = Offset(s * 0.42f, s * 0.12f),
                    size = Size(s * 0.54f, s * 0.76f),
                    style = Stroke(sw * 0.7f, cap = StrokeCap.Round),
                )
            }

            WIcon.Card -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(s * 0.20f, s * 0.12f),
                    size = Size(s * 0.58f, s * 0.76f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(s * 0.10f),
                    style = Stroke(sw * 0.9f, cap = StrokeCap.Round),
                )
                drawRoundRect(
                    color = tint.copy(alpha = 0.55f),
                    topLeft = Offset(s * 0.32f, s * 0.20f),
                    size = Size(s * 0.58f, s * 0.76f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(s * 0.10f),
                    style = Stroke(sw * 0.9f, cap = StrokeCap.Round),
                )
            }

            WIcon.Check -> {
                line(0.16f, 0.55f, 0.40f, 0.78f)
                line(0.40f, 0.78f, 0.86f, 0.24f)
            }

            WIcon.Close -> {
                line(0.20f, 0.20f, 0.80f, 0.80f)
                line(0.80f, 0.20f, 0.20f, 0.80f)
            }

            WIcon.Info -> {
                drawCircle(tint, radius = s * 0.40f, center = Offset(s * 0.5f, s * 0.5f), style = Stroke(sw))
                line(0.5f, 0.28f, 0.5f, 0.34f)
                line(0.5f, 0.44f, 0.5f, 0.70f)
            }

            WIcon.Clock -> {
                drawCircle(tint, radius = s * 0.40f, center = Offset(s * 0.5f, s * 0.5f), style = Stroke(sw))
                line(0.5f, 0.5f, 0.5f, 0.26f)
                line(0.5f, 0.5f, 0.68f, 0.58f)
            }

            WIcon.Sun -> {
                drawCircle(tint, radius = s * 0.20f, center = Offset(s * 0.5f, s * 0.5f), style = Stroke(sw * 0.9f))
                val rays = listOf(
                    floatArrayOf(0.5f, 0.08f, 0.5f, 0.20f),
                    floatArrayOf(0.5f, 0.80f, 0.5f, 0.92f),
                    floatArrayOf(0.08f, 0.5f, 0.20f, 0.5f),
                    floatArrayOf(0.80f, 0.5f, 0.92f, 0.5f),
                    floatArrayOf(0.20f, 0.20f, 0.28f, 0.28f),
                    floatArrayOf(0.72f, 0.72f, 0.80f, 0.80f),
                    floatArrayOf(0.72f, 0.28f, 0.80f, 0.20f),
                    floatArrayOf(0.20f, 0.72f, 0.28f, 0.80f),
                )
                rays.forEach { r ->
                    drawLine(
                        color = tint,
                        start = Offset(s * r[0], s * r[1]),
                        end = Offset(s * r[2], s * r[3]),
                        strokeWidth = sw * 0.85f,
                        cap = StrokeCap.Round,
                    )
                }
            }

            // 登机牌：左边票面 + 右侧撕票副券
            WIcon.Ticket -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(s * 0.06f, s * 0.20f),
                    size = Size(s * 0.88f, s * 0.60f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(s * 0.10f),
                    style = Stroke(sw * 0.9f, cap = StrokeCap.Round),
                )
                val x = s * 0.68f
                var y = s * 0.22f
                while (y < s * 0.78f) {
                    drawLine(
                        color = tint.copy(alpha = 0.45f),
                        start = Offset(x, y),
                        end = Offset(x, y + s * 0.05f),
                        strokeWidth = sw * 0.6f,
                        cap = StrokeCap.Round,
                    )
                    y += s * 0.10f
                }
                drawCircle(tint.copy(alpha = 0.7f), s * 0.09f, Offset(x, s * 0.20f))
                drawCircle(tint.copy(alpha = 0.7f), s * 0.09f, Offset(x, s * 0.80f))
                line(0.14f, 0.56f, 0.52f, 0.56f)
                line(0.14f, 0.36f, 0.34f, 0.36f)
            }

            // 音标：竖条波形 + 一点
            WIcon.Phonetic -> {
                val bars = listOf(
                    floatArrayOf(0.12f, 0.46f, 0.88f),
                    floatArrayOf(0.28f, 0.30f, 0.70f),
                    floatArrayOf(0.44f, 0.16f, 0.56f),
                    floatArrayOf(0.60f, 0.34f, 0.62f),
                    floatArrayOf(0.76f, 0.24f, 0.66f),
                )
                bars.forEach { b ->
                    drawLine(
                        color = tint,
                        start = Offset(s * b[0], s * b[1]),
                        end = Offset(s * b[0], s * b[2]),
                        strokeWidth = sw * 0.95f,
                        cap = StrokeCap.Round,
                    )
                }
                drawCircle(tint, radius = s * 0.10f, center = Offset(s * 0.44f, s * 0.86f))
            }

            // 云：三个圆 + 一段圆角底
            WIcon.Cloud -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(s * 0.10f, s * 0.52f),
                    size = Size(s * 0.76f, s * 0.26f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(s * 0.13f),
                )
                drawCircle(tint, s * 0.20f, Offset(s * 0.34f, s * 0.55f))
                drawCircle(tint, s * 0.16f, Offset(s * 0.60f, s * 0.58f))
            }

            // 四角星闪光
            WIcon.Sparkle -> {
                val p = Path().apply {
                    moveTo(s * 0.50f, s * 0.04f)
                    lineTo(s * 0.62f, s * 0.38f)
                    lineTo(s * 0.96f, s * 0.50f)
                    lineTo(s * 0.62f, s * 0.62f)
                    lineTo(s * 0.50f, s * 0.96f)
                    lineTo(s * 0.38f, s * 0.62f)
                    lineTo(s * 0.04f, s * 0.50f)
                    lineTo(s * 0.38f, s * 0.38f)
                    close()
                }
                drawPath(p, tint)
            }
        }
    }
}

/** 页面顶部：左边返回、中间标题、右边可选操作。 */
@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    action: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                WIconView(WIcon.Back, WT.Text, size = 22.dp)
            }
        } else {
            Spacer(Modifier.width(8.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = WT.Text,
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = WT.Sub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (action != null) action()
    }
}

/** 小胶囊标签。 */
@Composable
fun Pill(
    text: String,
    background: Color,
    foreground: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(text, fontSize = 12.sp, color = foreground, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** 细进度条。 */
@Composable
fun Bar(progress: Float, color: Color, height: Dp = 6.dp, track: Color? = null) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(50))
            .background(track ?: color.copy(alpha = 0.15f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(progress.coerceIn(0.0f, 1f))
                .clip(RoundedCornerShape(50))
                .background(color),
        )
    }
}

/** 环形进度，首页总进度用。 */
@Composable
fun ProgressRing(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 10.dp,
    track: Color = WT.Hair.copy(alpha = 0.4f),
) {
    Canvas(modifier) {
        val sw = strokeWidth.toPx()
        val inset = sw / 2f
        val arcSize = Size(size.width - sw, size.height - sw)
        drawArc(
            color = track,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(sw, cap = StrokeCap.Round),
        )
        val sweep = 360f * progress.coerceIn(0f, 1f)
        if (sweep > 0f) {
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(sw, cap = StrokeCap.Round),
            )
        }
    }
}

/** 分组卡片，标题 + 内容。 */
@Composable
fun SectionCard(
    title: String? = null,
    trailing: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(WT.Card)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (title != null || trailing != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title.orEmpty(),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp,
                    color = WT.Sub,
                    modifier = Modifier.weight(1f),
                )
                trailing?.invoke()
            }
        }
        content()
    }
}

/** iOS 设置行：图标方块 + 标题 + 副标题 + 右侧箭头。 */
@Composable
fun SettingRow(
    icon: WIcon,
    iconTint: Color,
    title: String,
    subtitle: String? = null,
    trailingText: String? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(iconTint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            WIconView(icon, iconTint, size = 17.dp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = WT.Text)
            if (subtitle != null) {
                Text(subtitle, fontSize = 12.sp, color = WT.Sub)
            }
        }
        if (trailingText != null) {
            Text(trailingText, fontSize = 14.sp, color = WT.Sub)
            Spacer(Modifier.width(6.dp))
        }
        if (onClick != null) {
            WIconView(WIcon.Forward, WT.Sub.copy(alpha = 0.8f), size = 16.dp)
        }
    }
}

/** 一行小标签，自动换行（每行最多 2 个）。 */
@Composable
fun ChipRows(
    items: List<String>,
    background: Color,
    foreground: Color,
    onItem: ((String) -> Unit)? = null,
) {
    if (items.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { it2 ->
                    Pill(it2, background, foreground, onClick = onItem?.let { cb -> { cb(it2) } })
                }
            }
        }
    }
}

/** 0.5dp hairline，iOS 分组列表的分隔线。 */
@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(0.5.dp)
            .background(WT.Hair.copy(alpha = 0.55f)),
    )
}

/** 空态/加载态占位。 */
@Composable
fun Note(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = WT.Sub,
    )
}
