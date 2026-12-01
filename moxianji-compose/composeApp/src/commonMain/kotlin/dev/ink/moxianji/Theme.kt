package dev.ink.moxianji

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

internal val Ink = Color(0xFF1C1E22)
internal val Muted = Color(0xFF8A8F98)

internal val Wallpaper = Brush.linearGradient(
    colors = listOf(Color(0xFFF8FAFE), Color(0xFFE9EFF8), Color(0xFFF7F1F4)),
)

/** 宽屏（平板/桌面）上把桌面装进一个手机壳里，别拉成一盘散沙。 */
internal val PHONE_WIDTH = 402.dp
