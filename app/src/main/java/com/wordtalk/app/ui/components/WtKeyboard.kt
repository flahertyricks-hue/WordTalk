package com.wordtalk.app.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 应用内圆形键盘（2026-11-29），参考 UltraPod 笔记页那张红底圆键。
 *
 * 是普通 Compose 视图，不是 InputMethodService：只在笔记编辑框里出现，
 * 点键往 [value] 追加/删除字符，不弹系统键盘。
 *
 * 布局照参考图的错排：
 *   q w e r      t y u i o
 *   p a s d f g
 *   h j k l z x c
 *   ⇧  v b n m  ⌫
 * 最上面一排是标点和保存/取消。
 */
@Composable
fun WtKeyboard(
    value: String,
    onChange: (String) -> Unit,
    onDone: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var upper by remember { mutableStateOf(false) }

    fun tap(s: String) {
        onChange(if (upper) s.uppercase() else s)
        if (upper) upper = false
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        // 键帽尺寸按屏宽算：最宽一行 9 颗（q w e r + 间隔 + t y u i o）必须放得下。
        val keyDp = ((maxWidth - 20.dp - 8.dp * 9) / 10).coerceIn(30.dp, 44.dp)
        val gap = 5.dp

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF1E1A1B), Color(0xFF120F10))))
                .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(18.dp))
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 顶栏：标点 + 保存/取消
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KeyRound("<", keyDp * 0.78f) { onChange(value.dropLast(1)) }
                Spacer(Modifier.width(gap))
                KeyRound(">", keyDp * 0.78f) { tap("'") }
                KeyRound("_", keyDp * 0.78f) { tap(" ") }
                Spacer(Modifier.weight(1f))
                KeyRound("保存", keyDp * 1.25f, accent = true) { onDone() }
                Spacer(Modifier.width(gap))
                KeyRound("取消", keyDp * 1.25f) { onCancel() }
            }

            Spacer(Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                listOf("q", "w", "e", "r").forEach { KeyRound(it, keyDp) { tap(it) } }
                Spacer(Modifier.width(keyDp * 0.5f))
                listOf("t", "y", "u", "i", "o").forEach { KeyRound(it, keyDp) { tap(it) } }
            }
            Spacer(Modifier.height(gap))
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                listOf("p", "a", "s", "d", "f", "g").forEach { KeyRound(it, keyDp) { tap(it) } }
            }
            Spacer(Modifier.height(gap))
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                listOf("h", "j", "k", "l", "z", "x", "c").forEach { KeyRound(it, keyDp) { tap(it) } }
            }
            Spacer(Modifier.height(gap))
            Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
                KeyRound("⇧", keyDp * 1.2f) { upper = !upper }
                listOf("v", "b", "n", "m").forEach { KeyRound(it, keyDp) { tap(it) } }
                KeyRound("⌫", keyDp * 1.2f) { onChange(value.dropLast(1)) }
            }
        }
    }
}

@Composable
private fun KeyRound(
    label: String,
    diameter: Dp,
    accent: Boolean = false,
    onClick: () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    Box(
        modifier = Modifier
            .scale(if (pressed) 0.9f else 1f)
            .size(diameter)
            .clip(CircleShape)
            .background(
                if (accent) Brush.verticalGradient(listOf(Color(0xFFE8A24A), Color(0xFFC9732A)))
                else Brush.verticalGradient(listOf(Color(0xFF9E3A3D), Color(0xFF6E2226)))
            )
            .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = (diameter.value * 0.36f).sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
        )
    }
}
