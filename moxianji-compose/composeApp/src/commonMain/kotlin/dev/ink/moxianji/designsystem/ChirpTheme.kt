package dev.ink.moxianji.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 主题移植自 Chirp（MIT License, © 2025 dev.gaddal）。
 * 字族用系统 sans（中文会走系统字体），尺寸/字重沿用 Chirp。
 */
private val baseFamily = FontFamily.SansSerif

private val ChirpTypography = Typography(
    titleLarge = TextStyle(fontFamily = baseFamily, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, lineHeight = 36.sp),
    titleMedium = TextStyle(fontFamily = baseFamily, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 28.sp),
    titleSmall = TextStyle(fontFamily = baseFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontFamily = baseFamily, fontWeight = FontWeight.Normal, fontSize = 18.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontFamily = baseFamily, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodySmall = TextStyle(fontFamily = baseFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = baseFamily, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 24.sp),
    labelSmall = TextStyle(fontFamily = baseFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    headlineSmall = TextStyle(fontFamily = baseFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp),
    displaySmall = TextStyle(fontFamily = baseFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 14.sp),
)

val ChirpLightScheme = lightColorScheme(
    primary = ChirpBrand600,
    onPrimary = ChirpBase0,
    primaryContainer = ChirpBrand100,
    onPrimaryContainer = ChirpBrand900,
    secondary = ChirpBase100,
    onSecondary = ChirpBase1000,
    secondaryContainer = ChirpBase150,
    onSecondaryContainer = ChirpBase900,
    tertiary = ChirpBrand500,
    onTertiary = ChirpBrand1000,
    background = ChirpBase100,
    onBackground = ChirpBase1000,
    surface = ChirpBase0,
    onSurface = ChirpBase1000,
    surfaceVariant = ChirpBase150,
    onSurfaceVariant = ChirpBase700,
    surfaceContainer = ChirpBase0,
    surfaceContainerLow = ChirpBase100,
    surfaceContainerHigh = ChirpBase0,
    outline = ChirpBase200,
    outlineVariant = ChirpBase150,
    error = ChirpRed500,
    onError = ChirpBase0,
)

val LocalChirpExtendedColors = staticCompositionLocalOf { ChirpExtendedColors() }

/** 扩展色访问器：`MaterialTheme.chirp.textSecondary` 这样用。 */
val MaterialTheme.chirp: ChirpExtendedColors
    @Composable
    @ReadOnlyComposable
    get() = LocalChirpExtendedColors.current

/** 聊天页用 Chirp 的 Material3 主题包一层。 */
@Composable
fun ChirpTheme(
    colors: androidx.compose.material3.ColorScheme = ChirpLightScheme,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalChirpExtendedColors provides ChirpExtendedColors(),
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = ChirpTypography,
            content = content,
        )
    }
}

/** 供非 Material 组件用的文字色（Miuix 页面也能取到同一套）。 */
object ChirpText {
    val Primary = ChirpBase1000
    val Secondary = ChirpBase700
    val Tertiary = ChirpBase500
    val Placeholder = ChirpBase400
    val Outline: Color = ChirpBase1000Alpha14
}
