package dev.ink.moxianji
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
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
import dev.ink.moxianji.designsystem.MoxMaterialTheme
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
    // 模块删掉/改名后，桌面上会留下看不见的幽灵图标，这里清一次
    remember(desk, custom) { desk.sanitize() }
    val memory = remember { MemoryStore(store) }
    val tavern = remember { TavernStore(store) }
    val guard = remember { GuardStore(store) }
    val skills = remember { SkillStore(store) }
    val mcp = remember { McpStore(store) }
    val chat = remember {
        dev.ink.moxianji.domain.ChatRepository(
            dev.ink.moxianji.domain.KeyValueChatPersistence(store),
        )
    }
    var openApp by remember { mutableStateOf<String?>(null) }
    var showSplash by remember { mutableStateOf(true) }
    // 单划：回桌面；紧接着再划一次：退出应用（进系统桌面）
    var lastSwipeBack by remember { mutableStateOf(0L) }
    var lastBackAt by remember { mutableStateOf(0L) }
        val account = remember { AccountStore(store) }
    var needOnboarding by remember { mutableStateOf(!account.authPassed) }
    val sponsor = remember { SponsorStore(store) }
    val baseDensity = LocalDensity.current
    // 毛玻璃：由 liquid-glass 自动选档（API 31+ 真模糊，低版本降级成着色+描边）
    val glass = rememberLiquidGlassState()

    // 系统返回手势：在应用页 → 回桌面；在桌面连按两次（2 秒内）→ 退出应用
    SystemBackHandler(enabled = !needOnboarding) {
        val now = nowMillis()
        if (openApp != null) {
            openApp = null
            lastBackAt = 0L
        } else if (now - lastBackAt <= 2000) {
            closeApp()
        } else {
            lastBackAt = now
        }
    }

    CompositionLocalProvider(
        LocalAppEnv provides AppEnv(store, settings, desk, custom, memory, tavern, chat, guard, skills, mcp),
        LocalDensity provides Density(
            density = baseDensity.density,
            fontScale = baseDensity.fontScale * settings.fontScale,
        ),
    ) {
                MoxMaterialTheme {
            MoxTheme {
            CompositionLocalProvider(LocalGlass provides glass) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(wallpaperFor(settings.background))
                    .liquidGlassSource(glass)
                    .imePadding()
                    // 左缘右滑：单划回桌面，1.8 秒内再划一次直接退出应用。
                    // 用 Initial 阶段观察，不抢子组件的手势。
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val down = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                    .changes.firstOrNull { it.pressed } ?: continue
                                if (down.position.x > 48.dp.toPx()) continue
                                var dx = 0f
                                while (true) {
                                    val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    dx = change.position.x - down.position.x
                                    if (!change.pressed) break
                                }
                                if (dx < 90.dp.toPx()) continue
                                val now = nowMillis()
                                if (openApp != null) {
                                    lastSwipeBack = now
                                    openApp = null
                                } else if (now - lastSwipeBack < 1800) {
                                    closeApp()
                                }
                            }
                        }
                    },
            ) {
                val wallpaper = settings.wallpaperImage
                if (wallpaper.isNotBlank()) {
                    dev.ink.moxianji.LocalImage(wallpaper, Modifier.fillMaxSize())
                }
                if (showSplash) {
                    InkSplash { showSplash = false }
                } else if (needOnboarding) {
                    AccountFlow {
                        account.authPassed = true
                        needOnboarding = false
                    }
                } else if (!sponsor.seen) {
                    SponsorScreen(sponsor) { sponsor.seen = true }
                } else if (openApp == null) {
                    DesktopContent(clockText, desk, settings, custom) { appId -> openApp = appId }
                    // 固定位置的「退出应用」三角：不随页面移动，样式全局统一
                    Box(
                        Modifier
                            .align(androidx.compose.ui.Alignment.TopStart)
                            .padding(10.dp)
                            .size(40.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(Color(0xCCFFFFFF))
                            .clickable { closeApp() },
                        contentAlignment = androidx.compose.ui.Alignment.Center,
                    ) {
                        Icon(
                            androidx.compose.material.icons.Icons.Outlined.ChevronLeft,
                            contentDescription = "退出应用",
                            tint = Color(0xFF16181C),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                } else {
                    val htmlApp = openApp?.let { id ->
                        if (id.startsWith("html.")) {
                            custom.apps.firstOrNull { "html.${it.id}" == id }
                        } else {
                            null
                        }
                    }
                    val module = openApp?.let { ModuleRegistry.byId(it) }
                    val close = {
                        lastSwipeBack = nowMillis()
                        openApp = null
                    }
                    Box(Modifier.fillMaxSize()) {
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
