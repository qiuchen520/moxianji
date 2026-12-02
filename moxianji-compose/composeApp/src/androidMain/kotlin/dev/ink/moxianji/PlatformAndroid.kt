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
