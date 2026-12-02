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
