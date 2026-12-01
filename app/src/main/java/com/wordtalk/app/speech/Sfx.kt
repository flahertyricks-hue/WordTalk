package com.wordtalk.app.speech

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log
import com.wordtalk.app.R

/**
 * 按键音效（2026-11-30）。
 *
 * 三个音都是现场合成的 16-bit 单声道 wav，放在 res/raw 里，加起来不到 30KB：
 *  - tick  极短的高频"嗒"，给转盘滚动、翻卡这种高频轻操作；
 *  - press 一个 55ms 的小"嗒噗"，给确认类按键；
 *  - fail  两段下行的短音，给答错。
 *
 * 走 USAGE_MEDIA 而不是 USAGE_ASSISTANCE_SONIFICATION：
 * 提示音通道在很多机型/模拟器上会被"触摸提示音"或静音策略一起掐掉，
 * 表现就是"代码明明播了但没声音"。走媒体通道，跟媒体音量一致，最稳。
 * SoundPool 是异步加载的，刚启动那一下如果还没装载完就静音，不报错、不卡界面。
 */
class Sfx(context: Context) {

    private val pool: SoundPool? = runCatching {
        SoundPool.Builder()
            .setMaxStreams(3)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .build()
    }.getOrNull()

    private val tickId: Int = load(context, R.raw.sfx_tick)
    private val pressId: Int = load(context, R.raw.sfx_press)
    private val failId: Int = load(context, R.raw.sfx_fail)

    init {
        // 出问题时能一眼看出是"没装载"还是"装载了没响"
        Log.d(TAG, "bank ready tick=$tickId press=$pressId fail=$failId pool=${pool != null}")
    }

    private fun load(context: Context, res: Int): Int =
        pool?.let { p ->
            runCatching {
                p.setOnLoadCompleteListener { _, sampleId, status ->
                    Log.d(TAG, "sample $sampleId status=$status")
                }
                p.load(context, res, 1)
            }.getOrDefault(0)
        } ?: 0

    /** 转盘一格、翻一张卡。 */
    fun tick() = play(tickId, 0.9f)

    /** 确认 / 记住 / 进页。 */
    fun press() = play(pressId, 0.95f)

    /** 答错。 */
    fun fail() = play(failId, 0.9f)

    private fun play(id: Int, volume: Float) {
        if (id == 0) {
            Log.w(TAG, "play skipped: sample not loaded")
            return
        }
        val ret = runCatching { pool?.play(id, volume, volume, 1, 0, 1f) }.getOrNull() ?: 0
        if (ret == 0) Log.w(TAG, "play returned 0 (id=$id)") else Log.d(TAG, "play id=$id ret=$ret")
    }

    private companion object {
        const val TAG = "WordTalkSfx"
    }
}
