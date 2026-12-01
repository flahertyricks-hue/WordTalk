package com.wordtalk.app.speech

import android.content.Context
import android.media.AudioAttributes
import android.os.Bundle
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

/**
 * 只放美音：固定 en-US。
 *
 * 2026-11-30 第三版：不再只认 Google / 只认"本地音色"。
 *
 * 之前两个坑：
 *  1) 只挑本地音色。模拟器或没下语音包的机器上 usVoiceAvailable = false，
 *     于是整页直接静默，用户只会觉得"点了没声"。
 *  2) TTS 默认走"提示音"通道；很多国产 ROM / 模拟器会把这条通道一起静音。
 *
 * 现在的做法：
 *  · 先把系统默认引擎试一遍，不行再遍历 TextToSpeech.getEngines()，
 *    谁支持 en-US 就用谁 —— 小米/华为/vivo 这些自带引擎都能命中，不需要装 Google；
 *  · 本地音色优先，没有本地就接受联网音色（等待时间放宽）；
 *  · 音频属性固定走 USAGE_MEDIA，跟媒体音量一致，最不容易被静音策略吞掉；
 *  · 每台机器只探测一次，探测结果写日志（WordTalkTts），方便在雷电里对照。
 */
class TtsSpeaker(context: Context) {

    private val appContext = context.applicationContext
    private val online = OnlineVoice(appContext)
    private var tts: TextToSpeech? = null
    private var ready: CompletableDeferred<Boolean>? = null

    private val startedIds = ConcurrentHashMap.newKeySet<String>()
    private val failedIds = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var lastUtteranceId: String? = null

    /** 系统里找到能读 en-US 的引擎。 */
    @Volatile
    var usVoiceAvailable: Boolean = false
        private set

    /** 有不需要联网的美音音色——决定"离线也能读"。 */
    @Volatile
    var localUsVoice: Boolean = false
        private set

    /** 实际选中的引擎包名（探测失败时退回系统默认值）。 */
    @Volatile
    private var chosenEngine: String? = null

    /** 系统默认引擎包名，自检面板要显示给用户看。 */
    val engineName: String
        get() = chosenEngine
            ?: runCatching {
                Settings.Secure.getString(appContext.contentResolver, "tts_default_synth")
            }.getOrNull()
            ?: "系统默认"

    private suspend fun ensureReady(): Boolean {
        ready?.let { return it.await() }
        val deferred = CompletableDeferred<Boolean>()
        ready = deferred

        // 默认引擎 + 系统里所有引擎，去重后逐个试
        val installed = runCatching {
            val probe = TextToSpeech(appContext, null)
            val list = probe.engines.orEmpty().map { it.name }
            runCatching { probe.shutdown() }
            list
        }.getOrDefault(emptyList())
        val names: List<String?> = (listOf(null) + installed).distinct()

        var ok = false
        for (name in names) {
            // 每个引擎单独打日志：装了什么、为什么没用，一眼能看出来
            val usable = withTimeoutOrNull(9000) { tryEngine(name) } ?: false
            Log.d(TAG, "probe engine=${name ?: "default"} usable=$usable")
            if (usable) {
                ok = true
                chosenEngine = name ?: runCatching {
                    Settings.Secure.getString(appContext.contentResolver, "tts_default_synth")
                }.getOrNull()
                break
            }
            tts?.let { runCatching { it.shutdown() } }
            tts = null
        }

        usVoiceAvailable = ok
        Log.d(
            TAG,
            "init done ok=$ok local=$localUsVoice engine=$engineName tried=${names.size}",
        )
        deferred.complete(ok)
        // 失败不缓存：引擎可能只是这一刻没起来（冷启动、被系统杀过），下一次点击要能重试，
        // 否则一次失败就永远弹"没有语音"，只能杀 App 重进。
        if (!ok) ready = null
        return ok
    }

    /** 试一个引擎：初始化 → setLanguage(en-US) → 挑音色。成功就把引擎留在 [tts]。 */
    private suspend fun tryEngine(name: String?): Boolean =
        suspendCancellableCoroutine { cont ->
            var engine: TextToSpeech? = null
            val listener = TextToSpeech.OnInitListener { status ->
                if (status != TextToSpeech.SUCCESS) {
                    if (cont.isActive) cont.resume(false)
                    return@OnInitListener
                }
                val e = engine
                if (e == null) {
                    if (cont.isActive) cont.resume(false)
                    return@OnInitListener
                }
                val lang = runCatching { e.setLanguage(Locale.US) }
                    .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
                val langOk = lang != TextToSpeech.LANG_MISSING_DATA &&
                    lang != TextToSpeech.LANG_NOT_SUPPORTED
                val voiceOk = pickUsVoice(e)
                val ok = langOk && voiceOk
                Log.d(TAG, "engine init status=$status lang=$lang langOk=$langOk voiceOk=$voiceOk")
                if (ok) attach(e) else runCatching { e.shutdown() }
                if (cont.isActive) cont.resume(ok)
            }
            engine = runCatching {
                if (name == null) TextToSpeech(appContext, listener)
                else TextToSpeech(appContext, listener, name)
            }.getOrNull()
            if (engine == null && cont.isActive) cont.resume(false)
            cont.invokeOnCancellation { runCatching { engine?.shutdown() } }
        }

    private fun attach(engine: TextToSpeech) {
        tts = engine
        // 走媒体通道：提示音通道会被不少 ROM 的"触摸提示音/静音"策略吞掉
        runCatching {
            engine.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
        }
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                utteranceId?.let { startedIds.add(it) }
                Log.d(TAG, "onStart $utteranceId")
            }

            override fun onDone(utteranceId: String?) = Unit

            @Deprecated("Java 侧旧签名，系统仍可能回调")
            override fun onError(utteranceId: String?) {
                utteranceId?.let { failedIds.add(it) }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                utteranceId?.let { failedIds.add(it) }
            }
        })
    }

    /**
     * 挑一个美音音色：优先本地音色（离线也能读），没有本地就把联网音色也用上。
     * 引擎完全不给音色列表时不判死，交给 speak() 自己去试。
     */
    private fun pickUsVoice(engine: TextToSpeech): Boolean {
        val us = try {
            engine.voices?.filter { it.locale == Locale.US }
        } catch (_: Exception) {
            null
        } ?: return true
        if (us.isEmpty()) {
            localUsVoice = false
            return true
        }
        val local = us.filter { !it.isNetworkConnectionRequired }
        val localBest = local.firstOrNull { it.quality >= Voice.QUALITY_HIGH }
            ?: local.firstOrNull()
        if (localBest != null) {
            runCatching { engine.voice = localBest }
            localUsVoice = true
            return true
        }
        val net = us.firstOrNull { it.quality >= Voice.QUALITY_HIGH } ?: us.first()
        runCatching { engine.voice = net }
        localUsVoice = false
        return true
    }

    /**
     * 播放一句话，并返回"引擎真的开口了没有"。
     * 无可用引擎 / 引擎报错时返回 false —— 调用方要给用户提示。
     */
    suspend fun speakChecked(text: String, rate: Float = 1.0f): Boolean =
        withContext(Dispatchers.Main) {
            // 先走在线发音：系统 TTS 在某些模拟器/ROM 上"报成功但没声"，这条路更实在。
            // 下不到音频（没网/超时）再回落到系统引擎。
            if (runCatching { online.play(text, rate) }.getOrDefault(false)) {
                Log.d(TAG, "online voice ok")
                return@withContext true
            }
            // 最多两轮：第一轮失败（引擎被杀 / 冷启动没起来）就丢掉重来一次
            repeat(2) { round ->
                if (!ensureReady()) {
                    Log.w(TAG, "speak aborted: no usable en-US engine (round=$round)")
                    ready = null
                    return@repeat
                }
                val engine = tts
                if (engine == null) {
                    ready = null
                    return@repeat
                }
                runCatching { engine.setSpeechRate(rate.coerceIn(0.5f, 1.5f)) }
                val id = "utt-" + System.nanoTime()
                lastUtteranceId = id
                if (engine.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), id) != TextToSpeech.SUCCESS) {
                    Log.w(TAG, "speak() returned not SUCCESS (round=$round), reset engine")
                    resetEngine()
                    return@repeat
                }
                Log.d(TAG, "speak queued len=${text.length} local=$localUsVoice engine=$engineName")
                // 联网音色要先把音频拉回来；本地音色在卡顿的模拟器上也可能慢半拍
                val limit = if (localUsVoice) 1800 else 3000
                var waited = 0
                while (waited < limit) {
                    if (startedIds.contains(id)) return@withContext true
                    if (failedIds.contains(id)) {
                        Log.w(TAG, "engine reported error for $id (round=$round)")
                        resetEngine()
                        return@repeat
                    }
                    // 被后一次点击打断的，不算失败
                    if (lastUtteranceId != id) return@withContext true
                    delay(50)
                    waited += 50
                }
                // 超过等待窗口但引擎没报错：多半只是慢，不再误判成"没有语音"弹提示
                Log.w(TAG, "no onStart within ${limit}ms, assume queued")
                return@withContext true
            }
            false
        }

    /** 播放一句话。rate: 1.0 正常，0.75 慢速。 */
    suspend fun speak(text: String, rate: Float = 1.0f) {
        speakChecked(text, rate)
    }

    /** 初始化并返回是否找到能读 en-US 的引擎。 */
    suspend fun hasUsVoice(): Boolean = ensureReady()

    /** 丢掉当前引擎，下一次点击重新探测（引擎被系统杀掉后能自愈）。 */
    private fun resetEngine() {
        runCatching { tts?.shutdown() }
        tts = null
        ready = null
        chosenEngine = null
        usVoiceAvailable = false
        localUsVoice = false
    }

    fun stop() {
        online.stop()
        tts?.stop()
    }

    fun shutdown() {
        online.stop()
        tts?.stop()
        tts?.shutdown()
        tts = null
        ready = null
        startedIds.clear()
        failedIds.clear()
    }

    private companion object {
        const val TAG = "WordTalkTts"
    }
}
