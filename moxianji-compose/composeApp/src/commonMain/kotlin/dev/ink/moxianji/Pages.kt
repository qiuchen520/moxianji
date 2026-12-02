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

/** 所有页面的顶栏：返回 + 标题。 */
@Composable
private fun PageHeader(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            "返回",
            color = Muted,
            fontSize = 13.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable { onBack() }
                .padding(horizontal = 8.dp, vertical = 6.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(title, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit, secret: Boolean = false) {
    Column(Modifier.padding(bottom = 14.dp)) {
        Text(label, color = Muted, fontSize = 11.sp)
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White)
                .border(1.dp, Color(0xFFE8E8E8), RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onChange,
                textStyle = TextStyle(color = Ink, fontSize = 13.sp),
                cursorBrush = SolidColor(Ink),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                visualTransformation = if (secret) {
                    androidx.compose.ui.text.input.PasswordVisualTransformation()
                } else {
                    androidx.compose.ui.text.input.VisualTransformation.None
                },
                decorationBox = { inner ->
                    if (value.isEmpty()) {
                        Text("未填写", color = Muted.copy(alpha = 0.6f), fontSize = 13.sp)
                    }
                    inner()
                },
            )
        }
    }
}

@Composable
private fun OptionChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) Ink else Color.White)
            .border(1.dp, if (selected) Ink else Color(0xFFE4E4E4), RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 9.dp),
    ) {
        Text(
            label,
            color = if (selected) Color.White else Ink,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
        )
    }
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
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Ink)
                            .clickable {
                                settings.saveApi()
                                onBack()
                            }
                            .padding(horizontal = 22.dp, vertical = 12.dp),
                    ) {
                        Text(
                            "保存",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

/** 设置：主题（背景 / 图标风格 / 字号）。 */
@Composable
fun ThemeSettingsPage(settings: AppSettings, onBack: () -> Unit) {
    PageScrim {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp)) {
            PageHeader("设置", onBack)
            Spacer(Modifier.height(18.dp))
            LazyColumn(Modifier.widthIn(max = 560.dp).fillMaxSize()) {
                item {
                    Text("背景", color = Muted, fontSize = 11.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for ((key, label) in listOf(
                            "white" to "纯白",
                            "cream" to "米白",
                            "gray" to "浅灰",
                            "blush" to "暖粉",
                        )) {
                            OptionChip(label, settings.background == key) {
                                settings.background = key
                                settings.saveTheme()
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                }
                item {
                    Text("图标风格", color = Muted, fontSize = 11.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for ((key, label) in listOf("line" to "白底黑线", "solid" to "黑底白线")) {
                            OptionChip(label, settings.iconStyle == key) {
                                settings.iconStyle = key
                                settings.saveTheme()
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                }
                item {
                    Text("字号", color = Muted, fontSize = 11.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for ((scale, label) in listOf(
                            0.9f to "小",
                            1f to "标准",
                            1.15f to "大",
                            1.3f to "特大",
                        )) {
                            OptionChip(label, settings.fontScale == scale) {
                                settings.fontScale = scale
                                settings.saveTheme()
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                }
                item {
                    Text("聊天：一条回复拆成几条短消息", color = Muted, fontSize = 11.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (count in listOf(1, 2, 3, 4)) {
                            OptionChip("${count} 条", settings.bubbleCount == count) {
                                settings.bubbleCount = count
                                settings.saveChatFlags()
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                }
                item {
                    Text("聊天：每条之间的间隔", color = Muted, fontSize = 11.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (delayMs in listOf(200, 420, 700, 1000)) {
                            OptionChip("${delayMs}ms", settings.bubbleDelay == delayMs) {
                                settings.bubbleDelay = delayMs
                                settings.saveChatFlags()
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                }
                item {
                    Text("图标包", color = Muted, fontSize = 11.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "第三方图标包：还没做导入（需要系统文件选择器）。现在是内置的两套风格，导入功能下一步接。",
                        color = Muted,
                        fontSize = 11.sp,
                    )
                }
                if (false) Unit
            }
        }
    }
}

/** 聊天：先接上模型，再慢慢长。 */
@Composable
fun ChatPage(settings: AppSettings, onBack: () -> Unit) {
    val turns = remember {
        mutableStateOf(listOf(ChatTurn("assistant", "我在。想说什么就说。")))
    }
    val input = remember { mutableStateOf("") }
    val busy = remember { mutableStateOf(false) }
    val error = remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(turns.value.size) {
        if (turns.value.isNotEmpty()) listState.animateScrollToItem(turns.value.lastIndex)
    }

    fun send() {
        val text = input.value.trim()
        if (text.isEmpty() || busy.value) return
        error.value = null
        input.value = ""
        turns.value = turns.value + ChatTurn("user", text)
        if (!settings.ready) {
            turns.value = turns.value + ChatTurn("assistant", "先去「API」应用里把接口地址、密钥和模型填上。")
            return
        }
        busy.value = true
        val body = chatRequestBody(
            model = settings.model,
            system = settings.systemPrompt,
            turns = turns.value,
        )
        scope.launch {
            try {
                val reply = postJson(
                    url = settings.apiBase,
                    headers = mapOf(
                        "Authorization" to "Bearer ${settings.apiKey}",
                        "Content-Type" to "application/json",
                    ),
                    body = body,
                )
                turns.value = turns.value + ChatTurn("assistant", extractReply(reply))
            } catch (e: Exception) {
                error.value = e.message ?: "请求失败"
            } finally {
                busy.value = false
            }
        }
    }

    PageScrim {
        Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 18.dp)) {
            PageHeader("聊天", onBack)
            Spacer(Modifier.height(10.dp))
            if (!settings.ready) {
                Text("还没接上模型。打开「API」应用填一下。", color = Muted, fontSize = 11.sp)
                Spacer(Modifier.height(8.dp))
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(turns.value) { turn ->
                    val mine = turn.role == "user"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 520.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (mine) Ink else Color.White)
                                .border(
                                    1.dp,
                                    if (mine) Ink else Color(0xFFEDEDED),
                                    RoundedCornerShape(18.dp),
                                )
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Text(
                                turn.content,
                                color = if (mine) Color.White else Ink,
                                fontSize = 13.5.sp,
                            )
                        }
                    }
                }
            }
            error.value?.let {
                Text(
                    it,
                    color = Color(0xFFB3261E),
                    fontSize = 11.sp,
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            }
            if (busy.value) {
                Text("正在想……", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(bottom = 6.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White)
                        .border(1.dp, Color(0xFFE8E8E8), RoundedCornerShape(20.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    if (input.value.isEmpty()) {
                        Text("说点什么…", color = Muted.copy(alpha = 0.6f), fontSize = 13.sp)
                    }
                    BasicTextField(
                        value = input.value,
                        onValueChange = { input.value = it },
                        textStyle = TextStyle(color = Ink, fontSize = 13.sp),
                        cursorBrush = SolidColor(Ink),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(Ink)
                        .clickable { send() }
                        .padding(horizontal = 18.dp, vertical = 13.dp),
                ) {
                    Text("发送", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
                if (false) Unit
            }
        }
    }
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
                        Text(
                            "删除",
                            color = Muted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, Color(0xFFE4E4E4), RoundedCornerShape(12.dp))
                                .clickable {
                                    env.custom.removeApp(app.id)
                                    desk.uninstall("html.${app.id}")
                                }
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                        )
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
                        Text(
                            when {
                                isXiaomo && installed -> "隐藏"
                                isXiaomo -> "显示"
                                installed -> "删除"
                                else -> "安装"
                            },
                            color = if (installed) Muted else Ink,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, Color(0xFFE4E4E4), RoundedCornerShape(12.dp))
                                .clickable {
                                    if (installed) desk.uninstall(info.appId) else desk.install(info.appId)
                                }
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                        )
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
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "返回",
                color = Muted,
                fontSize = 13.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onBack() }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(app.name, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        }
        HtmlViewer(app.html, Modifier.weight(1f).fillMaxWidth())
    }
}
