package com.wordtalk.app.ui.phonetic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.wordtalk.app.AppContainer
import com.wordtalk.app.ui.components.WIcon
import com.wordtalk.app.ui.components.WIconView
import com.wordtalk.app.ui.theme.WT
import com.wordtalk.app.ui.components.AnimeBackdrop
import kotlinx.coroutines.launch
import com.wordtalk.app.ui.components.rememberSay

data class Phone(val symbol: String, val word: String, val tip: String)

private val VOWELS_SHORT = listOf(
    Phone("iː", "see", "嘴角向两边拉开，舌位最高最前，声音长而紧，像说“衣”但更绷。"),
    Phone("ɪ", "sit", "比 iː 松、短、靠中间一点，喉咙别使劲，像“衣”说到一半就停。"),
    Phone("e", "bed", "嘴张开到能塞进一根手指，舌尖抵下齿，声音短促，接近“诶”。"),
    Phone("æ", "cat", "嘴张到两指宽，下巴放下，舌面压平，介于“诶”和“啊”之间。"),
    Phone("ɑː", "car", "嘴张大、舌头后缩放平，声音低沉拉长，像医生看喉咙的“啊”。"),
    Phone("ɒ", "hot", "嘴张大但唇略圆，舌后部略抬，短促的“奥”。"),
    Phone("ɔː", "door", "嘴唇收圆前突，舌后部抬起，声音长，像“奥”拖长。"),
    Phone("ʊ", "book", "嘴唇微微收圆但不突出，短促松弛的“乌”。"),
    Phone("uː", "food", "嘴唇用力收圆前突成小孔，舌头后缩抬高，长“乌”。"),
    Phone("ʌ", "cup", "嘴半张、舌中部抬起，短而干脆，像被轻推一下的“啊”。"),
    Phone("ɜː", "bird", "嘴半张、舌中部抬起、唇自然，长音，像犹豫时的“呃——”拖长。"),
    Phone("ə", "about", "最放松的一个音，嘴微张舌放平，几乎不出力，轻轻“呃”。"),
)

private val VOWELS_LONG = listOf(
    Phone("eɪ", "day", "从“诶”滑向“衣”，前半段重、后半段轻。"),
    Phone("aɪ", "my", "从“啊”滑向“衣”，口型从大到小。"),
    Phone("ɔɪ", "boy", "从“奥”滑向“衣”，唇由圆变扁。"),
    Phone("əʊ", "go", "从“呃”滑向“乌”，唇逐渐收圆，英式典型双元音。"),
    Phone("aʊ", "now", "从“啊”滑向“乌”，嘴由大张到收圆。"),
    Phone("ɪə", "here", "从“衣”滑向“呃”，轻声收尾。"),
    Phone("eə", "hair", "从“诶”滑向“呃”，下巴略放。"),
    Phone("ʊə", "tour", "从“乌”滑向“呃”，中间别断成两个音。"),
)

private val CONSONANTS = listOf(
    Phone("p", "pen", "双唇闭合再爆破，声带不振动，手掌放嘴前应感到一口气。"),
    Phone("b", "bag", "同 p 但声带振动，爆破要轻，别带出“波”。"),
    Phone("t", "top", "舌尖抵上齿龈再爆破，清音，别卷舌。"),
    Phone("d", "dog", "同 t 但声带振动，舌尖快速弹开。"),
    Phone("k", "key", "舌根抵软腭爆破，清音，别带“科”。"),
    Phone("g", "go", "同 k 但声带振动。"),
    Phone("tʃ", "chair", "t 和 ʃ 快速连读，像“吃”但更短更轻。"),
    Phone("dʒ", "job", "d 和 ʒ 连读，声带振动，像“知”去掉元音。"),
    Phone("f", "five", "上齿轻咬下唇送气，清音，只有气流没有声音。"),
    Phone("v", "very", "同 f 但声带振动，能感到嘴唇发麻。"),
    Phone("θ", "think", "舌尖轻放上下齿之间送气，清音，别读成 s。"),
    Phone("ð", "this", "同 θ 但声带振动，别读成 z 或 d。"),
    Phone("s", "sun", "舌尖靠近齿龈留细缝送气，清音，像蛇的“嘶”。"),
    Phone("z", "zoo", "同 s 但声带振动，像蜜蜂的“嗡”。"),
    Phone("ʃ", "she", "舌面抬起靠近硬腭、唇略圆，清音“嘘”。"),
    Phone("ʒ", "measure", "同 ʃ 但声带振动，出现在词中居多。"),
    Phone("h", "hat", "纯气流从喉咙呼出，别摩擦太重。"),
    Phone("m", "man", "双唇闭合、气流从鼻腔出，声带振动。"),
    Phone("n", "no", "舌尖抵齿龈、气流走鼻子。"),
    Phone("ŋ", "sing", "舌根抵软腭、气流走鼻子，词尾常见，别加 g。"),
    Phone("l", "love", "舌尖抵齿龈、舌侧留空，词尾的 l 要“含住”。"),
    Phone("r", "red", "舌尖卷向硬腭但不碰，唇略圆，别读成汉语“日”。"),
    Phone("w", "we", "双唇收圆快速滑开，像“乌”起头的过渡。"),
    Phone("j", "yes", "舌面抬向硬腭快速滑开，像“衣”起头的过渡。"),
)

@Composable
fun PhoneticScreen(container: AppContainer, onBack: () -> Unit) {
    var tab by remember { mutableStateOf(0) }
    var selected by remember { mutableStateOf<Phone?>(null) }
    val vowels = remember { VOWELS_SHORT + VOWELS_LONG }
    val scope = rememberCoroutineScope()
    val say = rememberSay(container)

    Box(Modifier.fillMaxSize()) {
        AnimeBackdrop(strong = WT.isDark)

        Column(Modifier.fillMaxSize().padding(top = 10.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(34.dp).clip(RoundedCornerShape(12.dp)).background(WT.Fill).clickable { onBack() },
                    contentAlignment = Alignment.Center,
                ) { WIconView(WIcon.Back, WT.Text, size = 18.dp) }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("音标馆", fontSize = 28.sp, fontWeight = FontWeight.Black, color = WT.Text)
                    Text("44 个音 · 点一个听它怎么读", fontSize = 11.sp, color = WT.Sub)
                }
                WIconView(WIcon.Speaker, WT.AnimeViolet, size = 22.dp)
            }

            Spacer(Modifier.height(12.dp))

            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SegTab("元音 20", tab == 0) { tab = 0 }
                SegTab("辅音 24", tab == 1) { tab = 1 }
            }

            Spacer(Modifier.height(12.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 26.dp, top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                if (tab == 0) {
                    items(vowels, key = { "v" + it.symbol }) { p ->
                        PhoneCell(p, WT.AnimeViolet) { selected = p }
                    }
                } else {
                    items(CONSONANTS, key = { "c" + it.symbol }) { p ->
                        PhoneCell(p, WT.AnimeCyan) { selected = p }
                    }
                }
            }
        }
    }

    selected?.let { p ->
        PhoneDialog(
            p = p,
            onDismiss = { selected = null },
            onSpeak = { w -> say(w, 1f) },
        )
    }
}

@Composable
private fun SegTab(text: String, active: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(11.dp))
            .background(if (active) WT.AnimeViolet else WT.Fill)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text,
            fontSize = 12.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = if (active) Color.White else WT.Sub,
        )
    }
}

@Composable
private fun PhoneCell(p: Phone, tint: Color, onClick: () -> Unit) {
    Column(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(WT.Card.copy(alpha = if (WT.isDark) 0.72f else 0.94f))
            .clickable { onClick() }
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "/" + p.symbol + "/",
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
            color = tint,
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(p.word, fontSize = 11.sp, color = WT.Sub, maxLines = 1)
    }
}

@Composable
private fun PhoneDialog(p: Phone, onDismiss: () -> Unit, onSpeak: (String) -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(if (WT.isDark) Color(0xFF161020) else Color.White)
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "/" + p.symbol + "/",
                fontSize = 40.sp,
                fontWeight = FontWeight.Black,
                color = WT.AnimeViolet,
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(p.word, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = WT.Text)
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier.size(32.dp).clip(CircleShape)
                        .background(WT.AnimeViolet.copy(alpha = 0.16f))
                        .clickable { onSpeak(p.word) },
                    contentAlignment = Alignment.Center,
                ) { WIconView(WIcon.Speaker, WT.AnimeViolet, size = 16.dp) }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(WT.Fill)
                    .padding(12.dp),
            ) {
                Column {
                    Text("怎么发", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = WT.Sub)
                    Spacer(Modifier.height(4.dp))
                    Text(p.tip, fontSize = 12.sp, lineHeight = 18.sp, color = WT.Text)
                }
            }
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(WT.AnimeViolet)
                    .clickable { onDismiss() }
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("知道了", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}
