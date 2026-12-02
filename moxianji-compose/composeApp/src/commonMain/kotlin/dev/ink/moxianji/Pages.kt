package dev.ink.moxianji

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.preference.RadioButtonPreference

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
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp)) {
            PageHeader("API", onBack)
            Spacer(Modifier.height(18.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                Column(Modifier.widthIn(max = 520.dp)) {
                    Text("服务商模板（只填地址和模型，密钥自己填）", color = Muted, fontSize = 10.5.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for ((label, base, model) in listOf(
                            Triple("DeepSeek", "https://api.deepseek.com/v1", "deepseek-chat"),
                            Triple("OpenAI", "https://api.openai.com/v1", "gpt-4o-mini"),
                            Triple("本机 Ollama", "http://127.0.0.1:11434/v1", "llama3.1"),
                        )) {
                            OptionChip(label, settings.apiBase.contains(base.substringAfter("://").substringBefore("/"))) {
                                settings.apiBase = base
                                settings.model = model
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Field("接口地址", settings.apiBase, { settings.apiBase = it })
                    Field("密钥", settings.apiKey, { settings.apiKey = it }, secret = true)
                    Field("模型", settings.model, { settings.model = it })
                    if (models.value.isNotEmpty()) {
                        Text("可用模型", color = Muted, fontSize = 11.sp)
                        Spacer(Modifier.height(6.dp))
                        for (id in models.value) {
                            Text(
                                id,
                                color = if (settings.model == id) Color.White else Ink,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (settings.model == id) Ink else Color.White,
                                    )
                                    .border(1.dp, Color(0xFFE4E4E4), RoundedCornerShape(10.dp))
                                    .clickable { settings.model = id }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                            Spacer(Modifier.height(5.dp))
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    Text(
                        if (fetching.value) "正在拉取模型…" else "自动拉取可用模型",
                        color = Muted,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                if (!fetching.value) pull += 1
                            }
                            .padding(vertical = 6.dp),
                    )
                    error.value?.let {
                        Text(it, color = Color(0xFFB3261E), fontSize = 11.sp)
                        Spacer(Modifier.height(6.dp))
                    }
                    Field("你的名字", settings.userName, { settings.userName = it })
                    Spacer(Modifier.height(6.dp))
                    MxButton("保存") {
                        settings.saveApi()
                        onBack()
                    }
                }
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
            LazyColumn(Modifier.widthIn(max = 560.dp).fillMaxSize()) {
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
    MxCard {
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
        Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 18.dp)) {
            PageHeader("应用商场", onBack)
            Spacer(Modifier.height(12.dp))
            val env = LocalAppEnv.current
            val customApps = env.custom.apps
            LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                items(customApps) { app ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PickerIcon(AppInfo("html.${app.id}", app.name, iconForApp(), Ink))
                        Spacer(Modifier.width(12.dp))
                        Text(app.name + "（小墨造的）", color = Ink, fontSize = 13.sp)
                        Spacer(Modifier.weight(1f))
                        MxChip("删除", false) {
                            env.custom.removeApp(app.id)
                            desk.uninstall("html.${app.id}")
                        }
                    }
                }
                items(AppCatalog.filter { app -> !app.isWidget }) { info ->
                    val isXiaomo = info.appId == "chat" || info.appId == "xiaomo"
                    val installed = !desk.hidden.contains(info.appId)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PickerIcon(info)
                        Spacer(Modifier.width(12.dp))
                        Text(info.name, color = Ink, fontSize = 13.sp)
                        Spacer(Modifier.weight(1f))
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
                    }
                }
                if (false) Unit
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
