package com.wordtalk.app.speech

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

/**
 * 在线发音（2026-11-30）。
 *
 * 为什么加这条通道：部分模拟器 / 国产 ROM 上，系统 TTS 引擎会"初始化成功、也回调 onStart"，
 * 但声音就是出不来；用户那边听起来就是"点了没声"。App 本来就能联网，所以发音不再吊死在
 * 系统语音引擎上：
 *
 *  1) 先把单词/短语的 mp3 下回来（有道词典发音，美音），存进 cacheDir/voice；
 *  2) 用 MediaPlayer 走媒体通道播放，跟系统 TTS 完全是两条路；
 *  3) 下不到（没网 / 超时 / 返回不是音频）就返回 false，外层再退回系统 TTS。
 *
 * 同一个词第二次点直接读缓存，不再走网络。
 */
class OnlineVoice(private val context: Context) {

    private val dir: File = File(context.cacheDir, "voice").apply { mkdirs() }
    private var player: MediaPlayer? = null
    private var seq = 0

    suspend fun play(text: String, rate: Float): Boolean = withContext(Dispatchers.Main) {
        val my = ++seq
        if (!hasNetwork()) return@withContext false
        val file = withContext(Dispatchers.IO) {
            withTimeoutOrNull(6500) { runCatching { fetch(text) }.getOrNull() }
        } ?: return@withContext false
        if (my != seq) return@withContext true // 已被后一次点击顶掉

        releasePlayer()

        val ready = CompletableDeferred<Boolean>()
        val mp = MediaPlayer()
        return@withContext try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            mp.setDataSource(file.absolutePath)
            mp.setOnPreparedListener {
                if (my != seq) {
                    ready.complete(false)
                    return@setOnPreparedListener
                }
                runCatching {
                    if (rate < 0.95f) {
                        it.playbackParams = it.playbackParams.setSpeed(rate.coerceIn(0.5f, 1.5f))
                    }
                }
                it.start()
                ready.complete(true)
            }
            mp.setOnErrorListener { _, what, extra ->
                Log.w(TAG, "media error what=$what extra=$extra")
                ready.complete(false)
                true
            }
            mp.setOnCompletionListener { done ->
                if (player === done) releasePlayer()
            }
            mp.prepareAsync()
            val ok = withTimeoutOrNull(6000) { ready.await() } ?: false
            if (!ok) {
                runCatching { mp.release() }
                false
            } else {
                player = mp
                Log.d(TAG, "online play ok len=${text.length} bytes=${file.length()}")
                true
            }
        } catch (e: Exception) {
            Log.w(TAG, "play fail: ${e.message}")
            runCatching { mp.release() }
            false
        }
    }

    /**
     * 下载（带缓存）。返回可播放的本地文件；失败返回 null。
     *
     * 两个源：
     *  · 百度翻译的发音接口，长短语也能读（有道那个超过两个词就 500）；
     *  · 有道词典发音，单词质量好，作为兜底。
     * 只在网络请求里用；失败自动换下一个，全失败就交给系统 TTS。
     */
    private fun fetch(text: String): File? {
        val sources = listOf(
            "baidu" to ("https://fanyi.baidu.com/gettts?lan=en&spd=3&source=web&text=" +
                URLEncoder.encode(text, "UTF-8")),
            "youdao" to ("https://dict.youdao.com/dictvoice?type=2&audio=" +
                URLEncoder.encode(text, "UTF-8")),
        )
        for ((name, url) in sources) {
            val key = md5("$name|$text")
            val file = File(dir, "$key.mp3")
            if (file.exists() && file.length() > 800) return file
            val bytes = download(url) ?: continue
            if (!looksLikeAudio(bytes)) {
                Log.w(TAG, "$name returned non-audio (${bytes.size}B)")
                continue
            }
            val tmp = File(dir, "$key.tmp")
            runCatching { tmp.writeBytes(bytes) }
            if (tmp.renameTo(file)) {
                Log.d(TAG, "$name cached ${bytes.size}B for ${text.take(24)}")
                return file
            }
            tmp.delete()
        }
        return null
    }

    private fun download(url: String): ByteArray? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 2500
                readTimeout = 4500
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                Log.w(TAG, "http $code from ${url.take(40)}")
                return null
            }
            val bytes = conn.inputStream.use { it.readBytes() }
            if (bytes.size < 800) {
                Log.w(TAG, "response too small (${bytes.size}B)")
                return null
            }
            bytes
        } catch (e: Exception) {
            Log.w(TAG, "download fail: ${e.message}")
            null
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    /** mp3 头：ID3 或帧同步 0xFFEx。防止把错误页当音频存下来。 */
    private fun looksLikeAudio(b: ByteArray): Boolean {
        if (b.size < 4) return false
        val id3 = b[0] == 0x49.toByte() && b[1] == 0x44.toByte() && b[2] == 0x33.toByte()
        val sync = (b[0].toInt() and 0xFF) == 0xFF && (b[1].toInt() and 0xE0) == 0xE0
        return id3 || sync
    }

    fun stop() {
        releasePlayer()
    }

    private fun hasNetwork(): Boolean = runCatching {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(false)

    private fun releasePlayer() {
        runCatching {
            player?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        player = null
    }

    private fun md5(s: String): String {
        val d = MessageDigest.getInstance("MD5").digest(s.toByteArray())
        return d.joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val TAG = "WordTalkVoice"
    }
}
