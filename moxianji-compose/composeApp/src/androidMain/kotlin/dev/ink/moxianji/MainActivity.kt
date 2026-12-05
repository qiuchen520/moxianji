package dev.ink.moxianji

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        currentActivity = this
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // 全屏：隐藏系统状态栏和导航栏，下滑临时出现后自动收起
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        val clock = SimpleDateFormat("HH:mm", Locale.CHINA).format(Date())
        val store = PrefsLayoutStore(this)
        // 上次开着后台保活：启动时把前台服务拉起来
        if (store.get("keep.alive") == "1") {
            runCatching { startForegroundService(android.content.Intent(this, KeepAliveService::class.java)) }
        }
        setContent { App(clockText = clock, store = store) }
    }
}
