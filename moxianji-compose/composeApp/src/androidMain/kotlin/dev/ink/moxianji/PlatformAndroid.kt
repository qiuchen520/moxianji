package dev.ink.moxianji

import android.webkit.WebView
import java.util.LinkedHashMap
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.viewinterop.AndroidView

var currentActivity: ComponentActivity? = null

@Composable
actual fun HtmlViewer(html: String, modifier: Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                // 用系统 WebView（Chromium 内核），把能开的现代特性和性能开关都打开；
                // 不打包 GeckoView：体积 +40MB，完全不划算。
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.databaseEnabled = true
                settings.loadsImagesAutomatically = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.mediaPlaybackRequiresUserGesture = false
                settings.setSupportZoom(false)
                settings.builtInZoomControls = false
                settings.textZoom = 100
                settings.cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
                settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                if (android.os.Build.VERSION.SDK_INT >= 26) settings.safeBrowsingEnabled = true
                if (android.os.Build.VERSION.SDK_INT >= 29) {
                    runCatching {
                        forcesDarkMode()
                    }
                }
                setBackgroundColor(0xFF111317.toInt())
                // 站内网页不跳浏览器
                webViewClient = object : android.webkit.WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: android.webkit.WebResourceRequest?,
                    ): Boolean = false
                }
                webChromeClient = android.webkit.WebChromeClient()
                loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
            }
        },
    )
}

private fun WebView.forcesDarkMode() {
    runCatching {
        android.webkit.WebSettings::class.java
        val cls = android.webkit.WebView::class.java
        val method = android.webkit.WebSettings::class.java.getMethod(
            "setForceDark",
            Int::class.javaPrimitiveType,
        )
        method.invoke(settings, 2) // 2 = FORCE_DARK_AUTO
        cls.getMethod("setForceDarkAllowed", Boolean::class.javaPrimitiveType).invoke(this, true)
    }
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
    onReasoning: suspend (String) -> Unit,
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
        val thinking = StringBuilder()
        while (true) {
            val line = reader.readLine() ?: break
            if (!line.startsWith("data:")) continue
            val payload = line.removePrefix("data:").trim()
            if (payload == "[DONE]") break
            val think = extractReasoning(payload)
            if (think.isNotEmpty()) {
                thinking.append(think)
                onReasoning(thinking.toString())
            }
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

actual fun shareText(text: String) {
    val activity = currentActivity ?: return
    runCatching {
        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(android.content.Intent.EXTRA_TEXT, text)
        }
        // 长对话直接分享可能超过 Binder 上限，交给系统截断前先提示失败更好
        activity.startActivity(android.content.Intent.createChooser(send, "分享到"))
    }
}

@Composable
actual fun rememberImagePicker(onPicked: (ByteArray) -> Unit): () -> Unit {
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val ctx = currentActivity ?: return@rememberLauncherForActivityResult
        try {
            ctx.contentResolver.openInputStream(uri)?.use { onPicked(it.readBytes()) }
        } catch (_: Exception) {
            // 读不到就当没选
        }
    }
    return { launcher.launch("image/*") }
}

actual fun saveImageBytes(bytes: ByteArray): String {
    val ctx = currentActivity ?: return ""
    return try {
        val dir = java.io.File(ctx.filesDir, "images").apply { mkdirs() }
        val file = java.io.File(dir, "img_${System.currentTimeMillis()}.bin")
        file.writeBytes(bytes)
        file.absolutePath
    } catch (_: Exception) {
        ""
    }
}

/** 头像/图片的 LRU 缓存：列表滚动时不重复解码，头像也就不会每帧闪一下。 */
private val imageCache = object : LinkedHashMap<String, androidx.compose.ui.graphics.ImageBitmap>(32, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, androidx.compose.ui.graphics.ImageBitmap>?) = size > 48
}

private fun decodeSampled(path: String, maxSide: Int = 1280): androidx.compose.ui.graphics.ImageBitmap? {
    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    android.graphics.BitmapFactory.decodeFile(path, bounds)
    var sample = 1
    var w = bounds.outWidth
    var h = bounds.outHeight
    while (w / sample > maxSide || h / sample > maxSide) sample *= 2
    val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
    return android.graphics.BitmapFactory.decodeFile(path, opts)?.asImageBitmap()
}

@Composable
actual fun LocalImage(path: String, modifier: Modifier) {
    val bitmap by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(
        initialValue = imageCache[path],
        key1 = path,
    ) {
        if (value != null) return@produceState
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            decodeSampled(path)?.also { imageCache[path] = it }
        }
    }
    val bmp = bitmap
    if (bmp != null) {
        androidx.compose.foundation.Image(
            bitmap = bmp,
            contentDescription = null,
            modifier = modifier,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        )
    } else {
        androidx.compose.foundation.layout.Box(modifier.background(androidx.compose.ui.graphics.Color(0xFFEDEDED)))
    }
}

actual fun keepAliveSupported(): Boolean = true

actual fun setKeepAliveEnabled(enabled: Boolean) {
    val ctx = currentActivity ?: return
    val intent = android.content.Intent(ctx, KeepAliveService::class.java)
    if (enabled) {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            runCatching {
                ctx.requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1001)
            }
        }
        runCatching { ctx.startForegroundService(intent) }
    } else {
        runCatching { ctx.stopService(intent) }
    }
}

actual fun requestBatteryWhitelist() {
    val ctx = currentActivity ?: return
    runCatching {
        ctx.startActivity(
            android.content.Intent(
                android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                android.net.Uri.parse("package:${ctx.packageName}"),
            ),
        )
    }
}

actual fun openAppSettings() {
    val ctx = currentActivity ?: return
    runCatching {
        ctx.startActivity(
            android.content.Intent(
                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                android.net.Uri.parse("package:${ctx.packageName}"),
            ),
        )
    }
}

@Composable
actual fun SystemBackHandler(enabled: Boolean, onBack: () -> Unit) {
    androidx.activity.compose.BackHandler(enabled = enabled, onBack = onBack)
}

@Composable
actual fun rememberFilePicker(onPicked: (ByteArray, String) -> Unit): () -> Unit {
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val ctx = currentActivity ?: return@rememberLauncherForActivityResult
        try {
            val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes != null) {
                var name = uri.lastPathSegment?.substringAfterLast('/') ?: "导入文件"
                ctx.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0 && cursor.moveToFirst()) name = cursor.getString(idx) ?: name
                }
                onPicked(bytes, name)
            }
        } catch (_: Exception) {
            // 读不到就当没选
        }
    }
    return { launcher.launch("*/*") }
}

// ---- 权限清单 / 守护 ----

private fun hasAccessibility(ctx: android.content.Context): Boolean {
    val enabled = android.provider.Settings.Secure.getString(
        ctx.contentResolver,
        android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
    ).orEmpty()
    return enabled.contains("${ctx.packageName}/${GuardAccessibilityService::class.java.name}")
}

private fun hasUsageAccess(ctx: android.content.Context): Boolean {
    val appOps = ctx.getSystemService(android.content.Context.APP_OPS_SERVICE) as android.app.AppOpsManager
    val mode = if (android.os.Build.VERSION.SDK_INT >= 29) {
        appOps.unsafeCheckOpNoThrow(
            android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            ctx.packageName,
        )
    } else {
        @Suppress("DEPRECATION")
        appOps.checkOpNoThrow(
            android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            ctx.packageName,
        )
    }
    return mode == android.app.AppOpsManager.MODE_ALLOWED
}

actual fun platformPermissions(): List<MoxPermission> {
    val ctx = currentActivity ?: return emptyList()
    val notifications = if (android.os.Build.VERSION.SDK_INT >= 33) {
        ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
    val overlay = android.provider.Settings.canDrawOverlays(ctx)
    val battery = (ctx.getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager)
        .isIgnoringBatteryOptimizations(ctx.packageName)
    return listOf(
        MoxPermission("notifications", "通知权限", notifications, "没有它，AI 没法主动发消息找你"),
        MoxPermission("accessibility", "无障碍服务", hasAccessibility(ctx), "有了它，才能真正把被禁的应用关掉"),
        MoxPermission("overlay", "悬浮窗", overlay, "允许在别的应用上盖一层"),
        MoxPermission("usage", "使用情况访问", hasUsageAccess(ctx), "用来判断你偷偷开了什么"),
        MoxPermission("battery", "电池优化白名单", battery, "防止后台监视被系统杀掉"),
    )
}

actual fun requestPlatformPermission(id: String) {
    val activity = currentActivity ?: return
    runCatching {
        when (id) {
            "notifications" -> if (android.os.Build.VERSION.SDK_INT >= 33) {
                activity.requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1001)
            }
            "overlay" -> activity.startActivity(
                android.content.Intent(
                    android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    android.net.Uri.parse("package:${activity.packageName}"),
                ),
            )
            "accessibility" -> activity.startActivity(
                android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS),
            )
            "usage" -> activity.startActivity(
                android.content.Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS),
            )
            "battery" -> requestBatteryWhitelist()
        }
    }
}

actual fun postLocalNotification(title: String, text: String) {
    val ctx = currentActivity ?: return
    runCatching {
        val manager = ctx.getSystemService(android.app.NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_GUARD) == null) {
            manager.createNotificationChannel(
                android.app.NotificationChannel(
                    CHANNEL_GUARD,
                    "角色找你",
                    android.app.NotificationManager.IMPORTANCE_HIGH,
                ),
            )
        }
        val tap = android.app.PendingIntent.getActivity(
            ctx,
            1,
            android.content.Intent(ctx, MainActivity::class.java),
            android.app.PendingIntent.FLAG_IMMUTABLE,
        )
        manager.notify(
            2001,
            android.app.Notification.Builder(ctx, CHANNEL_GUARD)
                .setContentTitle(title)
                .setContentText(text)
                .setSmallIcon(android.R.drawable.stat_notify_chat)
                .setContentIntent(tap)
                .setAutoCancel(true)
                .build(),
        )
    }
}

actual fun guardSupported(): Boolean = true

const val CHANNEL_GUARD = "moxianji.guard"

actual fun resolveApp(query: String): Pair<String, String>? {
    val ctx = currentActivity ?: return null
    val q = query.trim().lowercase()
    if (q.isBlank()) return null
    return runCatching {
        val pm = ctx.packageManager
        val apps = pm.getInstalledApplications(android.content.pm.PackageManager.GET_META_DATA)
        apps.asSequence()
            .filter { it.packageName != ctx.packageName }
            .map { it to pm.getApplicationLabel(it).toString() }
            .firstOrNull { (info, label) ->
                info.packageName.lowercase() == q ||
                    info.packageName.lowercase().contains(q) ||
                    label.lowercase() == q ||
                    label.lowercase().contains(q)
            }
            ?.let { (info, label) -> info.packageName to label }
    }.getOrNull()
}

// ---- 朗读 ----

private var ttsEngine: android.speech.tts.TextToSpeech? = null
private var ttsReady = false
private var pendingSpeech: String? = null

private fun speakNow(text: String) {
    val engine = ttsEngine ?: return
    if (!ttsReady) {
        pendingSpeech = text
        return
    }
    engine.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "mox-${nowMillis()}")
}

actual fun speakText(text: String) {
    val ctx = currentActivity ?: return
    if (text.isBlank()) return
    val engine = ttsEngine
    if (engine == null) {
        pendingSpeech = text
        ttsEngine = android.speech.tts.TextToSpeech(ctx) { status ->
            ttsReady = status == android.speech.tts.TextToSpeech.SUCCESS
            if (ttsReady) {
                ttsEngine?.language = java.util.Locale.CHINA
                pendingSpeech?.let { speakNow(it) }
                pendingSpeech = null
            }
        }
        return
    }
    speakNow(text)
}

actual fun stopSpeaking() {
    runCatching { ttsEngine?.stop() }
    pendingSpeech = null
}

actual fun ttsAvailable(): Boolean = true

actual suspend fun httpRequest(
    method: String,
    url: String,
    headers: Map<String, String>,
    body: String?,
): HttpResult = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
    val conn = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
        requestMethod = method
        connectTimeout = 20_000
        readTimeout = 120_000
        headers.forEach { (k, v) -> setRequestProperty(k, v) }
        if (body != null) doOutput = true
    }
    try {
        if (body != null) conn.outputStream.use { it.write(body.toByteArray()) }
        val code = conn.responseCode
        val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
            ?.bufferedReader()?.use { it.readText() }.orEmpty()
        val respHeaders = conn.headerFields.orEmpty()
            .filterKeys { it != null }
            .mapKeys { it.key!!.lowercase() }
            .mapValues { it.value.joinToString(", ") }
        HttpResult(code, respHeaders, text)
    } finally {
        conn.disconnect()
    }
}

actual fun openUrl(url: String) {
    val ctx = currentActivity ?: return
    runCatching {
        ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)))
    }
}
