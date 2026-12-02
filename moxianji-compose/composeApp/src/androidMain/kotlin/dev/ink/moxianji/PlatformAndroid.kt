package dev.ink.moxianji

import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

var currentActivity: ComponentActivity? = null

@Composable
actual fun HtmlViewer(html: String, modifier: Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
            }
        },
    )
}

actual fun closeApp() {
    currentActivity?.finish()
}

actual fun nowMillis(): Long = System.currentTimeMillis()

actual fun fmtClock(ts: Long): String =
    if (ts <= 0) "" else java.text.SimpleDateFormat("HH:mm", java.util.Locale.CHINA).format(java.util.Date(ts))

actual fun fmtDay(ts: Long): String {
    if (ts <= 0) return ""
    val fmt = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.CHINA)
    val day = fmt.format(java.util.Date(ts))
    if (day == fmt.format(java.util.Date())) return "今天"
    val cal = java.util.Calendar.getInstance()
    cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
    if (day == fmt.format(cal.time)) return "昨天"
    return java.text.SimpleDateFormat("M月d日", java.util.Locale.CHINA).format(java.util.Date(ts))
}

actual suspend fun httpGet(url: String, headers: Map<String, String>): String =
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val conn = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 20_000
            readTimeout = 60_000
            headers.forEach { (key, value) -> setRequestProperty(key, value) }
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) error("接口返回 $code：${text.take(200)}")
            text
        } finally {
            conn.disconnect()
        }
    }

actual suspend fun streamChat(
    url: String,
    headers: Map<String, String>,
    body: String,
    onDelta: suspend (String) -> Unit,
): String = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
    val conn = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
        requestMethod = "POST"
        doOutput = true
        connectTimeout = 20_000
        readTimeout = 180_000
        headers.forEach { (key, value) -> setRequestProperty(key, value) }
        setRequestProperty("Accept", "text/event-stream")
    }
    try {
        conn.outputStream.use { it.write(body.toByteArray()) }
        val code = conn.responseCode
        if (code !in 200..299) {
            val err = conn.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
            error("接口返回 $code：${err.take(200)}")
        }
        val reader = conn.inputStream.bufferedReader()
        val full = StringBuilder()
        while (true) {
            val line = reader.readLine() ?: break
            if (!line.startsWith("data:")) continue
            val payload = line.removePrefix("data:").trim()
            if (payload == "[DONE]") break
            val delta = extractReply(payload)
            if (delta.isNotEmpty()) {
                full.append(delta)
                onDelta(full.toString())
            }
        }
        if (full.isEmpty()) {
            // 服务端不支持流式：退回非流式再取一次
            val text = postJson(url, headers.filterKeys { it != "Accept" }, body.replace("\"stream\":true", "\"stream\":false"))
            val reply = extractReply(text)
            onDelta(reply)
            return@withContext reply
        }
        full.toString()
    } finally {
        conn.disconnect()
    }
}

actual fun copyToClipboard(text: String) {
    val activity = currentActivity ?: return
    val manager = activity.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
        as android.content.ClipboardManager
    manager.setPrimaryClip(android.content.ClipData.newPlainText("moxianji", text))
}

actual fun clipboardText(): String {
    val activity = currentActivity ?: return ""
    val manager = activity.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
        as android.content.ClipboardManager
    return manager.primaryClip?.getItemAt(0)?.coerceToText(activity)?.toString() ?: ""
}
