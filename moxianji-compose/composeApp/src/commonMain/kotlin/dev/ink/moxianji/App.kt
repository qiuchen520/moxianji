package dev.ink.moxianji

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.ink.moxianji.account.AccountFlow
import dev.ink.moxianji.account.AccountStore
import dev.ink.moxianji.designsystem.ChirpTheme
import io.github.nadeemiqbal.liquidglass.liquidGlassSource
import io.github.nadeemiqbal.liquidglass.rememberLiquidGlassState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/** 内核外壳：桌面 + 按注册表打开模块页面。 */
@Composable
fun App(clockText: String, store: LayoutStore) {
    val settings = remember { AppSettings(store) }
    val desk = remember { DeskState(store) }
    val custom = remember { CustomStore(store) }
    val memory = remember { MemoryStore(store) }
    val tavern = remember { TavernStore(store) }
    val chat = remember {
        dev.ink.moxianji.domain.ChatRepository(
            dev.ink.moxianji.domain.KeyValueChatPersistence(store),
        )
    }
    var openApp by remember { mutableStateOf<String?>(null) }
    // 首次启动的账号引导（照 Chirp 的登录/注册流程，纯本地，可跳过）
    val account = remember { AccountStore(store) }
    var needOnboarding by remember { mutableStateOf(!account.onboarded) }
    val baseDensity = LocalDensity.current
    // 毛玻璃：由 liquid-glass 自动选档（API 31+ 真模糊，低版本降级成着色+描边）
    val glass = rememberLiquidGlassState()

    CompositionLocalProvider(
        LocalAppEnv provides AppEnv(store, settings, desk, custom, memory, tavern, chat),
        LocalDensity provides Density(
            density = baseDensity.density,
            fontScale = baseDensity.fontScale * settings.fontScale,
        ),
    ) {
        // Chirp（参考五）的 Material3 主题在外层：聊天页用它，Miuix 组件在里层继续用
        ChirpTheme {
            MoxTheme {
            CompositionLocalProvider(LocalGlass provides glass) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(wallpaperFor(settings.background))
                    .liquidGlassSource(glass),
            ) {
                if (needOnboarding) {
                    AccountFlow { needOnboarding = false }
                } else if (openApp == null) {
                    DesktopContent(clockText, desk, settings, custom) { appId -> openApp = appId }
                } else {
                    val htmlApp = openApp?.let { id ->
                        if (id.startsWith("html.")) {
                            custom.apps.firstOrNull { "html.${it.id}" == id }
                        } else {
                            null
                        }
                    }
                    val module = openApp?.let { ModuleRegistry.byId(it) }
                    val close = { openApp = null }
                    Box(
                        Modifier.fillMaxSize().pointerInput(openApp) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                if (down.position.x > 48.dp.toPx()) return@awaitEachGesture
                                var dx = 0f
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    dx += change.position.x - change.previousPosition.x
                                    if (!change.pressed) break
                                }
                                if (dx > 90.dp.toPx()) close()
                            }
                        },
                    ) {
                        when {
                            htmlApp != null -> HtmlAppPage(htmlApp, close)
                            module != null -> module.Page(close)
                            else -> Unit
                        }
                    }
                }
            }
            }
            }
        }
    }
}
