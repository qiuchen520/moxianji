package dev.ink.moxianji.designsystem

import androidx.compose.ui.graphics.Color

/**
 * 配色与排版移植自 Chirp（MIT License, © 2025 dev.gaddal）。
 * 只保留本项目用得到的 token，命名保持一致，方便以后对照上游更新。
 */

// Brand（品牌青绿）
val ChirpBrand1000 = Color(0xFF092E2D)
val ChirpBrand900 = Color(0xFF106461)
val ChirpBrand600 = Color(0xFF19BA87)
val ChirpBrand500 = Color(0xFF4DDEAB)
val ChirpBrand100 = Color(0xFFCEF5E4)

// Base（石板灰）
val ChirpBase1000 = Color(0xFF101C28)
val ChirpBase950 = Color(0xFF1C2A39)
val ChirpBase900 = Color(0xFF2F3F4F)
val ChirpBase800 = Color(0xFF475767)
val ChirpBase700 = Color(0xFF667685)
val ChirpBase500 = Color(0xFF8597A9)
val ChirpBase400 = Color(0xFF9DADBE)
val ChirpBase200 = Color(0xFFD0D7DD)
val ChirpBase150 = Color(0xFFDCE0E5)
val ChirpBase100 = Color(0xFFF5F7F8)
val ChirpBase0 = Color(0xFFFFFFFF)
val ChirpBase1000Alpha14 = Color(0x14101C28)

// Red（错误/危险）
val ChirpRed600 = Color(0xFFAA142A)
val ChirpRed500 = Color(0xFFDA233E)
val ChirpRed200 = Color(0xFFFF7987)

// Cake（聊天气泡柔和色，浅色主题）
val ChirpCakeLightViolet = Color(0xFFF0D9FF)
val ChirpCakeLightGreen = Color(0xFFDEFFD9)
val ChirpCakeLightBlue = Color(0xFFD9E8FF)
val ChirpCakeLightPink = Color(0xFFFFE0E6)
val ChirpCakeLightOrange = Color(0xFFFFE8D9)
val ChirpCakeLightYellow = Color(0xFFFFF9D9)
val ChirpCakeLightTeal = Color(0xFFD9FFF2)
val ChirpCakeLightPurple = Color(0xFFE6D9FF)
val ChirpCakeLightRed = Color(0xFFFFD9DC)
val ChirpCakeLightMint = Color(0xFFE0FFE8)

/** Chirp 的扩展色：Material colorScheme 之外的那部分 token。 */
data class ChirpExtendedColors(
    val textPrimary: Color = ChirpBase1000,
    val textSecondary: Color = ChirpBase700,
    val textTertiary: Color = ChirpBase500,
    val textPlaceholder: Color = ChirpBase400,
    val textDisabled: Color = ChirpBase200,
    val surfaceLower: Color = ChirpBase100,
    val surfaceHigher: Color = ChirpBase0,
    val surfaceOutline: Color = ChirpBase1000Alpha14,
    val success: Color = ChirpBrand600,
    val onSuccess: Color = ChirpBase0,
    val cakeTeal: Color = ChirpCakeLightTeal,
    val cakeBlue: Color = ChirpCakeLightBlue,
    val cakeViolet: Color = ChirpCakeLightViolet,
    val cakePink: Color = ChirpCakeLightPink,
    val cakeYellow: Color = ChirpCakeLightYellow,
    val cakeGreen: Color = ChirpCakeLightGreen,
    val cakeOrange: Color = ChirpCakeLightOrange,
    val cakePurple: Color = ChirpCakeLightPurple,
    val cakeRed: Color = ChirpCakeLightRed,
    val cakeMint: Color = ChirpCakeLightMint,
) {
    /** 群聊里按说话人分气泡颜色。 */
    val cakePalette: List<Color>
        get() = listOf(cakeTeal, cakeBlue, cakeViolet, cakePink, cakeYellow, cakeGreen, cakeOrange, cakePurple)
}
