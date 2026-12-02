package dev.ink.moxianji

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/** 内核外壳：桌面 + 按注册表打开模块页面。 */
@Composable
fun App(clockText: String, store: LayoutStore) {
    val settings = remember { AppSettings(store) }
    val desk = remember { DeskState(store) }
    var openApp by remember { mutableStateOf<String?>(null) }
    val baseDensity = LocalDensity.current

    CompositionLocalProvider(
        LocalAppEnv provides AppEnv(settings, desk),
        LocalDensity provides Density(
            density = baseDensity.density,
            fontScale = baseDensity.fontScale * settings.fontScale,
        ),
    ) {
        MaterialTheme(colorScheme = lightColorScheme(background = Color.White)) {
            Box(Modifier.fillMaxSize().background(wallpaperFor(settings.background))) {
                DesktopContent(clockText, desk, settings) { appId -> openApp = appId }
                val module = openApp?.let { ModuleRegistry.byId(it) }
                if (module != null) module.Page { openApp = null }
            }
        }
    }
}
