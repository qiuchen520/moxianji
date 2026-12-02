package dev.ink.moxianji

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.WbSunny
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
    AppInfo("chat", "聊天", Icons.Outlined.ChatBubbleOutline, Color(0xFF2F63C8)),
    AppInfo("characters", "角色", Icons.Outlined.PersonOutline, Color(0xFFD07A28)),
    AppInfo("gallery", "相册", Icons.Outlined.PhotoLibrary, Color(0xFF6A4CC0)),
    AppInfo("diary", "日记", Icons.Outlined.MenuBook, Color(0xFF2C8555)),
    AppInfo("settings", "设置", Icons.Outlined.Settings, Color(0xFF5A6472)),
    AppInfo("weather", "天气", Icons.Outlined.WbSunny, Color(0xFFD9A441)),
    AppInfo("music", "音乐", Icons.Outlined.MusicNote, Color(0xFF8B5CD6)),
    AppInfo("camera", "相机", Icons.Outlined.PhotoCamera, Color(0xFF4A4F57)),
    AppInfo("calculator", "计算器", Icons.Outlined.Calculate, Color(0xFF2F7D6E)),
    AppInfo("notes", "便签", Icons.Outlined.StickyNote2, Color(0xFFC08A2E)),
    AppInfo("files", "文件", Icons.Outlined.FolderOpen, Color(0xFF5B6B8C)),
    AppInfo("store", "应用商场", Icons.Outlined.Storefront, Color(0xFF3D4A5C)),
    AppInfo("widget.clock", "时钟", Icons.Outlined.Schedule, Color(0xFF22262B), isWidget = true),
    AppInfo("widget.quote", "诗句", Icons.Outlined.MenuBook, Color(0xFFA8443E), isWidget = true),
)

fun appInfo(appId: String): AppInfo? = AppCatalog.firstOrNull { it.appId == appId }
