package com.wordtalk.app.ui.welcome

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wordtalk.app.ui.theme.WT

/**
 * 第一次启动时的单页说明。
 *
 * 不做多页轮播：这台掌机只有转盘和一个中心键，第一次进来先告诉用户
 * "转盘怎么用、点词是什么、数据在哪"，然后一键开始。
 */
@Composable
fun WelcomeOverlay(onStart: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WT.Bg.copy(alpha = 0.985f))
            .padding(horizontal = 22.dp, vertical = 26.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(WT.Card)
                .border(1.dp, WT.Hair, RoundedCornerShape(28.dp))
                .padding(horizontal = 22.dp, vertical = 22.dp),
        ) {
            Text(
                text = "WORDTALK · 第一次开机",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = WT.Accent,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "先别背词，先玩一局。",
                fontSize = 27.sp,
                lineHeight = 33.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.6).sp,
                color = WT.Text,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "这是一台离线的单词掌机：转盘选功能，中心键进去；文章里的每个词都能点。",
                fontSize = 12.5.sp,
                lineHeight = 19.sp,
                color = WT.Sub,
            )

            Spacer(Modifier.height(18.dp))

            Tip("01", "转盘选", "左右转盘换功能，中心键进入，MENU 返回")
            Tip("02", "点词", "点正文里的词，释义、音标、例句直接弹出来")
            Tip("03", "读三题", "读完答三题，点过的生词会进复习队列")

            Spacer(Modifier.height(18.dp))

            Text(
                text = "不登录 · 不上传 · 进度只存在这台设备",
                fontSize = 10.5.sp,
                color = WT.SubDim,
            )

            Spacer(Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(WT.Accent)
                    .clickable(onClick = onStart),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "开始使用",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    color = WT.Bg,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun Tip(number: String, title: String, body: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .width(28.dp)
                .height(28.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(WT.AccentSoft),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = WT.Accent,
            )
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = WT.Text,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = body,
                fontSize = 11.5.sp,
                lineHeight = 17.sp,
                color = WT.Sub,
            )
        }
    }
}
