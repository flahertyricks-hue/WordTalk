package com.wordtalk.app.domain

/**
 * 主题只有两种：浅色 / 深色（另有“跟随系统”，见 ThemeStore）。
 * 2026-11-27 已确认：七套换肤主题（糖果原味、抹茶书房、樱花便签、薄荷清晨、
 * 深夜墨蓝、深海夜航、炫彩全息）全部移除，不再有主题商店、主题价格、
 * 用奖励换主题的入口。旧用户存的旧主题名一律回退，见 [Themes.byId]。
 *
 * 主题只影响观感，不碰任何学习逻辑。实际配色走 ui/theme/Theme.kt 的
 * WT 语义色（深色/浅色两套），这里只保留 id + 名称，供偏好存储与回退用。
 */
data class ThemeSpec(
    val id: String,
    val name: String,
)

object Themes {

    const val DEFAULT_ID = "light"

    val LIGHT = ThemeSpec(id = "light", name = "浅色")
    val DARK = ThemeSpec(id = "dark", name = "深色")

    /** 仅有的两种主题。 */
    val all: List<ThemeSpec> = listOf(LIGHT, DARK)

    /**
     * 按 id 取主题。旧主题名安全回退，不闪退：
     * - "midnight"（深夜墨蓝）是唯一的深色旧主题，回退到深色；
     * - 其余旧名（holo / candy / mint / ocean / sakura / matcha 等）
     *   以及未知值，一律回退到浅色。
     */
    fun byId(id: String?): ThemeSpec = when (id) {
        "dark", "midnight" -> DARK
        "light" -> LIGHT
        else -> LIGHT
    }
}
