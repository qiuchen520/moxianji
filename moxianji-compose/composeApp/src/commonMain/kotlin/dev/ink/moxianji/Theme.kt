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
    MiuixTheme(
        colors = lightColorScheme(
            // 参考三（糯米机）的柔和靛蓝强调色：HSL(245,25%,65%) 附近
            primary = Color(0xFF6F76D8),
            onPrimary = Color.White,
            primaryVariant = Color(0xFF5C63CC),
            onPrimaryVariant = Color(0xFFDCDEF8),
            secondaryVariant = Color(0xFFF2F2F2),
            onSecondaryVariant = Ink,
            // 页面底改成浅灰、卡片纯白浮起来（比「白底灰卡」干净很多）
            background = Color(0xFFF4F5F7),
            onBackground = Ink,
            onBackgroundVariant = Color(0xFF8A8F98),
            // 卡片色：Miuix 默认 lightColorScheme 里 surface/surfaceContainer 是纯白，白卡片叠白背景会看不见，
            // 这里统一改成浅灰，页面留白、卡片浮起来（MIUI 设置页的样子）
            surface = Color.White,
            onSurface = Ink,
            surfaceVariant = Color(0xFFF1F2F4),
            surfaceContainer = Color.White,
            surfaceContainerHigh = Color.White,
            surfaceContainerHighest = Color(0xFFEDEFF2),
            dividerLine = Color(0xFFE9EBEF),
            secondaryContainer = Color(0xFFF2F2F2),
            onSecondaryContainer = Muted,
        ),
        smoothRounding = false,
        content = content,
    )
}

internal val Ink = Color(0xFF16181B)
internal val Muted = Color(0xFF7C7C7C)

/** 纯白背景，最多有一点点纸的层次。 */
internal val Wallpaper = Brush.linearGradient(
    colors = listOf(Color(0xFFF7F8FA), Color(0xFFEFF1F4), Color(0xFFF5F6F8)),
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
