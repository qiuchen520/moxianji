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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import androidx.compose.runtime.collectAsState
import dev.ink.moxianji.domain.ChatRepository
import dev.ink.moxianji.domain.PromptLayering
import dev.ink.moxianji.domain.StoredMessage
import dev.ink.moxianji.domain.TextSlicing
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** 聊天：竖屏会话列表→对话；横屏左右分栏。角色卡、预设、世界书、正则全部走酒馆数据。 */
@Composable
fun ChatScreen(
    settings: AppSettings,
    tavern: TavernStore,
    chat: ChatRepository,
    onBack: () -> Unit,
    initialCharacterId: String? = null,
) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Wallpaper)) {
        val wide = maxWidth > 720.dp
        val conversations = tavern.characters.toList()
        var selectedId by remember { mutableStateOf(initialCharacterId) }
        val selected = conversations.firstOrNull { it.id == selectedId }
        // 会话状态全部来自仓储（Flow → collectAsState），UI 只渲染
        val allMessages by chat.state.collectAsState()
        fun historyOf(id: String): List<StoredMessage> = allMessages[id] ?: emptyList()
        var job by remember { mutableStateOf<Job?>(null) }
        var busy by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf<String?>(null) }
        var input by remember { mutableStateOf("") }
        val scope = rememberCoroutineScope()
        val listState = rememberLazyListState()

        // 切换角色：取消上一个角色的请求、清空输入与错误，绝不串台
        LaunchedEffect(selectedId) {
            job?.cancel()
            busy = false
            error = null
            input = ""
        }
        // 进入某个角色：从数据库恢复，空会话才补开场白
        LaunchedEffect(selectedId) {
            val card = conversations.firstOrNull { it.id == selectedId } ?: return@LaunchedEffect
            chat.messages(card.id)
            if (historyOf(card.id).isEmpty()) {
                val greeting = card.firstMes.ifBlank { card.alternateGreetings.firstOrNull() ?: "" }
                chat.append(card.id, StoredMessage("assistant", greeting.ifBlank { "……" }))
            }
        }
        if (wide && selectedId == null && conversations.isNotEmpty()) selectedId = conversations.first().id
        LaunchedEffect(selectedId, historyOf(selectedId ?: "").size) {
            val history = historyOf(selectedId ?: "")
            if (history.isNotEmpty()) listState.animateScrollToItem(history.lastIndex)
        }

        var summarizing by remember { mutableStateOf(false) }

        fun summarizeMemory() {
            val card = selected ?: return
            if (summarizing) return
            val history = chat.messages(card.id)
            if (history.size < 4) {
                error = "对话太短，还没什么可总结的"
                return
            }
            if (!settings.ready) {
                error = "先去「API」应用里填好接口地址、密钥和模型"
                return
            }
            summarizing = true
            val transcript = history.takeLast(30).joinToString("\n") {
                val who = if (it.role == "user") settings.userName.ifBlank { "我" } else card.name
                "$who：${it.text}"
            }
            val body = chatRequestBodyRaw(
                model = card.model.ifBlank { settings.model },
                messages = listOf(
                    ChatTurn(
                        "system",
                        "你在帮角色「${card.name}」整理长期记忆。把下面的对话压缩成 200 字以内，" +
                            "只保留发生过的事、关系变化和新的设定，不要客套话，用第三人称。",
                    ),
                    ChatTurn("user", transcript),
                ),
                maxTokens = 400,
                stream = false,
            )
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
                    val summary = extractReply(raw).trim()
                    if (summary.isNotBlank()) {
                        tavern.updateCharacter(card.copy(memory = summary))
                    }
                } catch (e: Exception) {
                    error = e.message ?: "总结失败"
                } finally {
                    summarizing = false
                }
            }
        }

        fun send(regenerate: Boolean = false, continueGen: Boolean = false) {
            val card = selected ?: return
            if (busy) return
            var previousVariant: StoredMessage? = null
            if (regenerate) {
                val history = chat.messages(card.id)
                if (history.isNotEmpty() && history.last().role == "assistant") {
                    previousVariant = history.last()
                    chat.removeLast(card.id)
                }
            } else if (!continueGen) {
                val text = input.trim()
                if (text.isEmpty()) return
                input = ""
                chat.append(card.id, StoredMessage("user", text))
            }
            error = null
            if (!settings.ready) {
                chat.append(card.id, StoredMessage("assistant", "先去「API」应用里填好接口地址、密钥和模型。"))
                return
            }
            // 角色快照：整个请求只用这一个角色的设定，切换角色也不会串台
            val snapshot = card
            val preset = tavern.presets.firstOrNull { it.id == snapshot.presetId }
                ?: tavern.presets.firstOrNull()
            val book = tavern.lorebooks.firstOrNull { it.id == snapshot.lorebookId }
            val historyNow = chat.messages(snapshot.id)
            val systemLayers = PromptLayering.baseBlocks(snapshot, preset, settings.userName)
            val lore = PromptLayering.loreEntries(
                book = book,
                recentText = historyNow.takeLast(8).joinToString("\n") { it.text },
                char = snapshot.name,
                user = settings.userName,
            )
            val historyTurns = historyNow.map { ChatTurn(it.role, it.text) } +
                if (continueGen) listOf(ChatTurn("user", "（接着上一句继续往下写，不要重复已经说过的内容）")) else emptyList()
            val messages = PromptLayering.build(
                systemLayers = systemLayers,
                lore = lore,
                history = historyTurns,
            )
            val model = snapshot.model.ifBlank { settings.model }
            val body = chatRequestBodyRaw(
                model = model,
                messages = messages,
                temperature = preset?.temperature,
                maxTokens = preset?.maxTokens,
                topP = preset?.topP,
                frequencyPenalty = preset?.frequencyPenalty,
                presencePenalty = preset?.presencePenalty,
                stream = true,
                deepThink = settings.deepThink,
                webSearch = settings.webSearch,
            )
            busy = true
            chat.append(snapshot.id, StoredMessage("assistant", ""))
            var ticks = 0
            job = scope.launch {
                try {
                    streamChat(
                        url = normalizeApiUrl(settings.apiBase),
                        headers = mapOf(
                            "Authorization" to "Bearer ${settings.apiKey}",
                            "Content-Type" to "application/json",
                        ),
                        body = body,
                        onDelta = { full ->
                            // 流式过程中每 4 段落一次盘，保证崩溃/重启前的大部分内容在
                            val clean = PromptLayering.applyRegex(full, tavern.regexes.toList())
                            ticks += 1
                            chat.updateLast(snapshot.id, clean, persistNow = ticks % 4 == 0)
                        },
                    )
                    // 收完再切成几条短气泡，一条条发出去，像真人发消息
                    val finalText = chat.messages(snapshot.id).lastOrNull()?.text.orEmpty()
                    val cleaned = PromptLayering.applyRegex(finalText, tavern.regexes.toList())
                    val previous = previousVariant
                    if (previous != null) {
                        chat.removeLast(snapshot.id)
                        val variants = (previous.variants.ifEmpty { listOf(previous.text) }) + cleaned
                        chat.appendWithVariants(snapshot.id, "assistant", variants, variants.lastIndex)
                        chat.flush(snapshot.id)
                        return@launch
                    }
                    val bubbles = TextSlicing.splitBubbles(cleaned, settings.bubbleCount.coerceIn(1, 5))
                    if (bubbles.size > 1) {
                        chat.replace(snapshot.id, chat.messages(snapshot.id).dropLast(1) +
                            StoredMessage("assistant", bubbles.first()))
                        chat.flush(snapshot.id)
                        for (bubble in bubbles.drop(1)) {
                            delay(settings.bubbleDelay.toLong() + bubble.length * 4L)
                            chat.append(snapshot.id, StoredMessage("assistant", bubble))
                            chat.flush(snapshot.id)
                        }
                    } else {
                        chat.updateLast(snapshot.id, cleaned, persistNow = true)
                        chat.flush(snapshot.id)
                    }
                } catch (cancel: CancellationException) {
                    chat.flush(snapshot.id)
                    throw cancel
                } catch (e: Exception) {
                    error = e.message ?: "请求失败"
                    val history = chat.messages(snapshot.id)
                    if (history.isNotEmpty() && history.last().role == "assistant" &&
                        history.last().text.isBlank()
                    ) {
                        chat.removeLast(snapshot.id)
                    }
                    chat.flush(snapshot.id)
                } finally {
                    busy = false
                }
            }
        }

        if (wide) {
            Row(Modifier.fillMaxSize()) {
                ConversationPane(
                    conversations = conversations,
                    selectedId = selectedId,
                    onBack = onBack,
                    onSelect = { selectedId = it },
                    modifier = Modifier.width(300.dp),
                )
                Box(Modifier.width(1.dp).fillMaxSize().background(Color(0xFFEDEDED)))
                val card = selected
                if (card != null) {
                    ChatPane(
                        card = card,
                        history = historyOf(card.id),
                        input = input,
                        onInput = { input = it },
                        busy = busy,
                        error = error,
                        onSend = { send() },
                        onRegenerate = { send(regenerate = true) },
                        onContinue = { send(continueGen = true) },
                        onSummarize = { summarizeMemory() },
                        summarizing = summarizing,
                        deepThink = settings.deepThink,
                        webSearch = settings.webSearch,
                        onToggleThink = {
                            settings.deepThink = !settings.deepThink
                            settings.saveChatFlags()
                        },
                        onToggleSearch = {
                            settings.webSearch = !settings.webSearch
                            settings.saveChatFlags()
                        },
                        listState = listState,
                        modifier = Modifier.weight(1f),
                        onCopy = { copyToClipboard(it) },
                        onDeleteMessage = { index -> chat.removeAt(card.id, index) },
                    onSelectVariant = { index, variant ->
                        chat.selectVariant(card.id, index, variant)
                    },
                    onClearChat = { chat.clear(card.id) },
                        onSelectVariant = { index, variant ->
                            chat.selectVariant(card.id, index, variant)
                        },
                        onClearChat = { chat.clear(card.id) },
                    )
                } else {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text("左边选一个角色", color = Muted, fontSize = 12.sp)
                    }
                }
            }
        } else {
            val card = selected
            if (card == null) {
                ConversationPane(
                    conversations = conversations,
                    selectedId = null,
                    onBack = onBack,
                    onSelect = { selectedId = it },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                ChatPane(
                    card = card,
                    history = historyOf(card.id),
                    input = input,
                    onInput = { input = it },
                    busy = busy,
                    error = error,
                    onSend = { send() },
                    onRegenerate = { send(regenerate = true) },
                    onContinue = { send(continueGen = true) },
                    onSummarize = { summarizeMemory() },
                    summarizing = summarizing,
                    deepThink = settings.deepThink,
                    webSearch = settings.webSearch,
                    onToggleThink = {
                        settings.deepThink = !settings.deepThink
                        settings.saveChatFlags()
                    },
                    onToggleSearch = {
                        settings.webSearch = !settings.webSearch
                        settings.saveChatFlags()
                    },
                    listState = listState,
                    modifier = Modifier.fillMaxSize(),
                    onBack = { selectedId = null },
                    onCopy = { copyToClipboard(it) },
                    onDeleteMessage = { index -> chat.removeAt(card.id, index) },
                    onSelectVariant = { index, variant ->
                        chat.selectVariant(card.id, index, variant)
                    },
                    onClearChat = { chat.clear(card.id) },
                )
            }
        }
    }
}

@Composable
private fun ConversationPane(
    conversations: List<CharacterCard>,
    selectedId: String?,
    onBack: () -> Unit,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.padding(horizontal = 14.dp, vertical = 14.dp)) {
        Text(
            "返回",
            color = Muted,
            fontSize = 13.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable { onBack() }
                .padding(horizontal = 8.dp, vertical = 6.dp),
        )
        Spacer(Modifier.height(8.dp))
        Text("聊天", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(conversations) { card ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (card.id == selectedId) Color(0xFFF0F0F0) else Color.Transparent)
                        .clickable { onSelect(card.id) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CharacterAvatar(card, 42.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(card.name, color = Ink, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                        Text(
                            card.description.ifBlank { card.personality }.take(22),
                            color = Muted,
                            fontSize = 11.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CharacterAvatar(card: CharacterCard, size: androidx.compose.ui.unit.Dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(rgbFrom(card.avatarColor)),
        contentAlignment = Alignment.Center,
    ) {
        Text(card.avatar.ifBlank { "🌙" }, fontSize = (size.value * 0.42f).sp)
    }
}

private fun rgbFrom(hex: String): Color {
    val clean = hex.removePrefix("#")
    val value = clean.toLongOrNull(16) ?: 0x2A2E34
    return Color(0xFF000000 or value)
}

@Composable
private fun ChatPane(
    card: CharacterCard,
    history: List<StoredMessage>,
    input: String,
    onInput: (String) -> Unit,
    busy: Boolean,
    error: String?,
    onSend: () -> Unit,
    onRegenerate: () -> Unit,
    onContinue: () -> Unit,
    onSummarize: () -> Unit,
    summarizing: Boolean,
    deepThink: Boolean,
    webSearch: Boolean,
    onToggleThink: () -> Unit,
    onToggleSearch: () -> Unit,
    listState: androidx.compose.foundation.lazy.LazyListState,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    onCopy: (String) -> Unit = {},
    onDeleteMessage: (Int) -> Unit = {},
    onSelectVariant: (Int, Int) -> Unit = { _, _ -> },
    onClearChat: () -> Unit = {},
) {
    var menuIndex by remember { mutableStateOf<Int?>(null) }
    Column(modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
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
                Spacer(Modifier.width(6.dp))
            }
            CharacterAvatar(card, 28.dp)
            Spacer(Modifier.width(8.dp))
            Text(card.name, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            if (card.memory.isNotBlank()) {
                Spacer(Modifier.width(6.dp))
                Text("有记忆", color = Muted, fontSize = 9.5.sp)
            }
            Spacer(Modifier.weight(1f))
            Text(
                if (deepThink) "深度思考 · 开" else "深度思考",
                color = if (deepThink) Ink else Muted,
                fontSize = 11.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, if (deepThink) Ink else Color(0xFFE4E4E4), RoundedCornerShape(10.dp))
                    .clickable { onToggleThink() }
                    .padding(horizontal = 8.dp, vertical = 5.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                if (webSearch) "联网 · 开" else "联网",
                color = if (webSearch) Ink else Muted,
                fontSize = 11.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, if (webSearch) Ink else Color(0xFFE4E4E4), RoundedCornerShape(10.dp))
                    .clickable { onToggleSearch() }
                    .padding(horizontal = 8.dp, vertical = 5.dp),
            )
            Text(
                "清空",
                color = Muted,
                fontSize = 11.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onClearChat() }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                if (summarizing) "整理记忆…" else "记忆",
                color = Muted,
                fontSize = 11.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSummarize() }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                "继续",
                color = Muted,
                fontSize = 11.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onContinue() }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                "重新生成",
                color = Muted,
                fontSize = 11.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onRegenerate() }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(history) { index, msg ->
                val mine = msg.role == "user"
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
                ) {
                    if (!mine) {
                        CharacterAvatar(card, 26.dp)
                        Spacer(Modifier.width(6.dp))
                    }
                    Column(horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
                        Box(
                            Modifier
                                .widthIn(max = 520.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .pointerInput(index) {
                                    detectTapGestures(onLongPress = { menuIndex = index })
                                }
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
                        if (msg.variants.size > 1) {
                            Row(
                                Modifier.padding(top = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "‹",
                                    color = Muted,
                                    fontSize = 14.sp,
                                    modifier = Modifier
                                        .clickable {
                                            onSelectVariant(
                                                index,
                                                (msg.variantIndex - 1).coerceAtLeast(0),
                                            )
                                        }
                                        .padding(horizontal = 6.dp),
                                )
                                Text(
                                    "${msg.variantIndex + 1}/${msg.variants.size}",
                                    color = Muted,
                                    fontSize = 10.sp,
                                )
                                Text(
                                    "›",
                                    color = Muted,
                                    fontSize = 14.sp,
                                    modifier = Modifier
                                        .clickable {
                                            onSelectVariant(
                                                index,
                                                (msg.variantIndex + 1)
                                                    .coerceAtMost(msg.variants.size - 1),
                                            )
                                        }
                                        .padding(horizontal = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        error?.let {
            Text(it, color = Color(0xFFB3261E), fontSize = 11.sp, modifier = Modifier.padding(vertical = 6.dp))
        }
        menuIndex?.let { index ->
            val msg = history.getOrNull(index)
            if (msg != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White)
                        .border(1.dp, Color(0xFFEDEDED), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "复制",
                        color = Ink,
                        fontSize = 12.sp,
                        modifier = Modifier.clickable {
                            onCopy(msg.text)
                            menuIndex = null
                        },
                    )
                    Text(
                        "删除这条",
                        color = Color(0xFFB3261E),
                        fontSize = 12.sp,
                        modifier = Modifier.clickable {
                            onDeleteMessage(index)
                            menuIndex = null
                        },
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        "关闭",
                        color = Muted,
                        fontSize = 11.sp,
                        modifier = Modifier.clickable { menuIndex = null },
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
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
                    .clip(RoundedCornerShape(22.dp))
                    .background(Ink)
                    .clickable { onSend() }
                    .padding(horizontal = 18.dp, vertical = 13.dp),
            ) {
                Text("发送", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}
