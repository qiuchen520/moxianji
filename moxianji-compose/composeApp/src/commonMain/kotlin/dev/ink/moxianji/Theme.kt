package dev.ink.moxianji

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

internal val Ink = Color(0xFF2A2723)
internal val Muted = Color(0xFF8C8478)

/** 米白纸色，比纯白暖一点。 */
internal val Wallpaper = Brush.linearGradient(
    colors = listOf(Color(0xFFFDFBF7), Color(0xFFF7F0E4), Color(0xFFFBF6EC)),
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
