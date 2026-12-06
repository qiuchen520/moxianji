package dev.ink.moxianji

import androidx.compose.foundation.background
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

// 没有时间戳就不显示时间，iOS 版先留空
actual fun fmtClock(ts: Long): String = ""

actual fun fmtDay(ts: Long): String = ""

actual suspend fun httpGet(url: String, headers: Map<String, String>): String =
    throw IllegalStateException("iOS 版还没接网络")

actual suspend fun streamChat(
    url: String,
    headers: Map<String, String>,
    body: String,
    onDelta: suspend (String) -> Unit,
    onReasoning: suspend (String) -> Unit,
): String {
    val text = postJson(url, headers, body)
    val reply = extractReply(text)
    onDelta(reply)
    return reply
}

actual fun copyToClipboard(text: String) {
    platform.UIKit.UIPasteboard.generalPasteboard.string = text
}

actual fun clipboardText(): String =
    platform.UIKit.UIPasteboard.generalPasteboard.string ?: ""

// iOS 这轮只保证编译；分享面板等接入 iOS 版时再写。
actual fun shareText(text: String) {
    platform.UIKit.UIPasteboard.generalPasteboard.string = text
}

@Composable
actual fun rememberImagePicker(onPicked: (ByteArray) -> Unit): () -> Unit = {}

actual fun saveImageBytes(bytes: ByteArray): String = ""

@Composable
actual fun LocalImage(path: String, modifier: Modifier) {
    androidx.compose.foundation.layout.Box(
        modifier.background(androidx.compose.ui.graphics.Color(0xFFEDEDED)),
    )
}

// iOS 不允许常驻后台，这里明确不支持，界面据此隐藏开关
actual fun keepAliveSupported(): Boolean = false

actual fun setKeepAliveEnabled(enabled: Boolean) = Unit

actual fun requestBatteryWhitelist() = Unit

actual fun openAppSettings() = Unit

@Composable
actual fun SystemBackHandler(enabled: Boolean, onBack: () -> Unit) = Unit

@Composable
actual fun rememberFilePicker(onPicked: (ByteArray, String) -> Unit): () -> Unit = {}

// iOS 这轮只保证编译：权限/守护/通知都先空实现。
actual fun platformPermissions(): List<MoxPermission> = emptyList()

actual fun requestPlatformPermission(id: String) = Unit

actual fun postLocalNotification(title: String, text: String) = Unit

actual fun guardSupported(): Boolean = false

actual fun resolveApp(query: String): Pair<String, String>? = null

// iOS 只保证编译：朗读先空实现。
actual fun speakText(text: String) = Unit

actual fun stopSpeaking() = Unit

actual fun ttsAvailable(): Boolean = false

// iOS 只保证编译：没有响应头就先退化成普通请求。
actual suspend fun httpRequest(
    method: String,
    url: String,
    headers: Map<String, String>,
    body: String?,
): HttpResult {
    val text = if (body != null) postJson(url, headers, body) else httpGet(url, headers)
    return HttpResult(200, emptyMap(), text)
}

// iOS 只保证编译：外部链接先不做。
actual fun openUrl(url: String) = Unit
