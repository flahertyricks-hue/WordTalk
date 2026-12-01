package com.wordtalk.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 九套外观（2026-11-30 第四版）。
 *
 * 不是九套美术，是九组 token。页面代码一行不动，只读 WT.Bg / WT.Text 这类语义名。
 * 灵感来自 UltraPod 的整机换色：底色、盘色、中心键三件套一起换，
 * 盘不是固定深红，而是这套配色的主色块。
 *
 * 亮底（纸 / 薄荷 / 湖 / 桃 / 青 / 钢）走深字；暗底（夜航 / 赤 / 墨）走浅字。
 * 盘上的刻印（WheelInk）必须和盘面拉开明度：白盘配深墨，深盘配浅粉。
 */
enum class WTTheme(val id: String, val label: String) {
    NIGHT("night", "夜航"),
    PAPER("paper", "纸"),
    MINT("mint", "薄荷"),
    SKY("sky", "湖"),
    ROSE("rose", "桃"),
    TEAL("teal", "青"),
    STEEL("steel", "钢"),
    VERMILION("vermilion", "赤"),
    INDIGO("indigo", "墨");

    companion object {
        fun of(id: String?): WTTheme = values().firstOrNull { it.id == id } ?: NIGHT
    }
}

/** 一套外观的全部 token。 */
class WTPalette(
    val bg: Color,
    val card: Color,
    val card2: Color,
    val hair: Color,
    val text: Color,
    val sub: Color,
    val subDim: Color,
    val accent: Color,
    val onAccent: Color,
    val wheel: Color,
    val wheelKey: Color,
    val wheelInk: Color,
    // 操控区（下半身那块"机身"）独立配色：和显示区不是一个色调，一眼分得开
    val deck: Color,
    val deckInk: Color,
    val deckSub: Color,
    val radiusLg: Dp,
    val radiusMd: Dp,
    val radiusSm: Dp,
    val stroke: Dp,
    val dark: Boolean,
)

private fun paletteOf(t: WTTheme): WTPalette = when (t) {
    WTTheme.NIGHT -> WTPalette(
        bg = Color(0xFF08090A),
        card = Color(0xFF121316),
        card2 = Color(0xFF1A1B1F),
        hair = Color(0xFF26272C),
        text = Color(0xFFF5F5F7),
        sub = Color(0xFF9C9CA6),
        subDim = Color(0xFF66666F),
        accent = Color(0xFFFF4A3D),
        onAccent = Color(0xFF08090A),
        wheel = Color(0xFFB72C22),
        wheelKey = Color(0xFF060607),
        wheelInk = Color(0xFF210503),
        deck = Color(0xFFD9D4C9),
        deckInk = Color(0xFF14161A),
        deckSub = Color(0xFF5C5F66),
        radiusLg = 42.dp, radiusMd = 28.dp, radiusSm = 18.dp, stroke = 1.7.dp,
        dark = true,
    )

    WTTheme.PAPER -> WTPalette(
        bg = Color(0xFFF4F4F1),
        card = Color(0xFFFFFFFF),
        card2 = Color(0xFFF0F0ED),
        hair = Color(0xFFE4E4DF),
        text = Color(0xFF111114),
        sub = Color(0xFF6A6A72),
        subDim = Color(0xFF9E9EA6),
        accent = Color(0xFFC2291D),
        onAccent = Color(0xFFFFFFFF),
        wheel = Color(0xFFA8231A),
        wheelKey = Color(0xFF1C0705),
        wheelInk = Color(0xFF3A0803),
        deck = Color(0xFF45474C),
        deckInk = Color(0xFFF3F1EC),
        deckSub = Color(0xFFB4B7BC),
        radiusLg = 12.dp, radiusMd = 10.dp, radiusSm = 8.dp, stroke = 2.1.dp,
        dark = false,
    )

    WTTheme.MINT -> WTPalette(
        bg = Color(0xFF74D9A4),
        card = Color(0xFFA9EAC6),
        card2 = Color(0xFF8DE2B4),
        hair = Color(0xFF58BC88),
        text = Color(0xFF05201A),
        sub = Color(0xFF15503A),
        subDim = Color(0xFF2F6E56),
        accent = Color(0xFF0B5D3A),
        onAccent = Color(0xFFE9FBF1),
        wheel = Color(0xFF0B5D3A),
        wheelKey = Color(0xFF04231A),
        wheelInk = Color(0xFF9FE3BC),
        deck = Color(0xFFE7E3D8),
        deckInk = Color(0xFF10221B),
        deckSub = Color(0xFF5F6B62),
        radiusLg = 26.dp, radiusMd = 18.dp, radiusSm = 14.dp, stroke = 1.9.dp,
        dark = false,
    )

    WTTheme.SKY -> WTPalette(
        bg = Color(0xFFA6CBE8),
        card = Color(0xFFCBE0F3),
        card2 = Color(0xFFB7D5ED),
        hair = Color(0xFF8CB4D3),
        text = Color(0xFF08202F),
        sub = Color(0xFF1F4A63),
        subDim = Color(0xFF48738E),
        accent = Color(0xFF0A5C99),
        onAccent = Color(0xFFF2F8FF),
        wheel = Color(0xFFFBFBF4),
        wheelKey = Color(0xFF16303F),
        wheelInk = Color(0xFF2A4E66),
        deck = Color(0xFF14303F),
        deckInk = Color(0xFFEAF3F9),
        deckSub = Color(0xFF8FA9B8),
        radiusLg = 26.dp, radiusMd = 18.dp, radiusSm = 14.dp, stroke = 1.9.dp,
        dark = false,
    )

    WTTheme.ROSE -> WTPalette(
        bg = Color(0xFFF5B4C4),
        card = Color(0xFFFBD3DC),
        card2 = Color(0xFFF8C4D0),
        hair = Color(0xFFDF9DAE),
        text = Color(0xFF330A17),
        sub = Color(0xFF66223A),
        subDim = Color(0xFF93546A),
        accent = Color(0xFFC2185B),
        onAccent = Color(0xFFFFF3F6),
        wheel = Color(0xFFE63E6D),
        wheelKey = Color(0xFF46071E),
        wheelInk = Color(0xFFFFDFE8),
        deck = Color(0xFF241016),
        deckInk = Color(0xFFFBE7ED),
        deckSub = Color(0xFFA98A93),
        radiusLg = 26.dp, radiusMd = 18.dp, radiusSm = 14.dp, stroke = 1.9.dp,
        dark = false,
    )

    WTTheme.TEAL -> WTPalette(
        bg = Color(0xFF12B3A6),
        card = Color(0xFF5AC9BF),
        card2 = Color(0xFF37BEB3),
        hair = Color(0xFF0C9A8F),
        text = Color(0xFF022019),
        sub = Color(0xFF094640),
        subDim = Color(0xFF2A675F),
        accent = Color(0xFFFF3E8F),
        onAccent = Color(0xFF38081F),
        wheel = Color(0xFFF2398B),
        wheelKey = Color(0xFF092A27),
        wheelInk = Color(0xFFFFE1EE),
        deck = Color(0xFF062421),
        deckInk = Color(0xFFE4F5F1),
        deckSub = Color(0xFF85A8A1),
        radiusLg = 26.dp, radiusMd = 18.dp, radiusSm = 14.dp, stroke = 1.9.dp,
        dark = false,
    )

    WTTheme.STEEL -> WTPalette(
        bg = Color(0xFFC7CBD0),
        card = Color(0xFFE0E3E6),
        card2 = Color(0xFFD2D6DA),
        hair = Color(0xFFADB3B8),
        text = Color(0xFF12161A),
        sub = Color(0xFF3C4346),
        subDim = Color(0xFF69706F),
        accent = Color(0xFF1C1F22),
        onAccent = Color(0xFFDDE1E4),
        wheel = Color(0xFF2A2D31),
        wheelKey = Color(0xFF0D0F11),
        wheelInk = Color(0xFF9299A0),
        deck = Color(0xFFF0EDE6),
        deckInk = Color(0xFF17191C),
        deckSub = Color(0xFF6B6660),
        radiusLg = 22.dp, radiusMd = 16.dp, radiusSm = 12.dp, stroke = 1.9.dp,
        dark = false,
    )

    WTTheme.VERMILION -> WTPalette(
        bg = Color(0xFF8E1B12),
        card = Color(0xFFA3261A),
        card2 = Color(0xFF7C150E),
        hair = Color(0xFF6C110B),
        text = Color(0xFFFFF3EF),
        sub = Color(0xFFF3BFB5),
        subDim = Color(0xFFC98E84),
        accent = Color(0xFFFFC24D),
        onAccent = Color(0xFF2A0A05),
        wheel = Color(0xFF4E0B05),
        wheelKey = Color(0xFF2A0703),
        wheelInk = Color(0xFFF0A79A),
        deck = Color(0xFFF0E4DA),
        deckInk = Color(0xFF2A0C06),
        deckSub = Color(0xFF8D6D5F),
        radiusLg = 26.dp, radiusMd = 18.dp, radiusSm = 14.dp, stroke = 1.9.dp,
        dark = true,
    )

    WTTheme.INDIGO -> WTPalette(
        bg = Color(0xFF0B1020),
        card = Color(0xFF141B30),
        card2 = Color(0xFF0F1628),
        hair = Color(0xFF232C46),
        text = Color(0xFFEDF0F8),
        sub = Color(0xFF9AA4BE),
        subDim = Color(0xFF6A7494),
        accent = Color(0xFF7C93FF),
        onAccent = Color(0xFF080B14),
        wheel = Color(0xFFE9EDF7),
        wheelKey = Color(0xFF1A2135),
        wheelInk = Color(0xFF2A3452),
        deck = Color(0xFF6C7691),
        deckInk = Color(0xFF0B1020),
        deckSub = Color(0xFF222941),
        radiusLg = 34.dp, radiusMd = 24.dp, radiusSm = 16.dp, stroke = 1.7.dp,
        dark = true,
    )
}

object WT {
    private var theme by mutableStateOf(WTTheme.NIGHT)
    private val cache = HashMap<WTTheme, WTPalette>()

    /** 切换主题。只在真正变化时写，避免组合期自激。 */
    fun applyTheme(target: WTTheme) {
        if (theme != target) theme = target
    }

    /** 兼容旧调用：深色走夜航，浅色走纸。 */
    fun apply(darkTheme: Boolean) = applyTheme(if (darkTheme) WTTheme.NIGHT else WTTheme.PAPER)

    val current: WTTheme get() = theme

    private val p: WTPalette get() = cache.getOrPut(theme) { paletteOf(theme) }

    val isDark: Boolean get() = p.dark

    // ── 语义色 ────────────────────────────────────────────────────
    val Bg: Color get() = p.bg
    val Card: Color get() = p.card
    val Card2: Color get() = p.card2
    val Bar: Color get() = p.card
    val Hair: Color get() = p.hair
    val Text: Color get() = p.text
    val Sub: Color get() = p.sub
    val SubDim: Color get() = p.subDim

    val Accent: Color get() = p.accent
    val OnAccent: Color get() = p.onAccent

    /** 强调色的极淡底：图标底板、进度条底、选中态。 */
    val AccentSoft: Color get() = p.accent.copy(alpha = if (p.dark) 0.13f else 0.10f)

    // ── 转盘：实体装置的三个色。换外观时整套一起换，盘就是这套配色的主色块。──
    val Wheel: Color get() = p.wheel
    val WheelKey: Color get() = p.wheelKey
    val WheelInk: Color get() = p.wheelInk

    // 操控区
    val Deck: Color get() = p.deck
    val DeckInk: Color get() = p.deckInk
    val DeckSub: Color get() = p.deckSub

    // ── 圆角与线宽 ────────────────────────────────────────────────
    val RadiusLg: Dp get() = p.radiusLg
    val RadiusMd: Dp get() = p.radiusMd
    val RadiusSm: Dp get() = p.radiusSm
    val Stroke: Dp get() = p.stroke

    // ── 兼容旧语义名（历史页面大量引用，改名会牵动几十处，保持原样） ──
    val Lemon: Color get() = Accent
    val OnLemon: Color get() = OnAccent

    val Blue: Color get() = if (isDark) Color(0xFF6FA8FF) else Color(0xFF0A63C4)
    val Green: Color get() = if (isDark) Color(0xFF3FD07A) else Color(0xFF137A45)
    val Orange: Color get() = if (isDark) Color(0xFFFFA12B) else Color(0xFFB4520A)
    val Pink: Color get() = if (isDark) Color(0xFFFF5C8A) else Color(0xFFC11B4F)
    val Purple: Color get() = if (isDark) Color(0xFFA98BFF) else Color(0xFF5B33CC)
    val Red: Color get() = if (isDark) Color(0xFFFF5A4E) else Color(0xFFC0141A)
    val Fill: Color get() = if (isDark) Color(0x14FFFFFF) else Color(0x0F000000)

    val AnimeViolet: Color get() = if (isDark) Color(0xFF9B6BFF) else Color(0xFF6E3AFF)
    val AnimePink: Color get() = if (isDark) Color(0xFFFF79B8) else Color(0xFFE0367F)
    val AnimeCyan: Color get() = if (isDark) Color(0xFF4FE0FF) else Color(0xFF0A8FA8)
    val AnimeGold: Color get() = if (isDark) Color(0xFFFFD166) else Color(0xFFA97A00)
    val AnimePaper: Color get() = if (isDark) Color(0xFF120A1C) else Color(0xFFFFF7FB)

    /** 外观选择器里的色点：盘色 + 底色，一眼看出这套长什么样。 */
    fun swatchOf(t: WTTheme): Pair<Color, Color> {
        val pal = cache.getOrPut(t) { paletteOf(t) }
        return pal.wheel to pal.bg
    }
}

val OkGreen: Color get() = WT.Green
val NearAmber: Color get() = WT.Orange
val WrongRed: Color get() = WT.Red

val Level1Accent: Color get() = WT.Blue
val Level1Soft: Color get() = if (WT.isDark) Color(0xFF10243D) else Color(0xFFE8F1FF)
val Level2Accent: Color get() = WT.Green
val Level2Soft: Color get() = if (WT.isDark) Color(0xFF102A1B) else Color(0xFFE7F6EC)
val Level3Accent: Color get() = WT.Purple
val Level3Soft: Color get() = if (WT.isDark) Color(0xFF241033) else Color(0xFFF4EBFA)

fun levelAccent(level: String): Color = when (level.uppercase()) {
    "L2" -> Level2Accent
    "L3" -> Level3Accent
    else -> Level1Accent
}

fun levelSoft(level: String): Color = when (level.uppercase()) {
    "L2" -> Level2Soft
    "L3" -> Level3Soft
    else -> Level1Soft
}

fun levelTitle(level: String): String = when (level.uppercase()) {
    "L2" -> "基础"
    "L3" -> "进阶"
    else -> "入门"
}

fun levelBlurb(level: String): String = when (level.uppercase()) {
    "L2" -> "能接住日常对话，把话说完整"
    "L3" -> "表达观点、绕开卡壳，说得像人话"
    else -> "先开口：问好、点单、问路、自我介绍"
}

private val AppTypography = Typography(
    displayLarge = TextStyle(fontSize = 34.sp, lineHeight = 41.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    displayMedium = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    headlineLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    headlineMedium = TextStyle(fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp),
    bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp),
)

@Composable
fun WordTalkTheme(
    content: @Composable () -> Unit,
) {
    val base = if (WT.isDark) darkColorScheme() else lightColorScheme()
    MaterialTheme(
        colorScheme = base.copy(
            primary = WT.Accent,
            onPrimary = WT.OnAccent,
            primaryContainer = Level1Soft,
            onPrimaryContainer = WT.Blue,
            secondary = WT.Purple,
            onSecondary = WT.OnAccent,
            secondaryContainer = Level3Soft,
            onSecondaryContainer = WT.Purple,
            tertiary = WT.Green,
            onTertiary = WT.OnAccent,
            tertiaryContainer = Level2Soft,
            onTertiaryContainer = WT.Green,
            background = WT.Bg,
            onBackground = WT.Text,
            surface = WT.Card,
            onSurface = WT.Text,
            surfaceVariant = WT.Card2,
            onSurfaceVariant = WT.Sub,
            outline = WT.Hair,
            outlineVariant = WT.Hair,
            error = WT.Red,
            onError = WT.OnAccent,
        ),
        typography = AppTypography,
        content = content,
    )
}

