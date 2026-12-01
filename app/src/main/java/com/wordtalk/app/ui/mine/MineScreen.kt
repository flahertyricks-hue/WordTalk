package com.wordtalk.app.ui.mine

import android.content.Intent
import android.speech.tts.TextToSpeech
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wordtalk.app.AppContainer
import com.wordtalk.app.BuildConfig
import com.wordtalk.app.ui.components.WIcon
import com.wordtalk.app.ui.components.WIconView
import com.wordtalk.app.ui.components.WtWheelHost
import com.wordtalk.app.ui.components.WtWheelKeyInk
import com.wordtalk.app.ui.components.WtWheelTop
import com.wordtalk.app.ui.components.rememberSay
import com.wordtalk.app.speech.AsrEngines
import com.wordtalk.app.ui.theme.WT
import java.util.Locale

private data class MineSnap(
    val mastered: Int = 0,
    val total: Int = 0,
    val due: Int = 0,
)

/** 我的页的四个步骤。全部靠转盘走，屏幕只负责显示"现在指到哪"。 */
private enum class MinePhase { LIST, VOICE, ABOUT, THANKS }

private data class MineRow(
    val icon: WIcon,
    val tint: Color,
    val title: String,
    val subtitle: String,
    val trailing: String,
)

private val VOICE_ACTIONS = listOf("试听 year", "换识别引擎", "装语音包", "返回")

/**
 * 我的（2026-11-30 改成转盘操作）。
 *
 * 用户的原话："这个软件里所有东西的选择啥都是用转盘来弄的"。
 * 所以这一页没有任何"点一下"的入口：转盘转一行、中心键进一层、MENU 退一层，
 * 外观只保留一套“夜航”配色，不再提供切换入口。
 *
 * 四个步骤：
 *   LIST   六行设置，转盘选行
 *   VOICE  发音自检 + 三个动作
 *   ABOUT  内容来源 / 版本
 *   THANKS 用到的工具与内容来源
 */
@Composable
fun MineScreen(
    container: AppContainer,
    host: WtWheelHost,
    onBack: () -> Unit,
    onStartLearning: () -> Unit,
    onReview: () -> Unit,
) {
    var phase by remember { mutableStateOf(MinePhase.LIST) }
    var sel by remember { mutableIntStateOf(0) }
    var voiceAct by remember { mutableIntStateOf(0) }
    var hapticsOn by remember { mutableStateOf(container.prefs.haptics()) }
    var probeKey by remember { mutableIntStateOf(0) }
    var probed by remember { mutableStateOf(false) }
    val say = rememberSay(container)
    val ctx = LocalContext.current

    // 识别引擎：默认国内优先，自检页可以轮换（存 prefs，下次直接用）
    var asrName by remember { mutableStateOf(AsrEngines.describe(ctx)) }

    val online by produceState<Boolean?>(null, probeKey) {
        value = runCatching { container.net.reachable() }.getOrDefault(false)
    }

    val snap by produceState(initialValue = MineSnap()) {
        val mastered = runCatching { container.db.countMastered("write") }.getOrDefault(0)
        val total = runCatching { container.db.countWords() }.getOrDefault(0)
        // 跨维度：认词/跟读/默写任一到期都算（和首页那个数一致）
        val due = runCatching {
            container.db.dueWordIds(System.currentTimeMillis(), 5000).size
        }.getOrDefault(0)
        value = MineSnap(mastered = mastered, total = total, due = due)
    }

    val rows = listOf(
        MineRow(
            icon = WIcon.Speaker,
            tint = WT.Blue,
            title = "发音",
            subtitle = "朗读 TTS · 跟读走本机识别引擎",
            trailing = "自检",
        ),
        MineRow(
            icon = WIcon.Cloud,
            tint = if (online == true) WT.Green else WT.SubDim,
            title = "联网",
            subtitle = "只给跟读识别用 · 不上传词表与进度",
            trailing = when (online) {
                true -> "在线"
                false -> "离线可用"
                null -> "检测中"
            },
        ),
        MineRow(
            icon = WIcon.Sparkle,
            tint = WT.AnimeViolet,
            title = "震动反馈",
            subtitle = "点发音轻一下 · 写对一记 · 写错两记",
            trailing = if (hapticsOn) "开" else "关",
        ),
        MineRow(
            icon = WIcon.Clock,
            tint = WT.Green,
            title = "待复习",
            subtitle = "按 FSRS 记忆曲线排到今天",
            trailing = "${snap.due} 个",
        ),
        MineRow(
            icon = WIcon.Info,
            tint = WT.Sub,
            title = "关于",
            subtitle = "内容来源 · 存储与版本",
            trailing = BuildConfig.VERSION_NAME,
        ),
        MineRow(
            icon = WIcon.Sparkle,
            tint = WT.AnimeViolet,
            title = "致谢",
            subtitle = "豆包 · 开源工具 · 内容来源",
            trailing = "查看",
        ),
    )

    fun enter(newPhase: MinePhase) {
        // 切层保持转盘位置不跳：发音页从头开始
        when (newPhase) {
            MinePhase.VOICE -> voiceAct = 0
            else -> Unit
        }
        phase = newPhase
    }

    /** 中心键：在当前步骤里执行"确定"。 */
    fun commit() {
        when (phase) {
            MinePhase.LIST -> when (sel) {
                0 -> enter(MinePhase.VOICE)
                1 -> {
                    probeKey++
                    container.haptics.ok()
                }
                2 -> {
                    hapticsOn = !hapticsOn
                    container.prefs.setHaptics(hapticsOn)
                    if (hapticsOn) container.haptics.ok()
                }
                // 有待复习的词就进复习页，别把"待复习"点成"学新词"
                3 -> if (snap.due > 0) onReview() else onStartLearning()
                4 -> enter(MinePhase.ABOUT)
                else -> enter(MinePhase.THANKS)
            }
            MinePhase.VOICE -> when (voiceAct) {
                0 -> {
                    say("year", 1f)
                    container.haptics.soft()
                }
                1 -> {
                    // 国内引擎优先：这里轮换到列表里的下一个，选中结果会写进 prefs
                    AsrEngines.cycle(ctx)
                    asrName = AsrEngines.describe(ctx)
                    container.haptics.ok()
                }
                2 -> runCatching {
                    ctx.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
                }
                else -> phase = MinePhase.LIST
            }
            MinePhase.ABOUT -> phase = MinePhase.LIST
            MinePhase.THANKS -> phase = MinePhase.LIST
        }
    }

    fun goBack() {
        if (phase == MinePhase.LIST) onBack() else phase = MinePhase.LIST
    }

    // 把当前步骤交给常驻转盘。档位一律"写穿"到 host，否则页面不会重组、盘会卡住。
    SideEffect {
        host.count = when (phase) {
            MinePhase.LIST -> rows.size
            MinePhase.VOICE -> VOICE_ACTIONS.size
            MinePhase.ABOUT -> 1
            MinePhase.THANKS -> 1
        }
        host.index = when (phase) {
            MinePhase.LIST -> sel
            MinePhase.VOICE -> voiceAct
            MinePhase.ABOUT -> 0
            MinePhase.THANKS -> 0
        }
        host.onIndex = { v ->
            when (phase) {
                MinePhase.LIST -> sel = v
                MinePhase.VOICE -> voiceAct = v
                MinePhase.ABOUT -> Unit
                MinePhase.THANKS -> Unit
            }
            host.index = v
            container.haptics.soft()
        }
        host.onCommit = { commit() }
        host.onMenu = { goBack() }
        host.onPrev = {
            // ▼ 在设置里是"回到刚才的选择"：列表回顶
            when (phase) {
                MinePhase.LIST -> {
                    sel = 0
                    host.index = 0
                }
                else -> Unit
            }
        }
        host.center = {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                when (phase) {
                    MinePhase.VOICE -> WIconView(WIcon.Speaker, WtWheelKeyInk.copy(0.92f), size = 44.dp)
                    MinePhase.ABOUT -> WIconView(WIcon.Info, WtWheelKeyInk.copy(0.92f), size = 44.dp)
                    MinePhase.THANKS -> WIconView(WIcon.Sparkle, WtWheelKeyInk.copy(0.92f), size = 44.dp)
                    MinePhase.LIST -> WIconView(
                        rows[sel.coerceIn(0, rows.lastIndex)].icon,
                        WtWheelKeyInk.copy(0.92f),
                        size = 46.dp,
                    )
                }
            }
        }
    }

    LaunchedEffect(phase) {
        if (phase == MinePhase.VOICE && !probed) {
            runCatching { container.tts.hasUsVoice() }
            probed = true
        }
    }

    WtWheelTop(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(10.dp))

        when (phase) {
            MinePhase.LIST -> ListPhase(
                rows = rows,
                sel = sel,
                snap = snap,
                onPick = { i ->
                    sel = i
                    host.index = i
                    commit()
                },
            )

            MinePhase.VOICE -> VoicePhase(
                container = container,
                online = online,
                probed = probed,
                act = voiceAct,
                asrName = asrName,
                onPick = { i ->
                    voiceAct = i
                    host.index = i
                    commit()
                },
            )

            MinePhase.ABOUT -> AboutPhase()
            MinePhase.THANKS -> ThanksPhase()
        }

        Spacer(Modifier.weight(1f))

        Text(
            text = when (phase) {
                MinePhase.LIST -> "转盘选行 · 中心键进入 · ▼ 回顶部 · MENU 返回"
                MinePhase.VOICE -> "转盘选动作 · 中心键执行 · MENU 返回"
                MinePhase.ABOUT -> "中心键或 MENU 返回"
                MinePhase.THANKS -> "中心键或 MENU 返回"
            },
            fontSize = 10.sp,
            color = WT.SubDim,
        )
        Spacer(Modifier.height(10.dp))
    }
}

/* ── 第一层：设置列表 ─────────────────────────────────────────── */

@Composable
private fun ListPhase(
    rows: List<MineRow>,
    sel: Int,
    snap: MineSnap,
    onPick: (Int) -> Unit,
) {
    Text(
        "我的",
        fontSize = 28.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = (-0.6).sp,
        color = WT.Text,
    )
    Spacer(Modifier.height(3.dp))
    Text("不登录 · 学习进度只在这台手机上", fontSize = 12.sp, color = WT.Sub)

    Spacer(Modifier.height(8.dp))

    // 统计压成一行，给下面的设置行让位——盘占了屏幕下半身，上半区就这么点地方
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(WT.Card)
            .padding(vertical = 9.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Inline("已掌握", fmt(snap.mastered), WT.Blue, Modifier.weight(1f))
        Splitter()
        Inline("词库", fmt(snap.total), WT.Text, Modifier.weight(1f))
        Splitter()
        Inline("待复习", fmt(snap.due), if (snap.due > 0) WT.Orange else WT.Text, Modifier.weight(1f))
    }

    Spacer(Modifier.height(8.dp))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(WT.Card)
            .padding(5.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        rows.forEachIndexed { i, row ->
            WheelRow(row = row, selected = i == sel, onClick = { onPick(i) })
        }
    }
}

/** 一行设置。[selected] 是转盘当前指到的那行：底色一层主色 + 描边 + 右侧箭头。 */
@Composable
private fun WheelRow(row: MineRow, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(
                if (selected) WT.Accent.copy(alpha = if (WT.isDark) 0.20f else 0.13f)
                else Color.Transparent,
            )
            .then(
                if (selected) Modifier.border(1.dp, WT.Accent.copy(0.55f), RoundedCornerShape(13.dp))
                else Modifier,
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(if (selected) WT.Accent.copy(0.18f) else WT.Card2),
            contentAlignment = Alignment.Center,
        ) {
            WIconView(row.icon, row.tint, size = 17.dp)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                row.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = WT.Text,
            )
            Text(
                row.subtitle,
                fontSize = 10.5.sp,
                color = WT.Sub,
                maxLines = 1,
            )
        }
        Text(row.trailing, fontSize = 11.5.sp, color = if (selected) WT.Text else WT.Sub)
        if (selected) {
            Spacer(Modifier.width(2.dp))
            WIconView(WIcon.Forward, WT.Accent, size = 13.dp)
        }
    }
}

/* ── 第三层：发音自检 ─────────────────────────────────────────── */

@Composable
private fun VoicePhase(
    container: AppContainer,
    online: Boolean?,
    probed: Boolean,
    act: Int,
    asrName: String,
    onPick: (Int) -> Unit,
) {
    Text("发音自检", fontSize = 26.sp, fontWeight = FontWeight.Black, color = WT.Text)
    Spacer(Modifier.height(3.dp))
    Text("朗读走 TTS · 跟读走本机识别引擎", fontSize = 12.sp, color = WT.Sub)
    Spacer(Modifier.height(12.dp))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(WT.Card)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        VoiceLine("朗读", container.tts.engineName)
        VoiceLine("识别", asrName)
        VoiceLine(
            "本地美音",
            if (!probed) "检查中…"
            else if (container.tts.localUsVoice) "有 · 离线能读" else "没有 · 只有网络音色",
        )
        VoiceLine(
            "可用状态",
            if (!probed) "检查中…"
            else if (container.tts.usVoiceAvailable) "正常" else "不可用",
        )
        VoiceLine(
            "联网",
            when (online) {
                true -> "在线"
                false -> "离线"
                null -> "检测中…"
            },
        )
        Text(
            "模拟器通常既没有本地音色、也没有声音输出；要判断到底有没有声，装到手机上点下面的试听。",
            fontSize = 10.5.sp,
            lineHeight = 15.sp,
            color = WT.SubDim,
        )
    }

    Spacer(Modifier.height(10.dp))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(WT.Card)
            .padding(5.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        VOICE_ACTIONS.forEachIndexed { i, label ->
            ActRow(label = label, selected = i == act, onClick = { onPick(i) })
        }
    }
}

@Composable
private fun ActRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(
                if (selected) WT.Accent.copy(alpha = if (WT.isDark) 0.20f else 0.13f)
                else Color.Transparent,
            )
            .then(
                if (selected) Modifier.border(1.dp, WT.Accent.copy(0.55f), RoundedCornerShape(13.dp))
                else Modifier,
            )
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) WT.Text else WT.Sub,
        )
    }
}

/* ── 第四层：关于 ─────────────────────────────────────────────── */

@Composable
private fun AboutPhase() {
    Text("关于", fontSize = 26.sp, fontWeight = FontWeight.Black, color = WT.Text)
    Spacer(Modifier.height(3.dp))
    Text("内容来源 · 存储 · 版本", fontSize = 12.sp, color = WT.Sub)
    Spacer(Modifier.height(12.dp))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(WT.Card)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("内容来源", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = WT.Text)
        Text(
            "单词释义与音标来自 ECDICT（MIT 许可），虚词条目做了人工整理；" +
                "例句来自 Tatoeba（CC-BY 2.0 FR）。",
            fontSize = 11.5.sp,
            lineHeight = 17.sp,
            color = WT.Sub,
        )
        Text(
            "复习节奏按 FSRS 记忆曲线排；所有数据只存本地 SQLite，不上传。",
            fontSize = 11.5.sp,
            lineHeight = 17.sp,
            color = WT.Sub,
        )
        Text(
            "WordTalk ${BuildConfig.VERSION_NAME} · 离线版",
            fontSize = 11.sp,
            color = WT.SubDim,
        )
    }
}

/* ── 第五层：致谢 ─────────────────────────────────────────────── */

@Composable
private fun ThanksPhase() {
    Text("致谢", fontSize = 26.sp, fontWeight = FontWeight.Black, color = WT.Text)
    Spacer(Modifier.height(3.dp))
    Text("这台掌机不是一个人做出来的", fontSize = 12.sp, color = WT.Sub)
    Spacer(Modifier.height(12.dp))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(WT.Card)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ThanksBlock(
            label = "对话与代码",
            title = "豆包 / Doubao",
            body = "从界面结构、代码实现到内容整理，持续参与这个项目。",
        )
        ThanksBlock(
            label = "开源工具",
            title = "Kotlin · Jetpack Compose · AndroidX",
            body = "界面、构建与运行时的基础。",
        )
        ThanksBlock(
            label = "内容来源",
            title = "ECDICT · Tatoeba",
            body = "单词释义与音标（MIT）；例句（CC-BY 2.0 FR）。",
        )
        ThanksBlock(
            label = "灵感与参考",
            title = "GitHub 开源社区",
            body = "以及所有给这个项目提过意见、试过这盘掌机的人。",
        )
    }

    Spacer(Modifier.height(10.dp))
    Text(
        "WordTalk ${BuildConfig.VERSION_NAME} · 离线版",
        fontSize = 10.sp,
        color = WT.SubDim,
    )
}

@Composable
private fun ThanksBlock(label: String, title: String, body: String) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = label,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = WT.Accent,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = title,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = WT.Text,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = body,
            fontSize = 10.5.sp,
            lineHeight = 15.sp,
            color = WT.Sub,
        )
    }
}

/* ── 小零件 ───────────────────────────────────────────────────── */

@Composable
private fun Inline(label: String, value: String, tint: Color, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(value, fontSize = 17.sp, fontWeight = FontWeight.Black, color = tint)
        Spacer(Modifier.width(5.dp))
        Text(label, fontSize = 10.5.sp, color = WT.Sub)
    }
}

@Composable
private fun Splitter() {
    Box(
        Modifier
            .width(0.5.dp)
            .height(18.dp)
            .background(WT.Hair.copy(alpha = 0.6f)),
    )
}

private fun fmt(n: Int): String = String.format(Locale.US, "%,d", n)

@Composable
private fun VoiceLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 11.5.sp, color = WT.Sub, modifier = Modifier.width(66.dp))
        Text(
            value,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = WT.Text,
            textAlign = TextAlign.Start,
        )
    }
}


