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
