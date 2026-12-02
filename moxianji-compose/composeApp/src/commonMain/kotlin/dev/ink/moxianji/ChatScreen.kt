package dev.ink.moxianji

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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

private const val XIAOMO = "小墨"

private val XIAOMO_PROMPT = """
你是墨线机里的助手「小墨」，说话温和、简洁，用中文。
用户可能会让你做一个桌面组件或者一个小应用。你能造的东西只有两种：
1) 组件：在回复里放一个 ```widget 代码块，里面是 JSON，格式 {"name":"名字","kind":"note 或 quote","text":"要显示的内容"}。
   例子：{"name":"喝水提醒","kind":"note","text":"每 40 分钟起来走两步"}。
2) HTML 小应用：在回复里放一个 ```html 代码块，内容是完整的 HTML（内联 CSS/JS，不要外链）。
造东西的时候先用一句话说明你做了什么，代码块放在最后。不要编造你做不到的能力。
""".trimIndent()

private data class Msg(val role: String, val text: String)

/** 聊天：手机竖屏是会话列表 → 对话；平板横屏左右分栏。 */
@Composable
fun ChatScreen(
    settings: AppSettings,
    custom: CustomStore,
    desk: DeskState,
    onBack: () -> Unit,
    direct: Boolean = false,
) {
    val messages = remember { mutableStateListOf(Msg("assistant", "我是小墨。想要个组件、小应用，或者随便聊聊，都行。")) }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var opened by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    fun send() {
        val text = input.trim()
        if (text.isEmpty() || busy) return
        error = null
        input = ""
        messages.add(Msg("user", text))
        if (!settings.ready) {
            messages.add(Msg("assistant", "先去「API」应用里把接口地址、密钥和模型填上，我才能干活。"))
            return
        }
        busy = true
        val turns = messages.map { ChatTurn(it.role, it.text) }
        val body = chatRequestBody(settings.model, XIAOMO_PROMPT, turns)
        scope.launch {
            try {
                val raw = postJson(
                    normalizeApiUrl(settings.apiBase),
                    mapOf(
                        "Authorization" to "Bearer ${settings.apiKey}",
                        "Content-Type" to "application/json",
                    ),
                    body,
                )
                var reply = extractReply(raw)
                val created = createFromReply(reply, custom)
                reply = createFromReplyCleanup(reply)
                messages.add(Msg("assistant", reply))
                created.widgets.forEach { widget ->
                    desk.addWidget("custom.${widget.id}", 0)
                }
                created.apps.forEach { app ->
                    desk.install("html.${app.id}")
                }
            } catch (e: Exception) {
                error = e.message ?: "请求失败"
            } finally {
                busy = false
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Wallpaper)) {
        val wide = maxWidth > 720.dp
        if (wide && !direct) {
            Row(Modifier.fillMaxSize()) {
                ConversationList(onBack, Modifier.width(280.dp)) { opened = true }
                VDivider()
                ChatDetail(
                    title = XIAOMO,
                    messages = messages,
                    input = input,
                    onInput = { input = it },
                    busy = busy,
                    error = error,
                    onSend = { send() },
                    listState = listState,
                    modifier = Modifier.weight(1f),
                )
            }
        } else if (!direct && !opened) {
            ConversationList(onBack, Modifier.fillMaxSize()) { opened = true }
        } else {
            ChatDetail(
                title = XIAOMO,
                messages = messages,
                input = input,
                onInput = { input = it },
                busy = busy,
                error = error,
                onSend = { send() },
                listState = listState,
                modifier = Modifier.fillMaxSize(),
                onBack = {
                    if (!direct && !wide) opened = false else onBack()
                },
            )
        }
    }
}

/** 去掉代码块后的干净回复（代码块已经变成桌面上的东西了）。 */
private fun createFromReplyCleanup(reply: String): String {
    val cleaned = reply
        .replace(Regex("```widget[\\s\\S]*?```"), "")
        .replace(Regex("```html[\\s\\S]*?```"), "")
        .trim()
    return cleaned.ifBlank { "已经放到桌面上了，去看看。" }
}

@Composable
private fun VDivider() {
    Box(Modifier.width(1.dp).fillMaxSize().background(Color(0xFFEDEDED)))
}

@Composable
private fun ConversationList(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
) {
    Column(modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 16.dp)) {
        Text(
            "返回",
            color = Muted,
            fontSize = 13.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable { onBack() }
                .padding(horizontal = 8.dp, vertical = 6.dp),
        )
        Spacer(Modifier.height(10.dp))
        Text("聊天", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFFF5F5F5))
                .clickable { onOpen() }
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            XiaomoAvatar(40.dp)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(XIAOMO, color = Ink, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                Text("你的桌面助手", color = Muted, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun XiaomoAvatar(size: androidx.compose.ui.unit.Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Ink),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Outlined.AutoAwesome,
            contentDescription = XIAOMO,
            tint = Color.White,
            modifier = Modifier.size(size * 0.5f),
        )
    }
}

@Composable
private fun ChatDetail(
    title: String,
    messages: List<Msg>,
    input: String,
    onInput: (String) -> Unit,
    busy: Boolean,
    error: String?,
    onSend: () -> Unit,
    listState: androidx.compose.foundation.lazy.LazyListState,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    Column(modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                Text(
                    "返回",
                    color = Muted,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onBack() }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            XiaomoAvatar(28.dp)
            Spacer(Modifier.width(8.dp))
            Text(title, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(messages) { msg ->
                val mine = msg.role == "user"
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
                ) {
                    Box(
                        Modifier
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
                        Text(msg.text, color = if (mine) Color.White else Ink, fontSize = 13.5.sp)
                    }
                }
            }
        }
        error?.let {
            Text(it, color = Color(0xFFB3261E), fontSize = 11.sp, modifier = Modifier.padding(vertical = 6.dp))
        }
        if (busy) {
            Text("小墨正在想……", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(bottom = 6.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.White)
                    .border(1.dp, Color(0xFFE8E8E8), RoundedCornerShape(22.dp))
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                BasicTextField(
                    value = input,
                    onValueChange = onInput,
                    textStyle = TextStyle(color = Ink, fontSize = 13.5.sp),
                    cursorBrush = SolidColor(Ink),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        if (input.isEmpty()) {
                            Text("发消息…", color = Muted.copy(alpha = 0.6f), fontSize = 13.5.sp)
                        }
                        inner()
                    },
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Ink)
                    .clickable { onSend() }
                    .padding(horizontal = 18.dp, vertical = 13.dp),
            ) {
                Text("发送", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}
