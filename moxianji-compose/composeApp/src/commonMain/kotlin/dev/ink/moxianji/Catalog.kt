package dev.ink.moxianji

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

/** 桌面上能摆的东西只有这些：应用图标和小组件。 */
data class AppInfo(
    val appId: String,
    val name: String,
    val icon: ImageVector,
    val tint: Color,
    val isWidget: Boolean = false,
)

val AppCatalog: List<AppInfo> = listOf(
    AppInfo("chat", "聊天", Icons.Outlined.ChatBubbleOutline, Color(0xFF4A93FF)),
    AppInfo("characters", "角色", Icons.Outlined.PersonOutline, Color(0xFFFF9A4A)),
    AppInfo("gallery", "相册", Icons.Outlined.PhotoLibrary, Color(0xFF8E6BFF)),
    AppInfo("diary", "日记", Icons.Outlined.MenuBook, Color(0xFF3FB979)),
    AppInfo("settings", "设置", Icons.Outlined.Settings, Color(0xFF7C8796)),
    AppInfo("widget.quote", "诗句", Icons.Outlined.MenuBook, Color(0xFFB4544E), isWidget = true),
)

fun appInfo(appId: String): AppInfo? = AppCatalog.firstOrNull { it.appId == appId }
