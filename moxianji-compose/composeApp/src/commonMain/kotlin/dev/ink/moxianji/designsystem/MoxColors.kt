package dev.ink.moxianji.designsystem

import androidx.compose.ui.graphics.Color

/** 本项目自己的设计 token。 */

// Brand（品牌青绿）
val MoxGreen1000 = Color(0xFF092E2D)
val MoxGreen900 = Color(0xFF106461)
val MoxGreen600 = Color(0xFF19BA87)
val MoxGreen500 = Color(0xFF4DDEAB)
val MoxGreen100 = Color(0xFFCEF5E4)

// Base（石板灰）
val MoxSlate1000 = Color(0xFF101C28)
val MoxSlate950 = Color(0xFF1C2A39)
val MoxSlate900 = Color(0xFF2F3F4F)
val MoxSlate800 = Color(0xFF475767)
val MoxSlate700 = Color(0xFF667685)
val MoxSlate500 = Color(0xFF8597A9)
val MoxSlate400 = Color(0xFF9DADBE)
val MoxSlate200 = Color(0xFFD0D7DD)
val MoxSlate150 = Color(0xFFDCE0E5)
val MoxSlate100 = Color(0xFFF5F7F8)
val MoxWhite = Color(0xFFFFFFFF)
val MoxSlateAlpha14 = Color(0x14101C28)

// Red（错误/危险）
val MoxRed600 = Color(0xFFAA142A)
val MoxRed500 = Color(0xFFDA233E)
val MoxRed200 = Color(0xFFFF7987)

// Cake（聊天气泡柔和色，浅色主题）
val MoxBubbleViolet = Color(0xFFF0D9FF)
val MoxBubbleGreen = Color(0xFFDEFFD9)
val MoxBubbleBlue = Color(0xFFD9E8FF)
val MoxBubblePink = Color(0xFFFFE0E6)
val MoxBubbleOrange = Color(0xFFFFE8D9)
val MoxBubbleYellow = Color(0xFFFFF9D9)
val MoxBubbleTeal = Color(0xFFD9FFF2)
val MoxBubblePurple = Color(0xFFE6D9FF)
val MoxBubbleRed = Color(0xFFFFD9DC)
val MoxBubbleMint = Color(0xFFE0FFE8)

data class MoxExtendedColors(
    val textPrimary: Color = MoxSlate1000,
    val textSecondary: Color = MoxSlate700,
    val textTertiary: Color = MoxSlate500,
    val textPlaceholder: Color = MoxSlate400,
    val textDisabled: Color = MoxSlate200,
    val surfaceLower: Color = MoxSlate100,
    val surfaceHigher: Color = MoxWhite,
    val surfaceOutline: Color = MoxSlateAlpha14,
    val success: Color = MoxGreen600,
    val onSuccess: Color = MoxWhite,
    val cakeTeal: Color = MoxBubbleTeal,
    val cakeBlue: Color = MoxBubbleBlue,
    val cakeViolet: Color = MoxBubbleViolet,
    val cakePink: Color = MoxBubblePink,
    val cakeYellow: Color = MoxBubbleYellow,
    val cakeGreen: Color = MoxBubbleGreen,
    val cakeOrange: Color = MoxBubbleOrange,
    val cakePurple: Color = MoxBubblePurple,
    val cakeRed: Color = MoxBubbleRed,
    val cakeMint: Color = MoxBubbleMint,
) {
    /** 群聊里按说话人分气泡颜色。 */
    val cakePalette: List<Color>
        get() = listOf(cakeTeal, cakeBlue, cakeViolet, cakePink, cakeYellow, cakeGreen, cakeOrange, cakePurple)
}
