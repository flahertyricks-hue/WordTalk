package com.wordtalk.app.speech

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognitionService
import android.speech.SpeechRecognizer

/**
 * 语音识别引擎清单（2026-11-30）。
 *
 * 用户的硬要求："能用国内的就用国内的"。
 * 所以这里做三件事：
 *   1. 把手机里所有 RecognitionService 列出来（讯飞/百度/华为/小米…都是这一套接口）；
 *   2. 排序时国内引擎优先、Google 排最后；
 *   3. 选中的引擎存进 SharedPreferences，下次直接用，不再走"系统默认"。
 *
 * 一个引擎都没装时返回空表，上层据此把跟读降级成"不计分的跟读窗口"，不要整页废掉。
 */
data class AsrEngine(
    val pkg: String,
    val cls: String,
    val label: String,
) {
    val component: ComponentName get() = ComponentName(pkg, cls)
    val key: String get() = "$pkg/$cls"

    /** Google 的识别服务在国内机型上基本不可用，只作兜底。 */
    val google: Boolean
        get() = pkg.contains("google", true) || label.contains("google", true)

    val domestic: Boolean get() = !google

    /** 短名：系统给的 label 常常是"Speech Recognition and Synthesis from Google"这种长句，一行放不下。 */
    val short: String
        get() {
            val s = (pkg + " " + label).lowercase()
            return when {
                s.contains("iflytek") || s.contains("xunfei") -> "讯飞语音"
                s.contains("baidu") -> "百度语音"
                s.contains("tencent") -> "腾讯语音"
                s.contains("aliyun") || s.contains("alibaba") -> "阿里语音"
                s.contains("huawei") || s.contains("hihonor") -> "华为语音"
                s.contains("miui") || s.contains("xiaomi") -> "小爱语音"
                s.contains("oppo") || s.contains("vivo") -> "手机语音"
                s.contains("sogou") -> "搜狗语音"
                s.contains("google") -> "Google 语音"
                label.length > 8 -> label.take(8)
                else -> label
            }
        }
}

object AsrEngines {

    private val CN_HINTS = listOf(
        "iflytek", "xunfei", "baidu", "tencent", "aliyun", "alibaba", "amap",
        "miui", "xiaomi", "huawei", "hihonor", "honor", "oppo", "vivo", "meizu",
        "sogou", "bytedance", "doubao", "volc", "samsung", "flyme",
    )

    /** 设备上所有可用引擎，国内优先、Google 垫底。 */
    fun list(ctx: Context): List<AsrEngine> = runCatching {
        val pm = ctx.packageManager
        pm.queryIntentServices(
            Intent(RecognitionService.SERVICE_INTERFACE),
            PackageManager.GET_META_DATA,
        )
            .mapNotNull { it.serviceInfo }
            .map { si ->
                val label = runCatching { si.loadLabel(pm).toString() }
                    .getOrDefault(si.packageName)
                AsrEngine(si.packageName, si.name, label)
            }
            .distinctBy { it.key }
            .sortedWith(
                compareBy(
                    { if (it.google) 2 else if (isCn(it)) 0 else 1 },
                    { it.label },
                )
            )
    }.getOrDefault(emptyList())

    private fun isCn(e: AsrEngine): Boolean {
        val s = (e.pkg + " " + e.label).lowercase()
        return CN_HINTS.any { s.contains(it) }
    }

    /** 用户选过的 → 否则排在第一的那个（国内优先）。 */
    fun pick(ctx: Context): AsrEngine? {
        val all = list(ctx)
        if (all.isEmpty()) return null
        val saved = savedKey(ctx)
        return all.firstOrNull { it.key == saved } ?: all.first()
    }

    /** 轮换到下一个引擎（自检页的"换识别引擎"用）。 */
    fun cycle(ctx: Context): AsrEngine? {
        val all = list(ctx)
        if (all.isEmpty()) return null
        val cur = pick(ctx)
        val i = all.indexOfFirst { it.key == cur?.key }
        val next = all[(i + 1).mod(all.size)]
        save(ctx, next)
        return next
    }

    fun save(ctx: Context, e: AsrEngine) {
        sp(ctx).edit().putString(KEY, e.key).apply()
    }

    fun savedKey(ctx: Context): String? = sp(ctx).getString(KEY, null)

    /** 一句话描述当前引擎，给"我的 → 发音"和读单词页底部用。 */
    fun describe(ctx: Context): String {
        val e = pick(ctx)
            ?: return if (runCatching { SpeechRecognizer.isRecognitionAvailable(ctx) }
                    .getOrDefault(false)
            ) "系统默认" else "没装识别引擎"
        return if (e.domestic) e.short else "${e.short}·兜底"
    }

    /** 有没有能用的引擎：清单为空时再看一眼系统默认。 */
    fun usable(ctx: Context): Boolean = list(ctx).isNotEmpty() ||
        runCatching { SpeechRecognizer.isRecognitionAvailable(ctx) }.getOrDefault(false)

    private fun sp(ctx: Context) =
        ctx.getSharedPreferences("wordtalk_prefs", Context.MODE_PRIVATE)

    private const val KEY = "asr_engine"
}
