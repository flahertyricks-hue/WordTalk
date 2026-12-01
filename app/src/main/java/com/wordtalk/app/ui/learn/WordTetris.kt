package com.wordtalk.app.ui.learn

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 例句里的一个词，连同它在词库里查到的音标 / 词性 / 释义。
 * 只做数据携带，不负责排版。
 */
data class SentenceToken(
    /** 句子里原来的写法（保留大小写）。 */
    val display: String,
    /** 音标，不带斜杠。 */
    val ipa: String,
    /** 词性，例如 vt/vi/n。 */
    val pos: String,
    /** 释义（短的）。 */
    val zh: String,
)

private val TokenRegex = Regex("[A-Za-z][A-Za-z'’\\-]*")

fun tokenizeSentence(sentence: String): List<String> =
    TokenRegex.findAll(sentence).map { it.value }.toList()

/**
 * 黑白"俄罗斯方块"单词墙（2026-11-30 第二版）。
 *
 * 用户不要彩色激光线、不要小圆点，只要黑板白块/白板黑块：
 *   — 每个词一块厚方块，块里写 单词 / 音标 / 词性 / 释义；
 *   — 黑块白字、白块黑字交替，边缘做出老式塑料方块的立体倒角；
 *   — 整墙钉在小屏最下面，像俄罗斯方块的堆叠。
 */
@Composable
fun WordTetris(
    tokens: List<SentenceToken>,
    modifier: Modifier = Modifier,
) {
    if (tokens.isEmpty()) return

    val cols = if (tokens.size <= 6) 3 else 4
    val rows = tokens.chunked(cols)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        rows.forEachIndexed { r, rowTokens ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = if (r % 2 == 1) 18.dp else 0.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                rowTokens.forEachIndexed { c, token ->
                    TetrisBlock(
                        token = token,
                        index = r * cols + c,
                        modifier = Modifier
                            .weight(1f)
                            .height(76.dp),
                    )
                }
                // 最后一行不满时留空位，保持和上面同宽的砖墙
                repeat(cols - rowTokens.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun TetrisBlock(
    token: SentenceToken,
    index: Int,
    modifier: Modifier = Modifier,
) {
    val dark = index % 2 == 0
    val bg = if (dark) Color(0xFF171717) else Color(0xFFF2EDDE)
    val fg = if (dark) Color(0xFFF5F2E6) else Color(0xFF121212)
    val sub = if (dark) Color(0xFFB8B4A6) else Color(0xFF5C584E)
    val shape = RoundedCornerShape(3.dp)

    Box(
        modifier = modifier
            .shadow(4.dp, shape)
            .clip(shape)
            .background(bg)
            .drawBehind {
                val t = 4.dp.toPx()
                val hi = if (dark) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.9f)
                val lo = if (dark) Color.Black.copy(alpha = 0.55f) else Color(0xFF9B9381).copy(alpha = 0.65f)
                // 上、左亮边
                drawRect(hi, topLeft = Offset(0f, 0f), size = Size(size.width, t))
                drawRect(hi, topLeft = Offset(0f, 0f), size = Size(t, size.height))
                // 下、右暗边
                drawRect(lo, topLeft = Offset(0f, size.height - t), size = Size(size.width, t))
                drawRect(lo, topLeft = Offset(size.width - t, 0f), size = Size(t, size.height))
            }
            .border(if (dark) 1.dp else 2.dp, Color(0xFF0B0B0B), shape)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = token.display,
                fontSize = 14.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (token.ipa.isNotBlank()) {
                Text(
                    text = "/${token.ipa}/",
                    fontSize = 9.sp,
                    lineHeight = 10.sp,
                    color = sub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (token.pos.isNotBlank()) {
                Text(
                    text = token.pos,
                    fontSize = 8.sp,
                    lineHeight = 9.sp,
                    color = sub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (token.zh.isNotBlank()) {
                Text(
                    text = token.zh,
                    fontSize = 10.sp,
                    lineHeight = 11.sp,
                    color = fg,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
