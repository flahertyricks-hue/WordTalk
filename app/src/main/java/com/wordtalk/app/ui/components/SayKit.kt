package com.wordtalk.app.ui.components

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.wordtalk.app.AppContainer
import kotlinx.coroutines.launch

/**
 * 点一下就朗读：先轻震一下，再交给系统 TTS。
 * 没有英语语音包时弹一句人话的提示，绝不"点了没反应"。
 *
 * 用法：val say = rememberSay(container); say(word, 1f)
 */
@Composable
fun rememberSay(container: AppContainer): (String, Float) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val say: (String, Float) -> Unit = remember(container) {
        { text: String, rate: Float ->
            if (text.isNotBlank()) {
                container.haptics.light()
                scope.launch {
                    val played = runCatching { container.tts.speakChecked(text, rate) }
                        .getOrDefault(false)
                    if (!played) {
                        Toast.makeText(
                            context,
                            "这台设备还没有英文语音：系统设置 → 文字转语音，启用手机自带的语音引擎（或装任意语音包）",
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                }
            }
        }
    }
    return say
}
