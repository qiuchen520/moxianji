package dev.ink.moxianji

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

@Composable
actual fun HtmlViewer(html: String, modifier: Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("iOS 版还不能显示 HTML 应用", color = Muted)
    }
}

actual fun closeApp() = Unit

// 界面上没显示时间，iOS 先返回 0，别为了一个时间戳卡住编译
actual fun nowMillis(): Long = 0L

actual suspend fun httpGet(url: String, headers: Map<String, String>): String =
    throw IllegalStateException("iOS 版还没接网络")
