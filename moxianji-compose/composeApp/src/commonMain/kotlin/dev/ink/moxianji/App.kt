package dev.ink.moxianji

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun App(clockText: String, store: LayoutStore) {
    MaterialTheme(colorScheme = lightColorScheme(background = Color(0xFFF5F6F8))) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().background(Wallpaper),
            contentAlignment = Alignment.Center,
        ) {
            if (maxWidth > 720.dp) {
                val shellHeight = minOf(maxHeight - 40.dp, 920.dp)
                Box(
                    modifier = Modifier
                        .width(maxOf(PHONE_WIDTH, minOf(shellHeight * 0.47f, 448.dp)))
                        .height(shellHeight)
                        .shadow(42.dp, RoundedCornerShape(52.dp), spotColor = Color(0x55303A4A), ambientColor = Color(0x33303A4A))
                        .clip(RoundedCornerShape(52.dp))
                        .background(Wallpaper),
                ) {
                    DesktopContent(clockText, store)
                }
            } else {
                DesktopContent(clockText, store)
            }
        }
    }
}
