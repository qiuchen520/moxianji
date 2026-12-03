package dev.ink.moxianji

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.Key
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

/** 微内核：每个应用就是一个模块。加应用 = 写一个模块 + 注册进 ModuleRegistry。 */
interface MoXianModule {
    val id: String
    val name: String
    val icon: ImageVector
    val tint: Color

    @Composable
    fun Page(onBack: () -> Unit)
}

/** 模块能用到的内核服务（设置、桌面）。通过 CompositionLocal 注入，模块之间不互相依赖。 */
data class AppEnv(
    val store: LayoutStore,
    val settings: AppSettings,
    val desk: DeskState,
    val custom: CustomStore,
    val memory: MemoryStore,
    val tavern: TavernStore,
    val chat: dev.ink.moxianji.domain.ChatRepository,
)

val LocalAppEnv = compositionLocalOf<AppEnv> { error("AppEnv 没注入") }

private class Module(
    override val id: String,
    override val name: String,
    override val icon: ImageVector,
    override val tint: Color,
    private val content: @Composable (onBack: () -> Unit) -> Unit,
) : MoXianModule {
    @Composable
    override fun Page(onBack: () -> Unit) {
        content(onBack)
    }
}

/** 还没做的应用：占位页，但注册信息是真的（图标/名字/入口都在）。 */
private fun placeholder(id: String, name: String, icon: ImageVector, tint: Color) =
    Module(id, name, icon, tint) { back ->
        PlaceholderPage(name, back)
    }

private object ChatModule : MoXianModule {
    override val id = "chat"
    override val name = "聊天"
    override val icon = Icons.Outlined.ChatBubbleOutline
    override val tint = Color(0xFF2F63C8)

    @Composable
    override fun Page(onBack: () -> Unit) {
        val env = LocalAppEnv.current
        ChatScreen(env.settings, env.tavern, env.chat, onBack)
    }
}

private object XiaomoModule : MoXianModule {
    override val id = "xiaomo"
    override val name = "小墨"
    override val icon = Icons.Outlined.AutoAwesome
    override val tint = Color(0xFF2A2E34)

    @Composable
    override fun Page(onBack: () -> Unit) {
        val env = LocalAppEnv.current
        ChatScreen(env.settings, env.tavern, env.chat, onBack, initialCharacterId = "xiaomo")
    }
}

private object CharactersModule : MoXianModule {
    override val id = "characters"
    override val name = "角色"
    override val icon = Icons.Outlined.PersonOutline
    override val tint = Color(0xFFD07A28)

    @Composable
    override fun Page(onBack: () -> Unit) {
        TavernScreen(LocalAppEnv.current.tavern, onBack)
    }
}

private object MemoryModule : MoXianModule {
    override val id = "memory"
    override val name = "记忆"
    override val icon = Icons.Outlined.Psychology
    override val tint = Color(0xFF4B5560)

    @Composable
    override fun Page(onBack: () -> Unit) {
        val env = LocalAppEnv.current
        MemoryScreen(env.memory, onBack)
    }
}

private object ApiModule : MoXianModule {
    override val id = "api"
    override val name = "API"
    override val icon = Icons.Outlined.Key
    override val tint = Color(0xFF7A5CC0)

    @Composable
    override fun Page(onBack: () -> Unit) {
        ApiPage(LocalAppEnv.current.settings, onBack)
    }
}

private object SettingsModule : MoXianModule {
    override val id = "settings"
    override val name = "设置"
    override val icon = Icons.Outlined.Settings
    override val tint = Color(0xFF5A6472)

    @Composable
    override fun Page(onBack: () -> Unit) {
        ThemeSettingsPage(LocalAppEnv.current.settings, onBack)
    }
}

private object StoreModule : MoXianModule {
    override val id = "store"
    override val name = "应用商场"
    override val icon = Icons.Outlined.Storefront
    override val tint = Color(0xFF3D4A5C)

    @Composable
    override fun Page(onBack: () -> Unit) {
        StorePage(LocalAppEnv.current.desk, onBack)
    }
}

/** 注册表：桌面上能看到哪些应用，全看这里。 */
object ModuleRegistry {
    val all: List<MoXianModule> = listOf(
        ChatModule,
        XiaomoModule,
        MemoryModule,
        CharactersModule,
        placeholder("gallery", "相册", Icons.Outlined.PhotoLibrary, Color(0xFF6A4CC0)),
        placeholder("diary", "日记", Icons.Outlined.MenuBook, Color(0xFF2C8555)),
        placeholder("weather", "天气", Icons.Outlined.WbSunny, Color(0xFFD9A441)),
        placeholder("music", "音乐", Icons.Outlined.MusicNote, Color(0xFF8B5CD6)),
        placeholder("camera", "相机", Icons.Outlined.PhotoCamera, Color(0xFF4A4F57)),
        placeholder("calculator", "计算器", Icons.Outlined.Calculate, Color(0xFF2F7D6E)),
        placeholder("notes", "便签", Icons.Outlined.StickyNote2, Color(0xFFC08A2E)),
        placeholder("files", "文件", Icons.Outlined.FolderOpen, Color(0xFF5B6B8C)),
        StoreModule,
        ApiModule,
        SettingsModule,
    )

    fun byId(id: String): MoXianModule? = all.firstOrNull { it.id == id }
}
