package dev.ink.moxianji

import androidx.compose.foundation.background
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
private enum class SettingsPage { Hub, Api, Theme, Data, Characters, WorldBook, Presets, Regex, About }

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val env = LocalAppEnv.current
    var page by remember { mutableStateOf(SettingsPage.Hub) }
    when (page) {
        SettingsPage.Hub -> SettingsHub(env, onBack) { page = it }
        SettingsPage.Api -> ApiPage(env.settings) { page = SettingsPage.Hub }
        SettingsPage.Theme -> ThemeSettingsPage(env.settings) { page = SettingsPage.Hub }
        SettingsPage.Data -> DataPage(env) { page = SettingsPage.Hub }
        SettingsPage.Characters -> TavernScreen(env.tavern, { page = SettingsPage.Hub }, 0, true)
        SettingsPage.WorldBook -> TavernScreen(env.tavern, { page = SettingsPage.Hub }, 1, true)
        SettingsPage.Presets -> TavernScreen(env.tavern, { page = SettingsPage.Hub }, 2, true)
        SettingsPage.Regex -> TavernScreen(env.tavern, { page = SettingsPage.Hub }, 3, true)
        SettingsPage.About -> AboutPage { page = SettingsPage.Hub }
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
                navigationIcon = { TextButton(text = "返回", onClick = onBack) },
            )
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    modifier = Modifier.widthIn(max = 760.dp).fillMaxHeight(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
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
                        SettingsRow(Icons.Outlined.Key, "大模型接口", "地址 / 密钥 / 模型 / 拉取模型列表") {
                            onOpen(SettingsPage.Api)
                        }
                    }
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
                            "关于与声明",
                            "墨线机 ${MoxianjiVersion.VERSION} · 纯原生 Kotlin / Compose",
                        ) { onOpen(SettingsPage.About) }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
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
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
        insideMargin = PaddingValues(0.dp),
    ) {
        BasicComponent(
            startAction = {
                Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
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
                navigationIcon = { TextButton(text = "返回", onClick = onBack) },
            )
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    modifier = Modifier.widthIn(max = 760.dp).fillMaxHeight(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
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
}

@Composable
private fun AboutPage(onBack: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Wallpaper)) {
        Column(Modifier.fillMaxSize()) {
            SmallTopAppBar(
                title = "关于与声明",
                color = Color.Transparent,
                defaultWindowInsetsPadding = false,
                navigationIcon = { TextButton(text = "返回", onClick = onBack) },
            )
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    modifier = Modifier.widthIn(max = 760.dp).fillMaxHeight(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        Card(Modifier.fillMaxWidth(), cornerRadius = 16.dp, insideMargin = PaddingValues(18.dp)) {
                            Column {
                                MiuixText("墨线机", style = MiuixTheme.textStyles.subtitle)
                                Spacer(Modifier.height(4.dp))
                                MiuixText(
                                    "版本 ${MoxianjiVersion.VERSION}（纯原生 Kotlin / Compose Multiplatform）",
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                                )
                                Spacer(Modifier.height(10.dp))
                                MiuixText(
                                    "界面按 Miuix（MIUI 风）实现；酒馆（SillyTavern）的解析逻辑全部在 domain 层，" +
                                        "UI 只负责渲染。除小墨生成的 HTML 小应用外不加载任何网页。",
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 版本号：和 build.gradle.kts 的 versionName 保持一致。 */
object MoxianjiVersion {
    const val VERSION = "0.12.0"
}
