package dev.ink.moxianji

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 白底桌面 + 应用页面。 */
@Composable
fun App(clockText: String, store: LayoutStore) {
    val settings = remember { AppSettings(store) }
    val desk = remember { DeskState(store) }
    var openApp by remember { mutableStateOf<String?>(null) }
    MaterialTheme(colorScheme = lightColorScheme(background = Color.White)) {
        Box(Modifier.fillMaxSize().background(Wallpaper)) {
            DesktopContent(clockText, desk) { appId -> openApp = appId }
            when (openApp) {
                "settings" -> SettingsPage(settings) { openApp = null }
                "chat" -> ChatPage(settings) { openApp = null }
                "store" -> StorePage(desk) { openApp = null }
                null -> Unit
                else -> PlaceholderPage(openApp ?: "", openApp == "chat") { openApp = null }
            }
        }
    }
}

@Composable
private fun PlaceholderPage(title: String, isChat: Boolean, onBack: () -> Unit) {
    val name = appInfo(title)?.name ?: title
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Wallpaper)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().padding(20.dp)) {
            Text(
                "返回",
                color = Muted,
                fontSize = 13.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onBack() }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
            Text(name, color = Ink, fontSize = 17.sp)
            Text("这个应用还没搬过来。", color = Muted, fontSize = 12.sp)
        }
    }
}
