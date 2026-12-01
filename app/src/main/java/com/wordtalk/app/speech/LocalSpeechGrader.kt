package com.wordtalk.app.speech

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlin.math.max
import kotlin.math.min

/**
 * 本机跟读识别（B 方案，2026-11-29；2026-11-30 改成"国内引擎优先"）。
 *
 * 用 Android 自带的 SpeechRecognizer，不引 50MB 离线模型，也不调自家云接口：
 * - 引擎：从 [AsrEngines] 里取用户选过的那个（国内引擎排在前面），没有就用系统默认；
 * - 请求里带 EXTRA_PREFER_OFFLINE，装了英文离线包就完全离线跑；
 * - 一个引擎都没有时 [available] 返回 false，读单词页会退化成"不计分的跟读窗口"。
 *
 * 评分是"听得对不对"，不是"像不像母语者"：把识别结果和目标词做归一化编辑距离，
 * 换算成 0..100。它会漏判口音、但不会瞎给高分 —— 对一个背单词工具够用了。
 */
class LocalSpeechGrader(
    private val context: Context,
    private val engine: AsrEngine? = AsrEngines.pick(context),
) {

    private var recognizer: SpeechRecognizer? = null
    private var cancelled = false

    fun available(): Boolean = AsrEngines.usable(context)

    /** 当前用的引擎名，页面底部那行提示会显示它。 */
    fun engineLabel(): String {
        val e = engine
        if (e != null) return if (e.domestic) e.short else "${e.short}·兜底"
        return if (available()) "系统默认" else "没装识别引擎"
    }

    /** 开始一次识别。[onDone] 带回所有候选文本；[onError] 带回系统错误码。 */
    fun listen(onDone: (List<String>) -> Unit, onError: (Int) -> Unit) {
        if (!available()) {
            onError(ERROR_UNAVAILABLE)
            return
        }
        release()
        cancelled = false

        val r = create()
        if (r == null) {
            onError(ERROR_UNAVAILABLE)
            return
        }
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}

            override fun onError(error: Int) {
                if (!cancelled) onError(error)
                release()
            }

            override fun onResults(results: Bundle?) {
                val list = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    .orEmpty()
                if (!cancelled) onDone(list)
                release()
            }

            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            // 国内引擎多数支持端上识别：能离线就离线，省流量也省得卡在网络上
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        }
        runCatching { r.startListening(intent) }.onFailure { onError(ERROR_UNAVAILABLE) }
    }

    /** 先用用户选中的引擎；没有就试系统端上识别；再不行用系统默认。 */
    private fun create(): SpeechRecognizer? {
        val e = engine
        if (e != null) {
            runCatching { SpeechRecognizer.createSpeechRecognizer(context, e.component) }
                .getOrNull()
                ?.let { return it }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                if (SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
                    SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                } else null
            }.getOrNull()?.let { return it }
        }
        return runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
    }

    fun cancel() {
        cancelled = true
        release()
    }

    private fun release() {
        val r = recognizer ?: return
        recognizer = null
        runCatching { r.cancel() }
        runCatching { r.destroy() }
    }

    companion object {
        const val ERROR_UNAVAILABLE = -100

        /** 把系统错误码翻成人话（国内机型的报错和 Google 那套不完全一样）。 */
        fun errorText(code: Int): String = when (code) {
            ERROR_UNAVAILABLE -> "这台机器没装语音识别引擎 · 跟读照常走，只是不计分"
            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
            SpeechRecognizer.ERROR_SERVER,
            -> "识别引擎连不上 · 换一个引擎，或装英文离线语音包"
            SpeechRecognizer.ERROR_CLIENT -> "识别被系统打断了，再按一次中心键"
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "没听到声音 · 贴近一点，读完再松手"
            SpeechRecognizer.ERROR_NO_MATCH -> "没听清 · 再说一遍，慢一点"
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "麦克风被别的应用占着，先把它关掉"
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "没有麦克风权限，只能听不能评分"
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE,
            -> "这个引擎没有美音 · 我的 → 发音 里换一个引擎"
            else -> "识别失败（$code），再按一次中心键"
        }
    }
}

object PronScore {

    /** 把识别候选里最像的一条挑出来，给 0..100。 */
    fun best(target: String, candidates: List<String>): Pair<Int, String> {
        val t = normalize(target)
        if (t.isEmpty()) return 0 to ""
        var bestScore = 0
        var bestText = candidates.firstOrNull().orEmpty()
        for (c in candidates) {
            val s = score(t, normalize(c))
            if (s > bestScore) {
                bestScore = s
                bestText = c
            }
        }
        return bestScore to bestText
    }

    fun score(target: String, said: String): Int {
        if (said.isEmpty()) return 0
        if (target == said) return 100
        // 目标词常常只是整句里的一个词：识别出 "I know people" 也该算对
        if (said.split(" ").contains(target)) return 98
        val d = distance(target, said)
        val len = max(target.length, said.length)
        val base = (1f - d.toFloat() / len) * 100f
        // 短词容错更低：读错一个字母就掉得厉害，避免 "cat" 读成 "cut" 还拿高分
        val penalty = if (target.length <= 4) 8f else 0f
        return (base - penalty).coerceIn(0f, 100f).toInt()
    }

    fun normalize(s: String): String =
        s.lowercase()
            .replace(Regex("[^a-z' ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun distance(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = min(min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            val tmp = prev
            prev = cur
            cur = tmp
        }
        return prev[b.length]
    }
}
