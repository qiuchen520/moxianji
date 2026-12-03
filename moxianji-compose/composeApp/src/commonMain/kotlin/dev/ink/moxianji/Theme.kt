package dev.ink.moxianji

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

/**
 * 全局 UI 主题：MiuixTheme 一层包住整个 App，
 * 颜色沿用墨线机的黑白墨线，圆角用普通圆角（smoothRounding=false，老设备省 GPU）。
 */
@Composable
fun MoxTheme(content: @Composable () -> Unit) {
    // 配色照 Chirp（参考五）的设计系统：青绿 brand + 石板灰文字 + 浅灰底
    MiuixTheme(
        colors = lightColorScheme(
            primary = Color(0xFF19BA87),
            onPrimary = Color.White,
            primaryVariant = Color(0xFF4DDEAB),
            onPrimaryVariant = Color(0xFF106461),
            secondary = Color(0xFFF5F7F8),
            onSecondary = Color(0xFF101C28),
            secondaryVariant = Color(0xFFF5F7F8),
            onSecondaryVariant = Color(0xFF101C28),
            secondaryContainer = Color(0xFFF5F7F8),
            onSecondaryContainer = Color(0xFF667685),
            tertiaryContainer = Color(0xFFCEF5E4),
            onTertiaryContainer = Color(0xFF106461),
            background = Color(0xFFF5F7F8),
            onBackground = Color(0xFF101C28),
            onBackgroundVariant = Color(0xFF667685),
            surface = Color.White,
            onSurface = Color(0xFF101C28),
            surfaceVariant = Color(0xFFF1F4F6),
            surfaceContainer = Color.White,
            surfaceContainerHigh = Color.White,
            surfaceContainerHighest = Color(0xFFE9EDF1),
            dividerLine = Color(0x14101C28),
            error = Color(0xFFDA233E),
            onError = Color.White,
        ),
        smoothRounding = false,
        content = content,
    )
}

internal val Ink = Color(0xFF101C28)
internal val Muted = Color(0xFF667685)

/** 纯白背景，最多有一点点纸的层次。 */
internal val Wallpaper = Brush.linearGradient(
    colors = listOf(Color(0xFFF5F7F8), Color(0xFFEDF1F4), Color(0xFFF5F7F8)),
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
