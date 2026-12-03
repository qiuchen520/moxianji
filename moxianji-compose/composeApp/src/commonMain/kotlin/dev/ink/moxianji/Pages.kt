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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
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

/** API：独立的模型接口配置应用（地址自动补齐、可拉取模型列表）。 */
@Composable
fun ApiPage(settings: AppSettings, onBack: () -> Unit) {
    val models = remember { mutableStateOf(listOf<String>()) }
    val fetching = remember { mutableStateOf(false) }
    val error = remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    var pull by remember { mutableStateOf(0) }

    LaunchedEffect(pull) {
        if (pull == 0) return@LaunchedEffect
        fetching.value = true
        error.value = null
        try {
            val raw = httpGet(
                modelsUrlFor(settings.apiBase),
                mapOf("Authorization" to "Bearer ${settings.apiKey}"),
            )
            models.value = extractModels(raw)
            if (models.value.isEmpty()) error.value = "没读到模型，检查地址和密钥"
        } catch (e: Exception) {
            error.value = e.message ?: "拉取失败"
        } finally {
            fetching.value = false
        }
    }

    PageScrim {
        Column(Modifier.fillMaxSize()) {
            MxHeader("API", onBack)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    SmallTitle("服务商模板")
                    Card(
                        modifier = Modifier.fillMaxWidth().cardShadow(RoundedCornerShape(18.dp)),
                        cornerRadius = 18.dp,
                        insideMargin = PaddingValues(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            for ((label, base, model) in listOf(
                                Triple("DeepSeek", "https://api.deepseek.com/v1", "deepseek-chat"),
                                Triple("OpenAI", "https://api.openai.com/v1", "gpt-4o-mini"),
                                Triple("本机 Ollama", "http://127.0.0.1:11434/v1", "llama3.1"),
                            )) {
                                MxChip(
                                    label,
                                    settings.apiBase.contains(base.substringAfter("://").substringBefore("/")),
                                ) {
                                    settings.apiBase = base
                                    settings.model = model
                                }
                            }
                        }
                    }
                }
                item {
                    SmallTitle("连接")
                    Card(
                        modifier = Modifier.fillMaxWidth().cardShadow(RoundedCornerShape(18.dp)),
                        cornerRadius = 18.dp,
                        insideMargin = PaddingValues(14.dp),
                    ) {
                        Column {
                            Field("接口地址", settings.apiBase, { settings.apiBase = it })
                            Field("密钥", settings.apiKey, { settings.apiKey = it }, secret = true)
                            Field("模型", settings.model, { settings.model = it })
                            Field("你的名字", settings.userName, { settings.userName = it })
                        }
                    }
                }
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth().cardShadow(RoundedCornerShape(18.dp)),
                        cornerRadius = 18.dp,
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        ArrowPreference(
                            title = "自动拉取可用模型",
                            summary = when {
                                fetching.value -> "正在拉取…"
                                models.value.isNotEmpty() -> "已拉到 ${models.value.size} 个模型"
                                else -> "从接口 /models 读取模型列表"
                            },
                            onClick = { if (!fetching.value) pull += 1 },
                        )
                    }
                }
                if (models.value.isNotEmpty()) {
                    item {
                        SmallTitle("可用模型")
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 16.dp,
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            models.value.forEach { id ->
                                RadioButtonPreference(
                                    title = id,
                                    selected = settings.model == id,
                                    onClick = { settings.model = id },
                                )
                            }
                        }
                    }
                }
                error.value?.let { message ->
                    item {
                        MiuixText(
                            message,
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
                item {
                    MxButton("保存") {
                        settings.saveApi()
                        onBack()
                    }
                }
                item { Spacer(Modifier.height(12.dp)) }
            }
        }
    }
}

/** 设置：主题（背景 / 图标风格 / 字号）——用 miuix-preference 的 RadioButtonPreference。 */
@Composable
fun ThemeSettingsPage(settings: AppSettings, onBack: () -> Unit) {
    PageScrim {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            MxHeader("设置", onBack)
            LazyColumn(Modifier.fillMaxSize()) {
                item {
                    SimpleChoiceGroup(
                        title = "背景",
                        options = listOf(
                            "white" to "纯白",
                            "cream" to "米白",
                            "gray" to "浅灰",
                            "blush" to "暖粉",
                        ),
                        selected = settings.background,
                        onSelect = {
                            settings.background = it
                            settings.saveTheme()
                        },
                    )
                }
                item {
                    SimpleChoiceGroup(
                        title = "图标风格",
                        options = listOf("line" to "白底黑线", "solid" to "黑底白线"),
                        selected = settings.iconStyle,
                        onSelect = {
                            settings.iconStyle = it
                            settings.saveTheme()
                        },
                    )
                }
                item {
                    SimpleChoiceGroup(
                        title = "字号",
                        options = listOf(
                            "0.9" to "小",
                            "1.0" to "标准",
                            "1.15" to "大",
                            "1.3" to "特大",
                        ),
                        selected = settings.fontScale.toString(),
                        onSelect = {
                            settings.fontScale = it.toFloatOrNull() ?: 1f
                            settings.saveTheme()
                        },
                    )
                }
                item {
                    SimpleChoiceGroup(
                        title = "聊天：一条回复拆成几条短消息",
                        options = listOf("1" to "1 条", "2" to "2 条", "3" to "3 条", "4" to "4 条"),
                        selected = settings.bubbleCount.toString(),
                        onSelect = {
                            settings.bubbleCount = it.toIntOrNull() ?: 1
                            settings.saveChatFlags()
                        },
                    )
                }
                item {
                    SimpleChoiceGroup(
                        title = "聊天：每条之间的间隔",
                        options = listOf("200" to "200ms", "420" to "420ms", "700" to "700ms", "1000" to "1000ms"),
                        selected = settings.bubbleDelay.toString(),
                        onSelect = {
                            settings.bubbleDelay = it.toIntOrNull() ?: 420
                            settings.saveChatFlags()
                        },
                    )
                }
                item {
                    SmallTitle("图标包")
                    MxCard {
                        Text(
                            "第三方图标包还没做导入（需要系统文件选择器），现在是内置的两套风格。",
                            color = Muted,
                            fontSize = 11.5.sp,
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}

/** 一组单选设置：Miuix 的卡片 + RadioButtonPreference。 */
@Composable
private fun SimpleChoiceGroup(
    title: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    SmallTitle(title)
    Card(
        modifier = Modifier.fillMaxWidth().cardShadow(RoundedCornerShape(18.dp)),
        cornerRadius = 18.dp,
        insideMargin = PaddingValues(0.dp),
    ) {
        options.forEach { (value, label) ->
            RadioButtonPreference(
                title = label,
                selected = selected == value,
                onClick = { onSelect(value) },
            )
        }
    }
    Spacer(Modifier.height(14.dp))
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
