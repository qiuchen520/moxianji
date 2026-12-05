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

private val baseFamily = FontFamily.SansSerif

private val MoxTypography = Typography(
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

val MoxLightScheme = lightColorScheme(
    primary = MoxGreen600,
    onPrimary = MoxWhite,
    primaryContainer = MoxGreen100,
    onPrimaryContainer = MoxGreen900,
    secondary = MoxSlate100,
    onSecondary = MoxSlate1000,
    secondaryContainer = MoxSlate150,
    onSecondaryContainer = MoxSlate900,
    tertiary = MoxGreen500,
    onTertiary = MoxGreen1000,
    background = MoxSlate100,
    onBackground = MoxSlate1000,
    surface = MoxWhite,
    onSurface = MoxSlate1000,
    surfaceVariant = MoxSlate150,
    onSurfaceVariant = MoxSlate700,
    surfaceContainer = MoxWhite,
    surfaceContainerLow = MoxSlate100,
    surfaceContainerHigh = MoxWhite,
    outline = MoxSlate200,
    outlineVariant = MoxSlate150,
    error = MoxRed500,
    onError = MoxWhite,
)

val LocalMoxExtendedColors = staticCompositionLocalOf { MoxExtendedColors() }

/** 扩展色访问器：`MaterialTheme.mox.textSecondary` 这样用。 */
val MaterialTheme.mox: MoxExtendedColors
    @Composable
    @ReadOnlyComposable
    get() = LocalMoxExtendedColors.current

@Composable
fun MoxMaterialTheme(
    colors: androidx.compose.material3.ColorScheme = MoxLightScheme,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalMoxExtendedColors provides MoxExtendedColors(),
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = MoxTypography,
            content = content,
        )
    }
}

/** 供非 Material 组件用的文字色（Miuix 页面也能取到同一套）。 */
object MoxText {
    val Primary = MoxSlate1000
    val Secondary = MoxSlate700
    val Tertiary = MoxSlate500
    val Placeholder = MoxSlate400
    val Outline: Color = MoxSlateAlpha14
}
