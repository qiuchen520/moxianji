package dev.ink.moxianji

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

/** 桌面上能摆的东西：模块（应用）+ 组件。 */
data class AppInfo(
    val appId: String,
    val name: String,
    val icon: ImageVector,
    val tint: Color,
    val isWidget: Boolean = false,
)

val AppCatalog: List<AppInfo> =
    ModuleRegistry.all.map { AppInfo(it.id, it.name, it.icon, it.tint) } + listOf(
        AppInfo("widget.clock", "时钟", Icons.Outlined.Schedule, Color(0xFF22262B), isWidget = true),
        AppInfo("widget.quote", "诗句", Icons.Outlined.MenuBook, Color(0xFFA8443E), isWidget = true),
    )

fun appInfo(appId: String): AppInfo? =
    AppCatalog.firstOrNull { it.appId == appId } ?: customLookup?.invoke(appId)

fun iconForWidget(kind: String): ImageVector = when (kind) {
    "quote" -> Icons.Outlined.FormatQuote
    else -> Icons.Outlined.StickyNote2
}

fun iconForApp(): ImageVector = Icons.Outlined.Code
