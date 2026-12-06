package dev.ink.moxianji

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import dev.ink.moxianji.designsystem.MoxBg
import dev.ink.moxianji.designsystem.MoxSub
import dev.ink.moxianji.designsystem.MoxChip
import dev.ink.moxianji.designsystem.MoxField
import dev.ink.moxianji.designsystem.MoxGroup
import dev.ink.moxianji.designsystem.MoxHairline
import dev.ink.moxianji.designsystem.MoxInk
import dev.ink.moxianji.designsystem.MoxNavRow
import dev.ink.moxianji.designsystem.MoxNotice
import dev.ink.moxianji.designsystem.MoxPage
import dev.ink.moxianji.designsystem.MoxPrimaryButton
import dev.ink.moxianji.designsystem.MoxAccent
import dev.ink.moxianji.designsystem.MoxSection
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 盖在桌面上的页面必须吃掉所有手指事件，否则会点到背后藏起来的桌面。 */
@Composable
private fun PageScrim(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Wallpaper)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        content()
    }
}

/** 所有页面的顶栏：Miuix SmallTopAppBar（返回 + 标题）。 */
@Composable
private fun PageHeader(title: String, onBack: () -> Unit) {
    MxHeader(title, onBack)
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit, secret: Boolean = false) {
    MxField(label = label, value = value, onChange = onChange, secret = secret)
}

@Composable
private fun OptionChip(label: String, selected: Boolean, onClick: () -> Unit) {
    MxChip(text = label, selected = selected, onClick = onClick)
}

@Composable
fun PlaceholderPage(name: String, onBack: () -> Unit) {
    PageScrim {
        Column(Modifier.fillMaxSize().padding(20.dp)) {
            PageHeader(name, onBack)
            Spacer(Modifier.height(8.dp))
            Text("这个应用还没搬过来。", color = Muted, fontSize = 12.sp)
        }
    }
}

/** API：独立的模型接口配置应用（地址自动补齐、可拉取模型列表、拉取即测连通）。 */
@Composable
fun ApiPage(settings: AppSettings, onBack: () -> Unit) {
    var models by remember { mutableStateOf(listOf<String>()) }
    var fetching by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var pull by remember { mutableStateOf(0) }

    LaunchedEffect(pull) {
        if (pull == 0) return@LaunchedEffect
        fetching = true
        message = null
        try {
            val raw = httpGet(
                modelsUrlFor(settings.apiBase),
                mapOf("Authorization" to "Bearer ${settings.apiKey}"),
            )
            models = extractModels(raw)
            settings.models = models.joinToString(",")
            settings.saveApi()
            if (models.isEmpty()) {
                isError = true
                message = "没读到模型，检查地址和密钥"
            } else {
                isError = false
                message = "连接正常，读到 ${models.size} 个模型，选一个即可"
                if (models.none { it == settings.model }) settings.model = models.first()
            }
        } catch (e: Exception) {
            isError = true
            message = e.message ?: "拉取失败"
        } finally {
            fetching = false
        }
    }

    PageScrim {
        MoxPage("大模型接口", "地址 / 密钥 / 模型 · 拉取模型即测连通", onBack) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                item { MoxSection("服务商模板") }
                item {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for ((label, base, model) in listOf(
                            Triple("DeepSeek", "https://api.deepseek.com/v1", "deepseek-chat"),
                            Triple("OpenAI", "https://api.openai.com/v1", "gpt-4o-mini"),
                            Triple("本机 Ollama", "http://127.0.0.1:11434/v1", "llama3.1"),
                        )) {
                            MoxChip(
                                label,
                                selected = settings.apiBase.contains(base.substringAfter("://").substringBefore("/")),
                            ) {
                                settings.apiBase = base
                                settings.model = model
                            }
                        }
                    }
                }
                item { MoxSection("连接") }
                item {
                    MoxGroup {
                        MoxField("接口地址", settings.apiBase, { settings.apiBase = it }, placeholder = "https://…/v1/chat/completions")
                        MoxField("密钥", settings.apiKey, { settings.apiKey = it }, placeholder = "sk-…", secret = true)
                        MoxField("模型", settings.model, { settings.model = it }, placeholder = "deepseek-chat")
                        MoxField("你的名字", settings.userName, { settings.userName = it }, placeholder = "我")
                        MoxField(
                            "系统提示词",
                            settings.systemPrompt,
                            { settings.systemPrompt = it },
                            placeholder = "你是墨线机里的 AI 助手，说话温和、简洁，用中文。",
                            multiline = true,
                        )
                    }
                }
                item { MoxSection("连通性") }
                item {
                    MoxGroup {
                        MoxNavRow(
                            icon = if (fetching) Icons.Outlined.Sync else Icons.Outlined.Wifi,
                            title = if (fetching) "正在连接…" else "拉取模型列表（测连通）",
                            subtitle = if (models.isEmpty()) "从接口 /models 读取" else "已读到 ${models.size} 个模型",
                            tint = if (isError) Color(0xFFD9534F) else MoxAccent,
                            showDivider = false,
                        ) { if (!fetching) pull += 1 }
                    }
                }
                message?.let { text -> item { MoxNotice(text, error = isError) } }
                if (models.isNotEmpty()) {
                    item { MoxSection("可用模型") }
                    item {
                        MoxGroup {
                            models.forEachIndexed { index, id ->
                                val picked = settings.model == id
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable { settings.model = id }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(id, fontSize = 14.sp, color = MoxInk)
                                        if (picked) Text("当前使用", fontSize = 11.sp, color = MoxAccent)
                                    }
                                    Box(
                                        Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(if (picked) MoxAccent else Color.Transparent)
                                            .border(1.5.dp, if (picked) MoxAccent else MoxHairline, CircleShape),
                                    )
                                }
                                if (index != models.lastIndex) {
                                    Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(1.dp).background(MoxHairline))
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(10.dp)) }
                item {
                    MoxPrimaryButton("保存并返回") {
                        settings.saveApi()
                        onBack()
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

/** 设置：主题（背景 / 图标风格 / 字号）——用 miuix-preference 的 RadioButtonPreference。 */
@Composable
fun ThemeSettingsPage(settings: AppSettings, onBack: () -> Unit) {
    PageScrim {
        MoxPage("外观", "背景 · 图标 · 字号 · 气泡节奏", onBack) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                item { MoxSection("背景") }
                item {
                    MoxGroup {
                        ChoiceRows(
                            options = listOf("white" to "纯白", "cream" to "米白", "gray" to "浅灰", "blush" to "暖粉"),
                            selected = settings.background,
                        ) {
                            settings.background = it
                            settings.saveTheme()
                        }
                    }
                }
                item { MoxSection("桌面背景") }
                item {
                    MoxGroup {
                        val pickWallpaper = rememberImagePicker { bytes ->
                            val path = saveImageBytes(bytes)
                            if (path.isNotBlank()) {
                                settings.wallpaperImage = path
                                settings.saveTheme()
                            }
                        }
                        MoxNavRow(
                            Icons.Outlined.PhotoLibrary,
                            "上传背景图",
                            if (settings.wallpaperImage.isBlank()) "当前用主题底色" else "已自定义",
                            MoxAccent,
                        ) { pickWallpaper() }
                        MoxNavRow(
                            Icons.Outlined.Close,
                            "恢复默认背景",
                            "清掉自定义图片",
                            Color(0xFFE07A8B),
                            showDivider = false,
                        ) {
                            settings.wallpaperImage = ""
                            settings.saveTheme()
                        }
                    }
                }
                item { MoxSection("图标圆角") }
                item {
                    MoxGroup {
                        ChoiceRows(
                            options = listOf("12" to "小", "17" to "标准", "24" to "大", "28" to "圆形"),
                            selected = settings.iconCorner.toString(),
                        ) {
                            settings.iconCorner = it.toIntOrNull() ?: 17
                            settings.saveTheme()
                        }
                    }
                }
                item { MoxSection("气泡圆角") }
                item {
                    MoxGroup {
                        ChoiceRows(
                            options = listOf("12" to "小", "18" to "标准", "24" to "大"),
                            selected = settings.bubbleRadius.toString(),
                        ) {
                            settings.bubbleRadius = it.toIntOrNull() ?: 18
                            settings.saveTheme()
                        }
                    }
                }
                item { MoxSection("图标风格") }
                item {
                    MoxGroup {
                        ChoiceRows(
                            options = listOf("line" to "白底黑线", "solid" to "黑底白线"),
                            selected = settings.iconStyle,
                        ) {
                            settings.iconStyle = it
                            settings.saveTheme()
                        }
                    }
                }
                item { MoxSection("字号") }
                item {
                    MoxGroup {
                        ChoiceRows(
                            options = listOf("0.9" to "小", "1.0" to "标准", "1.15" to "大", "1.3" to "特大"),
                            selected = settings.fontScale.toString(),
                        ) {
                            settings.fontScale = it.toFloatOrNull() ?: 1f
                            settings.saveTheme()
                        }
                    }
                }
                item { MoxSection("聊天节奏") }
                item {
                    MoxGroup {
                        Text(
                            "一条回复拆成几条短消息",
                            fontSize = 13.sp,
                            color = MoxSub,
                            modifier = Modifier.padding(start = 16.dp, top = 14.dp),
                        )
                        ChoiceRows(
                            options = listOf("1" to "1 条", "2" to "2 条", "3" to "3 条", "4" to "4 条"),
                            selected = settings.bubbleCount.toString(),
                        ) {
                            settings.bubbleCount = it.toIntOrNull() ?: 1
                            settings.saveChatFlags()
                        }
                        Text(
                            "每条之间的间隔",
                            fontSize = 13.sp,
                            color = MoxSub,
                            modifier = Modifier.padding(start = 16.dp, top = 14.dp),
                        )
                        ChoiceRows(
                            options = listOf("200" to "200ms", "420" to "420ms", "700" to "700ms", "1000" to "1000ms"),
                            selected = settings.bubbleDelay.toString(),
                        ) {
                            settings.bubbleDelay = it.toIntOrNull() ?: 420
                            settings.saveChatFlags()
                        }
                    }
                }
                item { MoxSection("图标包") }
                item {
                    MoxGroup {
                        Text(
                            "第三方图标包还没做导入（需要系统文件选择器），现在是内置的两套风格。",
                            fontSize = 13.sp,
                            color = MoxSub,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

/** 单选行：点一下选中，右侧圆点。 */
@Composable
private fun ChoiceRows(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    options.forEachIndexed { index, (value, label) ->
        val picked = selected == value
        Row(
            Modifier.fillMaxWidth().clickable { onSelect(value) }.padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, fontSize = 15.sp, color = MoxInk, modifier = Modifier.weight(1f))
            Box(
                Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(if (picked) MoxAccent else Color.Transparent)
                    .border(1.5.dp, if (picked) MoxAccent else MoxHairline, CircleShape),
            )
        }
        if (index != options.lastIndex) {
            Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(1.dp).background(MoxHairline))
        }
    }
}

/** 应用商场：内置应用的管理（安装 = 放回桌面，删除 = 从桌面撤掉）。 */
@Composable
fun StorePage(desk: DeskState, onBack: () -> Unit) {
    PageScrim {
        Column(Modifier.fillMaxSize()) {
            MxHeader("应用商场", onBack)
            val env = LocalAppEnv.current
            val customApps = env.custom.apps
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (customApps.isNotEmpty()) {
                    item { SmallTitle("小墨造的应用") }
                    items(customApps) { app ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 16.dp,
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            BasicComponent(
                                startAction = { PickerIcon(AppInfo("html.${app.id}", app.name, iconForApp(), Ink)) },
                                title = app.name,
                                summary = "小墨造的小应用",
                                endActions = {
                                    MxChip("删除", false) {
                                        env.custom.removeApp(app.id)
                                        desk.uninstall("html.${app.id}")
                                    }
                                },
                            )
                        }
                    }
                }
                item { SmallTitle("内置应用") }
                items(AppCatalog.filter { app -> !app.isWidget }) { info ->
                    val isXiaomo = info.appId == "chat" || info.appId == "xiaomo"
                    val installed = !desk.hidden.contains(info.appId)
                    Card(
                        modifier = Modifier.fillMaxWidth().cardShadow(RoundedCornerShape(18.dp)),
                        cornerRadius = 18.dp,
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        BasicComponent(
                            startAction = { PickerIcon(info) },
                            title = info.name,
                            summary = if (installed) "已显示在桌面" else "已从桌面移除",
                            endActions = {
                                MxChip(
                                    when {
                                        isXiaomo && installed -> "隐藏"
                                        isXiaomo -> "显示"
                                        installed -> "删除"
                                        else -> "安装"
                                    },
                                    false,
                                ) {
                                    if (installed) desk.uninstall(info.appId) else desk.install(info.appId)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

/** 小墨造的 HTML 小应用。 */
@Composable
fun HtmlAppPage(app: HtmlApp, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Color.White)) {
        MxHeader(app.name, onBack)
        HtmlViewer(app.html, Modifier.weight(1f).fillMaxWidth())
    }
}
