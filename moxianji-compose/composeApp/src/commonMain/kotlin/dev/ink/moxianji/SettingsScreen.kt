package dev.ink.moxianji

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 设置：入口分类照抄参考二（AI Virtual Phone）的设置页——
 * 接口配置 / 数据与规则 / 外观 / 运行设置 / 关于，一行一个入口，点进去是子页。
 */
private enum class SettingsPage { Hub, ApiHub, Api, Theme, Data, Characters, WorldBook, Presets, Regex, About, Credits }

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val env = LocalAppEnv.current
    var page by remember { mutableStateOf(SettingsPage.Hub) }
    when (page) {
        SettingsPage.Hub -> SettingsHub(env, onBack) { page = it }
        SettingsPage.ApiHub -> ApiHubPage(
            env = env,
            onBack = { page = SettingsPage.Hub },
            onOpenApi = { page = SettingsPage.Api },
        )
        SettingsPage.Api -> ApiPage(env.settings) { page = SettingsPage.ApiHub }
        SettingsPage.Theme -> ThemeSettingsPage(env.settings) { page = SettingsPage.Hub }
        SettingsPage.Data -> DataPage(env) { page = SettingsPage.Hub }
        SettingsPage.Characters -> TavernScreen(env.tavern, { page = SettingsPage.Hub }, 0, true)
        SettingsPage.WorldBook -> TavernScreen(env.tavern, { page = SettingsPage.Hub }, 1, true)
        SettingsPage.Presets -> TavernScreen(env.tavern, { page = SettingsPage.Hub }, 2, true)
        SettingsPage.Regex -> TavernScreen(env.tavern, { page = SettingsPage.Hub }, 3, true)
        SettingsPage.About -> AboutPage(
            onBack = { page = SettingsPage.Hub },
            onOpenCredits = { page = SettingsPage.Credits },
        )
        SettingsPage.Credits -> CreditsPage { page = SettingsPage.About }
    }
}

@Composable
private fun SettingsHub(env: AppEnv, onBack: () -> Unit, onOpen: (SettingsPage) -> Unit) {
    var notice by remember { mutableStateOf<String?>(null) }
    Box(Modifier.fillMaxSize().background(Wallpaper)) {
        Column(Modifier.fillMaxSize()) {
            SmallTopAppBar(
                title = "设置",
                subtitle = "接口 · 数据 · 外观 · 运行",
                color = Color.Transparent,
                defaultWindowInsetsPadding = false,
                navigationIcon = { MxBackButton(onBack) },
            )
            LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    notice?.let { message ->
                        item {
                            Card(Modifier.fillMaxWidth(), cornerRadius = 14.dp, insideMargin = PaddingValues(14.dp)) {
                                MiuixText(
                                    message,
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                                )
                            }
                        }
                    }
                    item { SmallTitle("接口配置") }
                    item {
                        SettingsRow(Icons.Outlined.Key, "接口配置", "大模型接口 / 语音 API / 图像生成 API") {
                            onOpen(SettingsPage.ApiHub)
                        }
                    }
                    item { SmallTitle("数据与规则") }
                    item {
                        SettingsRow(
                            Icons.Outlined.PersonOutline,
                            "角色卡",
                            "${env.tavern.characters.size} 个角色 · 人设 / 开场白 / 世界书绑定",
                        ) { onOpen(SettingsPage.Characters) }
                    }
                    item {
                        SettingsRow(
                            Icons.Outlined.MenuBook,
                            "世界书",
                            "${env.tavern.lorebooks.size} 本 · 关键词触发 / 常驻 / 概率",
                        ) { onOpen(SettingsPage.WorldBook) }
                    }
                    item {
                        SettingsRow(
                            Icons.Outlined.Settings,
                            "预设",
                            "${env.tavern.presets.size} 个 · 采样参数 + 分层提示块",
                        ) { onOpen(SettingsPage.Presets) }
                    }
                    item {
                        SettingsRow(
                            Icons.Outlined.Code,
                            "正则规则",
                            "${env.tavern.regexes.size} 条 · 回复文本替换",
                        ) { onOpen(SettingsPage.Regex) }
                    }
                    item {
                        SettingsRow(
                            Icons.Outlined.FolderOpen,
                            "数据管理",
                            "导入导出角色卡 / 清空聊天记录",
                        ) { onOpen(SettingsPage.Data) }
                    }
                    item { SmallTitle("外观") }
                    item {
                        SettingsRow(
                            Icons.Outlined.WbSunny,
                            "主题与背景",
                            "背景、图标风格、字号、聊天气泡",
                        ) { onOpen(SettingsPage.Theme) }
                    }
                    item { SmallTitle("运行设置") }
                    item {
                        SettingsRow(
                            Icons.Outlined.Psychology,
                            "在线状态（线上 / 线下）",
                            "在线：即时回复；离线推送：需要云端，还没接",
                        ) {
                            notice = "线上/线下：参考二靠云端在你离线时继续生成消息再推送。我们的纯本地版先把在线做好了，" +
                                "离线推送要接自建云函数，还没接。"
                        }
                    }
                    item {
                        SettingsRow(
                            Icons.Outlined.Schedule,
                            "真实时间感知",
                            "让角色知道现在几点、今天几号 —— 还没接",
                        ) { notice = "真实时间感知还没接：要把设备时间注入提示词，下一版补。" }
                    }
                    item {
                        SettingsRow(
                            Icons.Outlined.Settings,
                            "后台保活",
                            "退到后台也保持连接 —— 还没接",
                        ) { notice = "后台保活还没接：纯本地版进后台会断流式请求。" }
                    }
                    item { SmallTitle("关于") }
                    item {
                        SettingsRow(
                            Icons.Outlined.Info,
                            "关于墨线机",
                            "版本 ${MoxianjiVersion.VERSION} · 开源致谢 · 声明",
                        ) { onOpen(SettingsPage.About) }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
        }
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    summary: String,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().cardShadow(RoundedCornerShape(18.dp)),
        cornerRadius = 18.dp,
        insideMargin = PaddingValues(0.dp),
    ) {
        BasicComponent(
            startAction = {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            },
            title = title,
            summary = summary,
            onClick = onClick,
        )
    }
}

/** 数据管理：导入导出 + 危险操作。 */
@Composable
private fun DataPage(env: AppEnv, onBack: () -> Unit) {
    var message by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    val conversationCount = env.tavern.characters.size + env.tavern.groups.size
    Box(Modifier.fillMaxSize().background(Wallpaper)) {
        Column(Modifier.fillMaxSize()) {
            SmallTopAppBar(
                title = "数据管理",
                color = Color.Transparent,
                defaultWindowInsetsPadding = false,
                navigationIcon = { MxBackButton(onBack) },
            )
            LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item { SmallTitle("导入导出") }
                    item {
                        Card(Modifier.fillMaxWidth(), cornerRadius = 16.dp, insideMargin = PaddingValues(0.dp)) {
                            ArrowPreference(
                                title = "导出全部角色卡到剪贴板",
                                summary = "SillyTavern Character Card V2 JSON",
                                onClick = {
                                    val all = env.tavern.characters.joinToString("\n\n") {
                                        CharacterJson.export(it)
                                    }
                                    copyToClipboard(all)
                                    message = "已复制 ${env.tavern.characters.size} 张角色卡 JSON 到剪贴板"
                                },
                            )
                        }
                    }
                    item {
                        Card(Modifier.fillMaxWidth(), cornerRadius = 16.dp, insideMargin = PaddingValues(0.dp)) {
                            ArrowPreference(
                                title = "从剪贴板导入角色卡",
                                summary = "读取剪贴板里的 Character Card V2 JSON",
                                onClick = {
                                    val raw = clipboardText()
                                    val card = CharacterJson.import(raw, "c${env.tavern.characters.size + 1}")
                                    if (card == null) {
                                        message = "剪贴板里没读到有效的角色卡 JSON"
                                    } else {
                                        env.tavern.addCharacter(card)
                                        message = "已导入角色：${card.name}"
                                    }
                                },
                            )
                        }
                    }
                    item { SmallTitle("危险操作") }
                    item {
                        Card(Modifier.fillMaxWidth(), cornerRadius = 16.dp, insideMargin = PaddingValues(0.dp)) {
                            ArrowPreference(
                                title = "清空所有聊天记录",
                                summary = "${conversationCount} 个会话的消息、版本、时间戳全删，角色卡和设定保留",
                                onClick = { confirmClear = true },
                            )
                        }
                    }
                    if (confirmClear) {
                        item {
                            Card(Modifier.fillMaxWidth(), cornerRadius = 16.dp, insideMargin = PaddingValues(14.dp)) {
                                Column {
                                    MiuixText(
                                        "确认清空全部聊天记录？这个操作撤不回来。",
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.error,
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        MxButton("确认清空") {
                                            env.tavern.characters.forEach { env.chat.clear(it.id) }
                                            env.tavern.groups.forEach { env.chat.clear("g:${it.id}") }
                                            confirmClear = false
                                            message = "聊天记录已清空"
                                        }
                                        MxButton("取消", primary = false) { confirmClear = false }
                                    }
                                }
                            }
                        }
                    }
                    message?.let { text ->
                        item {
                            MiuixText(
                                text,
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onBackgroundVariant,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
        }
    }
}

@Composable
private fun ApiHubPage(env: AppEnv, onBack: () -> Unit, onOpenApi: () -> Unit) {
    var notice by remember { mutableStateOf<String?>(null) }
    Box(Modifier.fillMaxSize().background(Wallpaper)) {
        Column(Modifier.fillMaxSize()) {
            SmallTopAppBar(
                title = "接口配置",
                subtitle = "模型 / 语音 / 图像生成",
                color = Color.Transparent,
                defaultWindowInsetsPadding = false,
                navigationIcon = { MxBackButton(onBack) },
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                notice?.let { message ->
                    item {
                        Card(Modifier.fillMaxWidth(), cornerRadius = 14.dp, insideMargin = PaddingValues(14.dp)) {
                            MiuixText(
                                message,
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onBackgroundVariant,
                            )
                        }
                    }
                }
                item { SmallTitle("大模型") }
                item {
                    SettingsRow(Icons.Outlined.Key, "大模型接口", "地址 / 密钥 / 模型 / 拉取模型列表") {
                        onOpenApi()
                    }
                }
                item { SmallTitle("语音与图像") }
                item {
                    SettingsRow(Icons.Outlined.MusicNote, "语音 API", "语音合成 —— 还没接，先占位") {
                        notice = "语音 API 还没接：需要先定一个 TTS 服务商。"
                    }
                }
                item {
                    SettingsRow(Icons.Outlined.PhotoLibrary, "图像生成 API", "生图模型与提示词 —— 还没接，先占位") {
                        notice = "图像生成还没接：参考二支持 AI 生图，我们后面补。"
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun AboutPage(onBack: () -> Unit, onOpenCredits: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Wallpaper)) {
        Column(Modifier.fillMaxSize()) {
            SmallTopAppBar(
                title = "关于墨线机",
                color = Color.Transparent,
                defaultWindowInsetsPadding = false,
                navigationIcon = { MxBackButton(onBack) },
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Card(Modifier.fillMaxWidth(), cornerRadius = 18.dp, insideMargin = PaddingValues(18.dp)) {
                        Column {
                            MiuixText("墨线机", style = MiuixTheme.textStyles.title1)
                            Spacer(Modifier.height(4.dp))
                            MiuixText(
                                "版本 ${MoxianjiVersion.VERSION}（纯原生 Kotlin / Compose Multiplatform）",
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onBackgroundVariant,
                            )
                            Spacer(Modifier.height(10.dp))
                            MiuixText(
                                "酒馆（SillyTavern）的解析逻辑全部在 domain 层，UI 只负责渲染；" +
                                    "除小墨生成的 HTML 小应用外不加载任何网页。",
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onBackgroundVariant,
                            )
                        }
                    }
                }
                item {
                    Card(Modifier.fillMaxWidth(), cornerRadius = 18.dp, insideMargin = PaddingValues(18.dp)) {
                        Column {
                            MiuixText("声明", style = MiuixTheme.textStyles.subtitle)
                            Spacer(Modifier.height(8.dp))
                            MiuixText(
                                "本项目仅用于个人学习与自用，模拟的角色对话内容由你所接入的模型生成；" +
                                    "角色卡、世界书等素材的版权归原作者所有。正式发布前版本号不会到 1.0.0。",
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onBackgroundVariant,
                            )
                        }
                    }
                }
                item {
                    Card(Modifier.fillMaxWidth().cardShadow(RoundedCornerShape(18.dp)), cornerRadius = 18.dp, insideMargin = PaddingValues(0.dp)) {
                        BasicComponent(
                            startAction = {
                                Box(
                                    Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(13.dp))
                                        .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Favorite,
                                        contentDescription = null,
                                        tint = MiuixTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            },
                            title = "开源致谢",
                            summary = "用到的开源库与参考过的项目",
                            onClick = onOpenCredits,
                        )
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

private data class Credit(val name: String, val note: String)

@Composable
private fun CreditsPage(onBack: () -> Unit) {
    val deps = listOf(
        Credit("Kotlin", "编程语言 · Apache-2.0"),
        Credit("Compose Multiplatform", "跨平台 UI · Apache-2.0"),
        Credit("Miuix", "MIUI 风格组件库 · Apache-2.0"),
        Credit("liquid-glass", "毛玻璃表面与降级 · Apache-2.0"),
        Credit("Kotlin Coroutines", "协程与 Flow · Apache-2.0"),
        Credit("AndroidX / Jetpack", "Android 基础库 · Apache-2.0"),
        Credit("Material Icons", "图标 · Apache-2.0"),
    )
    val refs = listOf(
        Credit("Chirp", "MIT License · 聊天气泡形状、配色与排版 token、聊天页组件移植自它"),
        Credit("AI Virtual Phone", "功能组织与入口分类参考"),
        Credit("SullyOS·糯米机", "配色与页面结构参考"),
        Credit("酒馆格式规范", "角色卡 V2 / 世界书 / 预设 / 正则按公开格式文档自行用 Kotlin 重写，未复用其代码"),
    )
    Box(Modifier.fillMaxSize().background(Wallpaper)) {
        Column(Modifier.fillMaxSize()) {
            SmallTopAppBar(
                title = "开源致谢",
                color = Color.Transparent,
                defaultWindowInsetsPadding = false,
                navigationIcon = { MxBackButton(onBack) },
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item { SmallTitle("开源依赖") }
                item {
                    Card(Modifier.fillMaxWidth(), cornerRadius = 18.dp, insideMargin = PaddingValues(0.dp)) {
                        deps.forEach { credit ->
                            BasicComponent(
                                title = credit.name,
                                summary = credit.note,
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            )
                        }
                    }
                }
                item { SmallTitle("参考与致敬") }
                item {
                    Card(Modifier.fillMaxWidth(), cornerRadius = 18.dp, insideMargin = PaddingValues(0.dp)) {
                        refs.forEach { credit ->
                            BasicComponent(
                                title = credit.name,
                                summary = credit.note,
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            )
                        }
                    }
                }
                item { SmallTitle("特别感谢") }
                item {
                    Card(Modifier.fillMaxWidth(), cornerRadius = 18.dp, insideMargin = PaddingValues(0.dp)) {
                        BasicComponent(
                            title = "小墨",
                            summary = "本机助手：造组件、造小应用、陪聊",
                            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        )
                        BasicComponent(
                            title = "你",
                            summary = "真机测试、逐条反馈，把这个东西一点点骂成形",
                            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

/** 版本号：和 build.gradle.kts 的 versionName 保持一致。 */
object MoxianjiVersion {
    const val VERSION = "0.29.0"
}
