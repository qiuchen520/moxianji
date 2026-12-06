package dev.ink.moxianji
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Text
import dev.ink.moxianji.designsystem.MoxAccentSoft

import dev.ink.moxianji.account.AccountStore
import dev.ink.moxianji.account.ProfileScreen
import dev.ink.moxianji.designsystem.MoxAccent
import dev.ink.moxianji.designsystem.MoxAvatar
import dev.ink.moxianji.designsystem.MoxBar
import dev.ink.moxianji.designsystem.MoxChip
import dev.ink.moxianji.designsystem.MoxBg
import dev.ink.moxianji.designsystem.MoxGroup
import dev.ink.moxianji.designsystem.MoxPrimaryButton
import dev.ink.moxianji.designsystem.MoxField
import dev.ink.moxianji.designsystem.MoxHairline
import dev.ink.moxianji.designsystem.MoxInk
import dev.ink.moxianji.designsystem.MoxSub
import dev.ink.moxianji.designsystem.MoxNavRow
import dev.ink.moxianji.designsystem.MoxNotice
import dev.ink.moxianji.designsystem.MoxSection

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Star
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
import androidx.compose.runtime.LaunchedEffect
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
 * 设置：入口分类——
 * 接口配置 / 数据与规则 / 外观 / 运行设置 / 关于，一行一个入口，点进去是子页。
 */
private enum class SettingsPage { Hub, Profile, ApiHub, Api, Models, Theme, Data, Characters, WorldBook, Presets, Regex, Memory, Personas, Notice, KeepAlive, Guard, Skills, Mcp, Sponsor, About, Credits }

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
        SettingsPage.Models -> ModelPickerPage(env.settings) { page = SettingsPage.ApiHub }
        SettingsPage.Theme -> ThemeSettingsPage(env.settings) { page = SettingsPage.Hub }
        SettingsPage.Data -> DataPage(env) { page = SettingsPage.Hub }
        SettingsPage.Characters -> TavernScreen(env.tavern, { page = SettingsPage.Hub }, 0, true)
        SettingsPage.WorldBook -> TavernScreen(env.tavern, { page = SettingsPage.Hub }, 1, true)
        SettingsPage.Presets -> TavernScreen(env.tavern, { page = SettingsPage.Hub }, 2, true)
        SettingsPage.Regex -> TavernScreen(env.tavern, { page = SettingsPage.Hub }, 3, true)
        SettingsPage.Memory -> MemoryScreen(env.memory) { page = SettingsPage.Hub }
        SettingsPage.Personas -> PersonasPage(env.tavern) { page = SettingsPage.Hub }
        SettingsPage.Profile -> ProfileScreen(onBack = { page = SettingsPage.Hub })
        SettingsPage.Notice -> NoticePage { page = SettingsPage.Hub }
        SettingsPage.KeepAlive -> KeepAlivePage { page = SettingsPage.Hub }
        SettingsPage.Guard -> GuardPage(env.guard) { page = SettingsPage.Hub }
        SettingsPage.Skills -> SkillsScreen(env.skills) { page = SettingsPage.Hub }
        SettingsPage.Mcp -> McpScreen(env.mcp) { page = SettingsPage.Hub }
        SettingsPage.Sponsor -> SponsorScreen(remember { SponsorStore(env.store) }) { page = SettingsPage.Hub }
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
    val account = remember { AccountStore(env.store) }
    Column(Modifier.fillMaxSize().background(MoxBg)) {
        MoxBar("设置", "账号 · 接口 · 角色设定 · 聊天 · 数据", onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            notice?.let { message -> item { MoxNotice(message) } }

            item { MoxSection("账号") }
            item {
                MoxGroup {
                    val proDays = run {
                        val until = account.proUntil
                        if (until <= nowMillis()) 0L else (until - nowMillis()) / (24 * 60 * 60 * 1000)
                    }
                    MoxNavRow(
                        Icons.Outlined.Star,
                        "Pro 剩余时长",
                        if (proDays > 0) "还剩 $proDays 天" else "暂无 · 赞赏或兑换卡密获得",
                        Color(0xFFE0A24E),
                    ) { onOpen(SettingsPage.Sponsor) }
                    MoxNavRow(
                        Icons.Outlined.PersonOutline,
                        "个人资料",
                        account.nickname.ifBlank { "昵称 / 头像 / 统计" },
                        MoxAccent,
                    ) { onOpen(SettingsPage.Profile) }

                }
            }

            item { MoxSection("模型接口") }
            item {
                MoxGroup {
                    MoxNavRow(
                        Icons.Outlined.Key,
                        "模型与接口",
                        "当前：${env.settings.model.ifBlank { "还没选" }} · 地址 / 密钥 / 测连通 / 选模型",
                        MoxAccent,
                        showDivider = false,
                    ) { onOpen(SettingsPage.Api) }
                }
            }

            item { MoxSection("角色与设定") }
            item {
                MoxGroup {
                    MoxNavRow(
                        Icons.Outlined.MenuBook,
                        "酒馆设定",
                        "角色 ${env.tavern.characters.size} · 世界书 ${env.tavern.lorebooks.size} · 预设 ${env.tavern.presets.size} · 正则 ${env.tavern.regexes.size}",
                        Color(0xFF2F6BFF),
                    ) { onOpen(SettingsPage.Characters) }
                    MoxNavRow(
                        Icons.Outlined.PersonOutline,
                        "我的角色皮",
                        "当前：${env.tavern.currentPersona().name} · 可建多个身份分别去聊",
                        Color(0xFFE07A8B),
                    ) { onOpen(SettingsPage.Personas) }
                    MoxNavRow(Icons.Outlined.Psychology, "记忆", "${env.memory.items.size} 条 · 候选箱 / 记忆库", Color(0xFF4FB6A8)) {
                        onOpen(SettingsPage.Memory)
                    }
                    MoxNavRow(Icons.Outlined.Extension, "MCP 服务器", "${env.mcp.all().size} 台 · 接第三方工具", Color(0xFF4FB6A8)) {
                        onOpen(SettingsPage.Mcp)
                    }
                    MoxNavRow(Icons.Outlined.AutoAwesome, "技能", "${env.skills.all().count { it.enabled }} 个启用 · 粘贴 SKILL.md 就能加", Color(0xFF9B7BE0), showDivider = false) {
                        onOpen(SettingsPage.Skills)
                    }
                }
            }

            item { MoxSection("聊天") }
            item {
                MoxGroup {
                    MoxNavRow(Icons.Outlined.WbSunny, "外观与背景", "全App背景、图标风格、字号、聊天节奏", Color(0xFFE07A8B)) {
                        onOpen(SettingsPage.Theme)
                    }
                    MoxNavRow(
                        Icons.Outlined.Settings,
                        "后台保护与自启动",
                        "前台服务常驻 · 开机拉起 · 电池白名单",
                        Color(0xFF9B7BE0),
                    ) { onOpen(SettingsPage.KeepAlive) }
                    MoxNavRow(
                        Icons.Outlined.Lock,
                        "守护与权限",
                        "让角色能禁掉应用、抓你现行 · 通知/无障碍/悬浮窗授权",
                        Color(0xFFD9534F),
                        showDivider = false,
                    ) { onOpen(SettingsPage.Guard) }
                }
            }

            item { MoxSection("数据") }
            item {
                MoxGroup {
                    MoxNavRow(Icons.Outlined.FolderOpen, "数据管理", "导入导出角色卡 / 清空聊天记录", Color(0xFF7FA65A), showDivider = false) {
                        onOpen(SettingsPage.Data)
                    }
                }
            }

            item { MoxSection("关于") }
            item {
                MoxGroup {
                    MoxNavRow(Icons.Outlined.Campaign, "公告与更新", "官网 moxian.cloudzyro.app · 最新版本", Color(0xFF5B8DEF)) {
                        onOpen(SettingsPage.Notice)
                    }
                    MoxNavRow(Icons.Outlined.Favorite, "赞赏与卡密", "公测免费 · 赞赏以后按两倍时长返还", Color(0xFFE0A24E)) {
                        onOpen(SettingsPage.Sponsor)
                    }
                    MoxNavRow(Icons.Outlined.Favorite, "关于墨线机", "版本 ${MoxianjiVersion.VERSION} · 声明 · 致谢", Color(0xFF8A9099), showDivider = false) {
                        onOpen(SettingsPage.About)
                    }
                }
            }
            item { Spacer(Modifier.height(28.dp)) }
        }
    }
}

/** 单行入口：白卡 + 图标块（子页面继续用）。 */
@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    summary: String,
    onClick: () -> Unit,
) {
    MoxGroup {
        MoxNavRow(icon, title, summary, MoxAccent, showDivider = false, onClick = onClick)
    }
}

/** 数据管理：导入导出 + 危险操作。 */
@Composable
private fun DataPage(env: AppEnv, onBack: () -> Unit) {
    var message by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    var confirmRestore by remember { mutableStateOf(false) }
    val conversationCount = env.tavern.characters.size + env.tavern.groups.size
    Box(Modifier.fillMaxSize().background(MoxBg)) {
        Column(Modifier.fillMaxSize()) {
            MoxBar("数据管理", onBack = onBack)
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
                    item { SmallTitle("换机迁移") }
                    item {
                        Card(Modifier.fillMaxWidth(), cornerRadius = 16.dp, insideMargin = PaddingValues(0.dp)) {
                            ArrowPreference(
                                title = "备份全部数据到剪贴板",
                                summary = "设置/角色/世界书/聊天记录/收藏/守护规则，一整段文本",
                                onClick = {
                                    val payload = Backup.export(env.store)
                                    copyToClipboard(payload)
                                    message = "备份已复制（${payload.length} 个字符）。发到新手机后，在那边点「从剪贴板恢复」。"
                                },
                            )
                        }
                    }
                    item {
                        Card(Modifier.fillMaxWidth(), cornerRadius = 16.dp, insideMargin = PaddingValues(0.dp)) {
                            ArrowPreference(
                                title = if (confirmRestore) "再点一次：确认覆盖当前数据" else "从剪贴板恢复备份",
                                summary = "会用备份里的内容覆盖现有数据，重启后生效",
                                onClick = {
                                    if (!confirmRestore) {
                                        confirmRestore = true
                                    } else {
                                        confirmRestore = false
                                        val raw = clipboardText()
                                        val (count, error) = Backup.restore(env.store, raw)
                                        message = if (error != null) error else "已恢复 $count 条，重启应用后生效。"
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
    Box(Modifier.fillMaxSize().background(MoxBg)) {
        Column(Modifier.fillMaxSize()) {
            MoxBar("接口配置", "模型 / 语音 / 图像生成", onBack)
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
                        notice = "图像生成还没接：后面补。"
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun ModelPickerPage(settings: AppSettings, onBack: () -> Unit) {
    val cached = remember(settings.models) { settings.models.split(",").filter { it.isNotBlank() } }
    var manual by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(MoxBg)) {
        MoxBar("模型", "选一个全局默认模型；每个角色也能单独指定", onBack)
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item { MoxSection("当前使用") }
            item {
                MoxGroup {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(settings.model.ifBlank { "还没选" }, fontSize = 15.sp, color = MoxInk, modifier = Modifier.weight(1f))
                        Text("全局默认", fontSize = 12.sp, color = MoxSub)
                    }
                }
            }
            item { MoxSection("可用模型") }
            if (cached.isEmpty()) {
                item { MoxNotice("还没拉过模型列表：去「大模型接口」点一次「拉取模型列表」。") }
            } else {
                item {
                    MoxGroup {
                        cached.forEachIndexed { index, id ->
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    settings.model = id
                                    settings.saveApi()
                                }.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(id, fontSize = 15.sp, color = MoxInk, modifier = Modifier.weight(1f))
                                if (settings.model == id) Text("使用中", fontSize = 12.sp, color = MoxAccent)
                            }
                            if (index != cached.lastIndex) {
                                Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(1.dp).background(MoxHairline))
                            }
                        }
                    }
                }
            }
            item { MoxSection("手动填写") }
            item {
                MoxGroup {
                    MoxField("模型名", manual, { manual = it }, placeholder = "比如 deepseek-chat")
                }
            }
            item {
                MoxPrimaryButton("用这个模型") {
                    if (manual.isNotBlank()) {
                        settings.model = manual.trim()
                        settings.saveApi()
                        manual = ""
                    }
                }
            }
            item { Spacer(Modifier.height(28.dp)) }
        }
    }
}

@Composable
private fun PersonasPage(tavern: TavernStore, onBack: () -> Unit) {
    var editing by remember { mutableStateOf<Persona?>(null) }
    var adding by remember { mutableStateOf(false) }
    var draftName by remember { mutableStateOf("") }
    var draftDesc by remember { mutableStateOf("") }
    var draftAvatar by remember { mutableStateOf("") }
    val pickAvatar = rememberImagePicker { bytes ->
        val path = saveImageBytes(bytes)
        if (path.isNotBlank()) draftAvatar = path
    }
    fun startAdd() {
        editing = null
        adding = true
        draftName = ""
        draftDesc = ""
        draftAvatar = ""
    }
    Column(Modifier.fillMaxSize().background(MoxBg)) {
        MoxBar("我的角色皮", "换一个身份去和角色聊；每个皮有自己的名字和设定", onBack)
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item {
                MoxGroup {
                    tavern.personas.forEachIndexed { index, persona ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                tavern.setPersona(persona.id)
                            }.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MoxAvatar(persona.avatarImage, persona.name, MoxAccent, 40.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(persona.name, fontSize = 15.sp, color = MoxInk)
                                Text(
                                    persona.desc.ifBlank { "没有设定" },
                                    fontSize = 12.sp,
                                    color = MoxSub,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (tavern.currentPersonaId == persona.id) {
                                Text("使用中", fontSize = 12.sp, color = MoxAccent)
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "编辑",
                                fontSize = 12.sp,
                                color = MoxSub,
                                modifier = Modifier.clickable {
                                    editing = persona
                                    adding = true
                                    draftName = persona.name
                                    draftDesc = persona.desc
                                    draftAvatar = persona.avatarImage
                                }.padding(6.dp),
                            )
                        }
                        if (index != tavern.personas.lastIndex) {
                            Box(Modifier.fillMaxWidth().padding(start = 66.dp).height(1.dp).background(MoxHairline))
                        }
                    }
                }
            }
            item {
                Spacer(Modifier.height(8.dp))
                MoxPrimaryButton("＋ 新建一个角色皮") { startAdd() }
            }
            if (adding) {
                item { MoxSection(if (editing == null) "新建角色皮" else "编辑角色皮") }
                item {
                    MoxGroup {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            MoxAvatar(draftAvatar, draftName, MoxAccent, 56.dp)
                            Spacer(Modifier.width(12.dp))
                            MoxChip("换头像", selected = false) { pickAvatar() }
                        }
                        MoxField("名字", draftName, { draftName = it }, placeholder = "比如：小镇学徒")
                        MoxField(
                            "设定（会写进提示词）",
                            draftDesc,
                            { draftDesc = it },
                            placeholder = "年龄、身份、说话风格、和对方的关系",
                            multiline = true,
                        )
                    }
                }
                item {
                    MoxPrimaryButton("保存") {
                        val name = draftName.trim()
                        if (name.isNotBlank()) {
                            if (editing == null) {
                                val created = tavern.addPersona(name, draftDesc.trim(), draftAvatar)
                                tavern.setPersona(created.id)
                            } else {
                                tavern.updatePersona(
                                    editing!!.copy(name = name, desc = draftDesc.trim(), avatarImage = draftAvatar),
                                )
                            }
                            adding = false
                            editing = null
                        }
                    }
                }
                if (editing != null) {
                    item {
                        MoxChip("删除这个角色皮") {
                            tavern.removePersona(editing!!.id)
                            editing = null
                            adding = false
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(28.dp)) }
        }
    }
}

@Composable
private fun KeepAlivePage(onBack: () -> Unit) {
    val settings = LocalAppEnv.current.settings
    var enabled by remember { mutableStateOf(settings.keepAlive) }
    Column(Modifier.fillMaxSize().background(MoxBg)) {
        MoxBar("后台保护与自启动", "切后台不被清 · 开机自动拉起", onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item { MoxSection("后台保护") }
            item {
                MoxGroup {
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            if (!keepAliveSupported()) return@clickable
                            enabled = !enabled
                            settings.keepAlive = enabled
                            settings.saveKeepAlive()
                            setKeepAliveEnabled(enabled)
                        }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("开着就别让系统杀", fontSize = 15.sp, color = MoxInk)
                            Text(
                                if (!keepAliveSupported()) "这个平台不支持常驻后台" else "前台服务 + 一条静音通知，不联网、不轮询",
                                fontSize = 12.sp,
                                color = MoxSub,
                            )
                        }
                        Text(
                            if (enabled) "已开" else "关闭",
                            fontSize = 13.sp,
                            color = if (enabled) MoxAccent else MoxSub,
                        )
                    }
                }
            }
            item { MoxSection("自启动") }
            item {
                MoxGroup {
                    MoxNavRow(
                        Icons.Outlined.Settings,
                        "允许开机自启",
                        "部分手机要在这里放行：打开应用设置，找「自启动 / 后台运行」并允许",
                        MoxAccent,
                    ) { openAppSettings() }
                    MoxNavRow(
                        Icons.Outlined.Info,
                        "电池优化白名单",
                        "把墨线机排除在省电优化外，后台更稳",
                        Color(0xFF4FB6A8),
                        showDivider = false,
                    ) { requestBatteryWhitelist() }
                }
            }
            item { MoxSection("说明") }
            item {
                MoxGroup {
                    Text(
                        "开着后台保护时，切到后台、锁屏都不会断掉正在生成的回复；" +
                            "代价是通知栏常驻一条「墨线机在后台待命」，系统设置里可以随时关掉。" +
                            "国产 ROM 还需要在系统设置里允许自启动，否则开机会被拦。",
                        fontSize = 13.sp,
                        color = MoxSub,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            item { Spacer(Modifier.height(28.dp)) }
        }
    }
}

@Composable
private fun NoticePage(onBack: () -> Unit) {
    var notice by remember { mutableStateOf<Notice?>(null) }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        notice = fetchNotice()
        loading = false
    }
    Column(Modifier.fillMaxSize().background(MoxBg)) {
        MoxBar("公告与更新", "官网 moxian.cloudzyro.app", onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item { MoxSection("版本") }
            item {
                MoxGroup {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("当前版本", fontSize = 15.sp, color = MoxInk, modifier = Modifier.weight(1f))
                        Text(MoxianjiVersion.VERSION, fontSize = 13.sp, color = MoxSub)
                    }
                    Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(1.dp).background(MoxHairline))
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("官网最新", fontSize = 15.sp, color = MoxInk, modifier = Modifier.weight(1f))
                        Text(
                            when {
                                loading -> "读取中…"
                                notice == null -> "读不到"
                                notice!!.latest.isBlank() -> "未知"
                                notice!!.latest == MoxianjiVersion.VERSION -> "已是最新"
                                else -> "${notice!!.latest} · 可更新"
                            },
                            fontSize = 13.sp,
                            color = if (notice?.latest?.isNotBlank() == true && notice!!.latest != MoxianjiVersion.VERSION) MoxAccent else MoxSub,
                        )
                    }
                }
            }
            item { MoxSection("最新公告") }
            item {
                MoxGroup {
                    Text(
                        when {
                            loading -> "正在读公告…"
                            notice == null -> "暂时读不到公告，检查一下网络再来。"
                            notice!!.text.isBlank() -> "官网还没发公告。"
                            else -> notice!!.text
                        },
                        fontSize = 14.sp,
                        color = MoxInk,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            item { Spacer(Modifier.height(28.dp)) }
        }
    }
}

@Composable
private fun AboutPage(onBack: () -> Unit, onOpenCredits: () -> Unit) {
    Column(Modifier.fillMaxSize().background(MoxBg)) {
        MoxBar("关于墨线机", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item {
                MoxGroup {
                    Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(MoxAccentSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("墨", fontSize = 26.sp, fontWeight = FontWeight.SemiBold, color = MoxAccent)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text("墨线机", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = MoxInk)
                            Spacer(Modifier.height(2.dp))
                            Text("版本 ${MoxianjiVersion.VERSION} · 纯原生 Kotlin / Compose", fontSize = 12.sp, color = MoxSub)
                        }
                    }
                }
            }
            item { MoxSection("它是什么") }
            item {
                MoxGroup {
                    Text(
                        "酒馆（SillyTavern）的解析逻辑全部在 domain 层，UI 只负责渲染；" +
                            "除小墨生成的 HTML 小应用外，不加载任何网页。",
                        fontSize = 14.sp,
                        color = MoxInk,
                        modifier = Modifier.padding(18.dp),
                    )
                }
            }
            item { MoxSection("声明") }
            item {
                MoxGroup {
                    Text(
                        "本项目仅用于个人学习与自用；角色对话内容由你接入的模型生成，" +
                            "角色卡、世界书等素材版权归原作者所有。正式发布前版本号不会到 1.0.0。",
                        fontSize = 14.sp,
                        color = MoxInk,
                        modifier = Modifier.padding(18.dp),
                    )
                }
            }
            item { MoxSection("更多") }
            item {
                MoxGroup {
                    MoxNavRow(
                        Icons.Outlined.Favorite,
                        "开源致谢",
                        "用到的开源库与特别感谢",
                        Color(0xFFE07A8B),
                        showDivider = false,
                    ) { onOpenCredits() }
                }
            }
            item { Spacer(Modifier.height(28.dp)) }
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
    Column(Modifier.fillMaxSize().background(MoxBg)) {
        MoxBar("开源致谢", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item { MoxSection("开源依赖") }
            item {
                MoxGroup {
                    deps.forEachIndexed { index, credit ->
                        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Text(credit.name, fontSize = 15.sp, color = MoxInk)
                            Text(credit.note, fontSize = 12.sp, color = MoxSub)
                        }
                        if (index != deps.lastIndex) {
                            Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(1.dp).background(MoxHairline))
                        }
                    }
                }
            }
            item { MoxSection("特别感谢") }
            item {
                MoxGroup {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text("小墨", fontSize = 15.sp, color = MoxInk)
                        Text("本机助手：造组件、造小应用、陪聊", fontSize = 12.sp, color = MoxSub)
                    }
                    Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(1.dp).background(MoxHairline))
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text("你", fontSize = 15.sp, color = MoxInk)
                        Text("真机测试、逐条反馈，把它一点点骂成形", fontSize = 12.sp, color = MoxSub)
                    }
                }
            }
            item { Spacer(Modifier.height(28.dp)) }
        }
    }
}

/** 版本号：和 build.gradle.kts 的 versionName 保持一致。 */
object MoxianjiVersion {
    const val VERSION = "0.79.0"
}
