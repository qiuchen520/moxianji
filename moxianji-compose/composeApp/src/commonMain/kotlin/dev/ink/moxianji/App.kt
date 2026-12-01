package dev.ink.moxianji

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/** 不分手机/平板：整屏就是桌面，内容限宽居中，不去套手机壳。 */
@Composable
fun App(clockText: String, store: LayoutStore) {
    MaterialTheme(colorScheme = lightColorScheme(background = Color(0xFFF5F6F8))) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().background(Wallpaper),
            contentAlignment = Alignment.TopCenter,
        ) {
            DesktopContent(clockText, store)
        }
    }
}
