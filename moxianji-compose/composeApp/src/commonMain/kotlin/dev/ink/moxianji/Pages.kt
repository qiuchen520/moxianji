package dev.ink.moxianji

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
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
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White)
                .border(1.dp, Color(0xFFE8E8E8), RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 11.dp),
        ) {
            if (value.isEmpty()) {
                Text("未填写", color = Muted.copy(alpha = 0.6f), fontSize = 13.sp)
            }
            BasicTextField(
                value = value,
                onValueChange = onChange,
                textStyle = TextStyle(color = Ink, fontSize = 13.sp),
                cursorBrush = SolidColor(Ink),
                modifier = Modifier.fillMaxWidth(),
                visualTransformation = if (secret) {
                    androidx.compose.ui.text.input.PasswordVisualTransformation()
                } else {
                    androidx.compose.ui.text.input.VisualTransformation.None
                },
            )
        }
    }
}

/** 机枢：接口地址 / 密钥 / 模型。 */
@Composable
fun SettingsPage(settings: AppSettings, onBack: () -> Unit) {
    PageScrim {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp)) {
            PageHeader("机枢", onBack)
        Spacer(Modifier.height(18.dp))
        Column(Modifier.widthIn(max = 560.dp)) {
            Field("接口地址", settings.apiBase, { settings.apiBase = it })
            Field("密钥", settings.apiKey, { settings.apiKey = it }, secret = true)
            Field("模型", settings.model, { settings.model = it })
            Field("你的名字", settings.userName, { settings.userName = it })
            Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Ink)
                        .clickable {
                            settings.save()
                            onBack()
                        }
                        .padding(horizontal = 22.dp, vertical = 12.dp),
                ) {
                    Text("保存", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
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
    var input = remember { mutableStateOf("") }
    var busy = remember { mutableStateOf(false) }
    var error = remember { mutableStateOf<String?>(null) }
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
            turns.value = turns.value + ChatTurn("assistant", "先去「设置 → 机枢」把接口地址、密钥和模型填上。")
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
            Text("还没接上模型。点右上返回，打开「设置」里的机枢填一下。", color = Muted, fontSize = 11.sp)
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
            Text(it, color = Color(0xFFB3261E), fontSize = 11.sp, modifier = Modifier.padding(vertical = 6.dp))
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
            LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                items(AppCatalog.filter { !it.isWidget }) { info ->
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
                            if (installed) "删除" else "安装",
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
            }
        }
    }
}
