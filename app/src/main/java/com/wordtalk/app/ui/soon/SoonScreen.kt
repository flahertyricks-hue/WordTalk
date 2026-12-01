package com.wordtalk.app.ui.soon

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wordtalk.app.ui.components.WtGlyph
import com.wordtalk.app.ui.components.WtGlyphKind
import com.wordtalk.app.ui.components.WtWheelHost
import com.wordtalk.app.ui.components.WtWheelKeyInk
import com.wordtalk.app.ui.components.WtWheelTop
import com.wordtalk.app.ui.theme.WT

/**
 * 还没做的档位（2026-11-30）。
 *
 * 以前点"默写 / 构词 / 台词"会弹一个系统 Toast —— 那是 Android 的皮，不是这台机器的皮，
 * 一眼就露馅。现在改成正经一页：图标 + 一句话说明 + 中心键/MENU 返回，
 * 屏幕上照样没有按钮，全部交给下面那颗盘。
 */
@Composable
fun SoonScreen(
    title: String,
    note: String,
    glyph: WtGlyphKind,
    host: WtWheelHost,
    onBack: () -> Unit,
) {
    SideEffect {
        host.count = 1
        host.index = 0
        host.onIndex = {}
        host.onCommit = { onBack() }
        host.onPrev = { onBack() }
        host.onMenu = { onBack() }
        host.center = {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                WtGlyph(
                    kind = WtGlyphKind.Cross,
                    tint = WtWheelKeyInk.copy(alpha = 0.92f),
                    size = 40.dp,
                    stroke = 2.4.dp,
                )
            }
        }
    }

    WtWheelTop(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(20.dp))

        Text(title, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = WT.Sub)

        Spacer(Modifier.weight(1f))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(WT.Card)
                .border(WT.Stroke * 0.7f, WT.Hair, RoundedCornerShape(22.dp))
                .padding(vertical = 26.dp, horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(66.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(WT.SubDim.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                WtGlyph(kind = glyph, tint = WT.Sub, size = 34.dp, stroke = 2.2.dp)
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = "还在做",
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.4).sp,
                color = WT.Text,
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = note,
                fontSize = 12.5.sp,
                color = WT.Sub,
                textAlign = TextAlign.Center,
                lineHeight = 19.sp,
            )

            Spacer(Modifier.height(18.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("中心键", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = WT.Text)
                Text(" 返回", fontSize = 10.5.sp, color = WT.Sub)
            }
        }

        Spacer(Modifier.weight(1f))

        Text(
            text = "这一档先留个位置，不做假按钮",
            fontSize = 10.sp,
            color = WT.SubDim,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(12.dp))
    }
}
