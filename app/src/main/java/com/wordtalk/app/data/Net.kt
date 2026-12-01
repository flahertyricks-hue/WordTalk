package com.wordtalk.app.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * 联网能力（2026-11-29 新增，11-30 改探测目标）。
 *
 * 这个 App 的主体仍然是离线的：词库在本地、复习曲线在本地、发音靠系统 TTS。
 * 联网只为两件事服务，且都在用户主动点击时才发起：
 *   1. 跟读识别：系统识别引擎在没装离线语言包时要用网络；
 *   2. 连通性自检：让用户知道"现在断网，跟读可能只能靠离线包"。
 *
 * 不传任何学习数据、不上报埋点、不需要账号。
 *
 * 探测目标：**国内可达**的几家站点。原来探的是 gstatic.com（Google 的 204 接口），
 * 在国内经常直接被吞掉，于是 App 明明有网却一直显示"无网络"。
 * 现在依次试百度 / 腾讯 / 淘宝，谁先应答就算通——只要 TCP 能建起来、HTTP 有回包，
 * 哪怕回的是 403 也说明网络是通的，所以判定放宽到 200..499。
 */
class Net(private val context: Context) {

    /** 系统层面是否有网（Wi-Fi / 蜂窝 / 以太网）。不发起任何请求。 */
    fun online(): Boolean = runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(false)

    /**
     * 真连通性探测：本机有网 ≠ 真的能出去（连了个没网的 Wi-Fi 很常见）。
     * 只做 HEAD，不带任何参数，逐个试国内站点，有一个通就算通。
     */
    suspend fun reachable(timeoutMs: Int = 2500): Boolean = withContext(Dispatchers.IO) {
        if (!online()) return@withContext false
        val perTry = (timeoutMs / 2).coerceIn(600, 1600)
        for (url in PROBES) {
            if (probe(url, perTry)) return@withContext true
        }
        false
    }

    private fun probe(url: String, timeoutMs: Int): Boolean = runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection)
        conn.requestMethod = "HEAD"
        conn.instanceFollowRedirects = false
        conn.connectTimeout = timeoutMs
        conn.readTimeout = timeoutMs
        conn.useCaches = false
        conn.setRequestProperty("User-Agent", "WordTalk/1.0 (connectivity check)")
        val code = conn.responseCode
        conn.disconnect()
        code in 200..499
    }.getOrDefault(false)

    private companion object {
        /** 国内优先，全部 https（不依赖 cleartext 放行）。 */
        val PROBES = listOf(
            "https://www.baidu.com/favicon.ico",
            "https://www.qq.com/",
            "https://www.taobao.com/",
        )
    }
}
