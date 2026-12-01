package com.wordtalk.app.speech

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.wordtalk.app.data.Prefs

/**
 * 触感反馈：答对 / 答错用不同节奏，比系统那"一下轻震"更好分辨。
 * 只驱动本地马达，不涉及任何数据；用户可在「我的 → 震动反馈」关掉。
 *
 * 兼容策略：能自定义波形就按振幅给；老设备与模拟器只吃系统预定义触感
 * （CLICK / DOUBLE_CLICK / TICK），那就退到预定义，保证"点了有感觉"。
 */
class Haptics(
    context: Context,
    private val prefs: Prefs,
    private val sfx: Sfx? = null,
) {

    private val vibrator: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (_: Exception) {
        null
    }

    /** 极轻一下：键盘、翻卡。"嗒"一声 + 极短震动。 */
    fun soft() {
        sfx?.tick()
        play(longArrayOf(0L, 6L), intArrayOf(0, 45), FX_TICK)
    }

    /** 轻一下：点单词发音、点了「记住了」。 */
    fun light() {
        sfx?.press()
        play(longArrayOf(0L, 9L), intArrayOf(0, 70), FX_CLICK)
    }

    /** 答对：干脆一下。 */
    fun ok() {
        sfx?.press()
        play(longArrayOf(0L, 12L), intArrayOf(0, 120), FX_CLICK)
    }

    /** 答错：连着两下。 */
    fun fail() {
        sfx?.fail()
        play(longArrayOf(0L, 16L, 26L, 16L), intArrayOf(0, 150, 0, 90), FX_DOUBLE)
    }

    private fun play(timing: LongArray, amps: IntArray, fallbackId: Int) {
        if (!prefs.haptics()) return
        val v = vibrator ?: return
        if (!v.hasVibrator()) return

        val effect = runCatching {
            if (v.hasAmplitudeControl()) {
                VibrationEffect.createWaveform(timing, amps, -1)
            } else {
                fallback(fallbackId, timing)
            }
        }.getOrElse {
            runCatching { fallback(fallbackId, timing) }.getOrNull() ?: return
        }
        runCatching { v.vibrate(effect) }
    }

    private fun fallback(effectId: Int, timing: LongArray): VibrationEffect {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return VibrationEffect.createPredefined(effectId)
        }
        return VibrationEffect.createOneShot(timing.sum(), VibrationEffect.DEFAULT_AMPLITUDE)
    }
}

// 这几个是 Android Q 的预定义触感 id。写成常量而不是直接引 VibrationEffect.EFFECT_*，
// 因为那是 API 29 字段，minSdk 26 会被 lint 判为 InlinedApi（其实值内联后是安全的）。
private const val FX_CLICK = 0
private const val FX_DOUBLE = 1
private const val FX_TICK = 2
