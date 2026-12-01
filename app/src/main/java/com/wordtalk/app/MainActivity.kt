package com.wordtalk.app

import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.wordtalk.app.ui.AppNav
import com.wordtalk.app.ui.theme.WT
import com.wordtalk.app.ui.theme.WTTheme
import com.wordtalk.app.ui.theme.WordTalkTheme

class MainActivity : ComponentActivity() {

    private val container: AppContainer
        get() = (application as WordTalkApp).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 全屏沉浸（2026-11-29）：状态栏连时间/信号/电池一起收起来，画面顶到屏幕最上沿。
        // 下拉或上划可以临时唤出系统栏，松手后自动隐藏 —— 这是系统允许的边界，
        // 不做"连手势都禁掉"的 kiosk 模式，否则用户退不出去。
        WindowCompat.setDecorFitsSystemWindows(window, false)
        enterImmersive()

        setContent {
            // 只保留一套“夜航”配色；旧版本存过的外观偏好不再读取。
            WT.applyTheme(WTTheme.NIGHT)
            LaunchedEffect(Unit) {
                // 系统栏已隐藏，这两行只在用户临时划出状态栏时决定图标明暗
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = false
                controller.isAppearanceLightNavigationBars = false
                // 窗口底色固定为夜航底色：边缘回弹时不至于闪出别的颜色
                window.setBackgroundDrawable(ColorDrawable(WT.Bg.toArgb()))
            }
            WordTalkTheme {
                AppNav(container = container)
            }
        }
    }

    /** 收起状态栏与导航栏；上划/下拉可临时唤出，之后自动收回。 */
    private fun enterImmersive() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // 弹过权限框、键盘、切回前台之后系统栏会自己冒出来，这里再收一次
        if (hasFocus) enterImmersive()
    }

    /**
     * 有些系统栏不是由焦点变化带回来的：录音时的隐私指示条、识别服务的浮层、
     * Toast 都可能在界面上把状态栏顶回来，而窗口焦点一直没变。
     * 1.2 秒补一次 hide()，已经是隐藏状态时是空操作，代价可以忽略。
     */
    private val immersiveTicker = object : Runnable {
        override fun run() {
            enterImmersive()
            window.decorView.postDelayed(this, 1200)
        }
    }

    override fun onResume() {
        super.onResume()
        window.decorView.postDelayed(immersiveTicker, 800)
    }

    override fun onPause() {
        super.onPause()
        window.decorView.removeCallbacks(immersiveTicker)
    }

    override fun onStop() {
        super.onStop()
        // 离开界面就别继续念，避免后台突然出声
        container.tts.stop()
    }
}
