package dev.ink.moxianji

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

internal val Ink = Color(0xFF16181B)
internal val Muted = Color(0xFF7C7C7C)

/** 纯白背景，最多有一点点纸的层次。 */
internal val Wallpaper = Brush.linearGradient(
    colors = listOf(Color.White, Color(0xFFFCFCFC), Color.White),
)

internal fun Color.lightened(amount: Float = 0.22f): Color = Color(
    red = red + (1f - red) * amount,
    green = green + (1f - green) * amount,
    blue = blue + (1f - blue) * amount,
    alpha = alpha,
)

internal fun Color.deepened(amount: Float = 0.78f): Color = Color(
    red = red * amount,
    green = green * amount,
    blue = blue * amount,
    alpha = alpha,
)

/** 桌面背景主题。 */
fun wallpaperFor(key: String): Brush = when (key) {
    "cream" -> Brush.linearGradient(listOf(Color(0xFFFFFDF7), Color(0xFFF7F0E3)))
    "gray" -> Brush.linearGradient(listOf(Color(0xFFF8F8F9), Color(0xFFEDEFF2)))
    "blush" -> Brush.linearGradient(listOf(Color(0xFFFFFBFB), Color(0xFFF7EEF1)))
    else -> Brush.linearGradient(listOf(Color.White, Color(0xFFFCFCFC), Color.White))
}
