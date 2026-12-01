package com.wordtalk.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.wordtalk.app.ui.theme.WT

/** 二次元底：暗色用紫黑渐变 + 星点，亮色用粉白渐变 + 光斑。 */
@Composable
fun AnimeBackdrop(strong: Boolean = false) {
    val colors = if (WT.isDark) {
        listOf(Color(0xFF120A1C), Color(0xFF0B0710), Color(0xFF1A0E24))
    } else {
        listOf(Color(0xFFFFF4F9), Color(0xFFFFFBFE), Color(0xFFF3F0FF))
    }
    val transition = rememberInfiniteTransition(label = "bg")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(colors))
        val glow = if (WT.isDark) Color(0xFF7C5CFF) else Color(0xFFFF8AD4)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(glow.copy(alpha = if (strong) 0.30f else 0.20f), Color.Transparent),
                center = Offset(size.width * 0.5f, size.height * 0.06f + size.height * 0.05f * phase),
                radius = size.width * 0.95f,
            ),
            radius = size.width * 0.95f,
            center = Offset(size.width * 0.5f, size.height * 0.06f + size.height * 0.05f * phase),
        )
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFF4FD1FF).copy(alpha = if (WT.isDark) 0.16f else 0.10f), Color.Transparent),
                center = Offset(size.width * 0.92f, size.height * 0.68f),
                radius = size.width * 0.6f,
            ),
            radius = size.width * 0.6f,
            center = Offset(size.width * 0.92f, size.height * 0.68f),
        )
        repeat(28) { i ->
            val fx = ((i * 211) % 997) / 997f
            val fy = ((i * 367) % 991) / 991f
            val tw = 0.35f + 0.65f * kotlin.math.abs(kotlin.math.sin((phase + i / 28f) * 6.28f))
            drawCircle(
                color = Color.White.copy(alpha = if (WT.isDark) 0.22f * tw else 0.0f),
                radius = (0.8f + (i % 3)) * density,
                center = Offset(size.width * fx, size.height * fy),
            )
        }
    }
}
