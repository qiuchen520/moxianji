package dev.ink.moxianji

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ink.moxianji.domain.ChatRepository
import dev.ink.moxianji.domain.PromptLayering
import dev.ink.moxianji.domain.Slice
import dev.ink.moxianji.domain.StoredMessage
import dev.ink.moxianji.domain.TextSlicing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 选中了一个聊天：私聊是某个角色，群聊是某个群。 */
private data class OpenChat(
    val key: String,      // 会话 ID（群聊是 g:<id>）
    val title: String,
    val avatar: String,
    val avatarColor: String,
    val group: GroupChat?, // null = 私聊
    val card: CharacterCard?,
)

@Composable
fun ChatScreen(
    settings: AppSettings,
    tavern: TavernStore,
    chat: ChatRepository,
    onBack: () -> Unit,
    initialCharacterId: String? = null,
) {
    val allMessages by chat.state.collectAsState()
    var selectedKey by remember { mutableStateOf(initialCharacterId) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var input by remember { mutableStateOf("") }
    var job by remember { mutableStateOf<Job?>(null) }
    var summarizing by remember { mutableStateOf(false) }
    var newGroupOpen by remember { mutableStateOf(false) }
    val loreHits = remember { mutableStateMapOf<String, List<String>>() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    fun historyOf(key: String?): List<StoredMessage> =
        if (key == null) emptyList() else allMessages[key] ?: emptyList()

    val open: OpenChat? = remember(selectedKey, tavern.characters.toList(), tavern.groups.toList()) {
        val key = selectedKey ?: return@remember null
        if (key.startsWith("g:")) {
            val group = tavern.groups.firstOrNull { "g:${it.id}" == key } ?: return@remember null
            OpenChat(key, group.name, "👥", "3A4250", group, null)
        } else {
            val card = tavern.characters.firstOrNull { it.id == key } ?: return@remember null
            OpenChat(key, card.name, card.avatar, card.avatarColor, null, card)
        }
    }

    // 切换会话：取消上一个请求、清空输入与错误，杜绝串台
    LaunchedEffect(selectedKey) {
        job?.cancel()
        busy = false
        error = null
        input = ""
    }
    // 恢复历史；空会话补开场白
    LaunchedEffect(selectedKey) {
        val current = open ?: return@LaunchedEffect
        chat.messages(current.key)
        if (historyOf(current.key).isEmpty()) {
            val greeting = current.card?.firstMes
                ?: current.group?.greeting
                ?: current.card?.alternateGreetings?.firstOrNull()
                ?: ""
            if (greeting.isNotBlank()) {
                chat.append(current.key, StoredMessage("assistant", greeting, speaker = current.card?.name ?: ""))
            }
        }
    }
    LaunchedEffect(selectedKey, historyOf(selectedKey).size) {
        val history = historyOf(selectedKey)
        if (history.isNotEmpty()) listState.animateScrollToItem(history.lastIndex)
    }

    fun send(regenerate: Boolean = false, continueGen: Boolean = false) {
        val current = open ?: return
        if (busy) return
        var previousVariant: StoredMessage? = null
        if (regenerate) {
            val history = chat.messages(current.key)
            if (history.isNotEmpty() && history.last().role == "assistant") {
                previousVariant = history.last()
                chat.removeLast(current.key)
            }
        } else if (!continueGen) {
            val text = input.trim()
            if (text.isEmpty()) return
            input = ""
            chat.append(current.key, StoredMessage("user", text))
        }
        error = null
        if (!settings.ready) {
            chat.append(current.key, StoredMessage("assistant", "先去「API」应用里填好接口地址、密钥和模型。"))
            return
        }
        val preset = run {
            val presetId = current.card?.presetId ?: current.group?.presetId
            tavern.presets.firstOrNull { it.id == presetId } ?: tavern.presets.firstOrNull()
        }
        val historyNow = chat.messages(current.key)
        val members = current.group?.memberIds
            ?.mapNotNull { id -> tavern.characters.firstOrNull { it.id == id } }
            ?: emptyList()

        val systemLayers = if (current.group != null) {
            groupLayers(current.group, members, preset, settings.userName)
        } else {
            PromptLayering.baseBlocks(
                current.card ?: return,
                preset,
                settings.userName,
            )
        }
        // 群聊用第一个成员绑定的世界书
        val loreBookId = current.card?.lorebookId ?: members.firstOrNull()?.lorebookId
        val lore = PromptLayering.loreEntries(
            book = tavern.lorebooks.firstOrNull { it.id == loreBookId },
            recentText = historyNow.takeLast(8).joinToString("\n") { it.text },
            char = current.title,
            user = settings.userName,
        )
        loreHits[current.key] = lore.map { it.label }
        val historyTurns = historyNow.map { msg ->
            if (current.group != null && msg.role == "assistant" && msg.speaker.isNotBlank()) {
                ChatTurn("assistant", "${msg.speaker}：${msg.text}")
            } else {
                // 旁白在提示词里照样算助手说的话
                ChatTurn(if (msg.role == "narrator") "assistant" else msg.role, msg.text)
            }
        } + if (continueGen) listOf(ChatTurn("user", "（接着上一句继续往下写，不要重复已经说过的内容）")) else emptyList()
        val messages = PromptLayering.build(systemLayers, lore, historyTurns)
        val model = current.card?.model?.ifBlank { settings.model } ?: settings.model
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
        chat.append(current.key, StoredMessage("assistant", ""))
        var ticks = 0
        val isGroup = current.group != null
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
                        val clean = PromptLayering.applyRegex(full, tavern.regexes.toList())
                        ticks += 1
                        chat.updateLast(current.key, clean, persistNow = ticks % 4 == 0)
                    },
                )
                val finalText = chat.messages(current.key).lastOrNull()?.text.orEmpty()
                val cleaned = PromptLayering.applyRegex(finalText, tavern.regexes.toList())
                val parts = TextSlicing.sliceReply(
                    text = cleaned,
                    members = if (isGroup) members.map { it.name } else emptyList(),
                    maxBubbles = settings.bubbleCount.coerceIn(1, 5),
                    fallbackSpeaker = if (isGroup) "群友" else "",
                ).ifEmpty { listOf(Slice("", "……")) }
                val previous = previousVariant
                if (previous != null) {
                    chat.removeLast(current.key)
                    val variants = (previous.variants.ifEmpty { listOf(previous.text) }) +
                        parts.joinToString("\n") { it.text }
                    chat.appendWithVariants(
                        current.key, "assistant", variants, variants.lastIndex, speaker = previous.speaker,
                    )
                    chat.flush(current.key)
                    return@launch
                }
                chat.replace(
                    current.key,
                    chat.messages(current.key).dropLast(1) + parts.first().toStored(),
                )
                chat.flush(current.key)
                for (part in parts.drop(1)) {
                    delay(settings.bubbleDelay.toLong() + part.text.length * 4L)
                    chat.append(current.key, part.toStored())
                }
            } catch (cancel: CancellationException) {
                chat.flush(current.key)
                throw cancel
            } catch (e: Exception) {
                error = e.message ?: "请求失败"
                val history = chat.messages(current.key)
                if (history.isNotEmpty() && history.last().role == "assistant" && history.last().text.isBlank()) {
                    chat.removeLast(current.key)
                }
                chat.flush(current.key)
            } finally {
                busy = false
            }
        }
    }

    fun summarizeMemory() {
        val current = open ?: return
        if (summarizing) return
        val history = chat.messages(current.key)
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
            val who = if (it.role == "user") settings.userName.ifBlank { "我" }
            else it.speaker.ifBlank { current.title }
            "$who：${it.text}"
        }
        val body = chatRequestBodyRaw(
            model = settings.model,
            messages = listOf(
                ChatTurn(
                    "system",
                    "把下面的对话压缩成 200 字以内的长期记忆，只保留发生过的事、关系变化和设定，"
                        + "不要客套话，用第三人称。",
                ),
                ChatTurn("user", transcript),
            ),
            maxTokens = 400,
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
                    current.card?.let { tavern.updateCharacter(it.copy(memory = summary)) }
                }
            } catch (e: Exception) {
                error = e.message ?: "总结失败"
            } finally {
                summarizing = false
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Wallpaper)) {
        val wide = maxWidth > 720.dp
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                ConversationPane(
                    tavern = tavern,
                    allMessages = allMessages,
                    selectedKey = selectedKey,
                    onBack = onBack,
                    onSelect = { selectedKey = it },
                    onNewGroup = { newGroupOpen = true },
                    modifier = Modifier.width(300.dp),
                )
                Box(Modifier.width(1.dp).fillMaxSize().background(Color(0xFFEDEDED)))
                if (open != null) {
                    ChatPane(
                        open = open,
                        history = historyOf(open.key),
                        input = input,
                        onInput = { input = it },
                        busy = busy,
                        error = error,
                        summarizing = summarizing,
                        settings = settings,
                        onSend = { send() },
                        onRegenerate = { send(regenerate = true) },
                        onContinue = { send(continueGen = true) },
                        onSummarize = { summarizeMemory() },
                        onToggleThink = {
                            settings.deepThink = !settings.deepThink
                            settings.saveChatFlags()
                        },
                        onToggleSearch = {
                            settings.webSearch = !settings.webSearch
                            settings.saveChatFlags()
                        },
                        listState = listState,
                        onCopy = { copyToClipboard(it) },
                        onDeleteMessage = { index -> chat.removeAt(open.key, index) },
                        onSelectVariant = { index, variant ->
                            chat.selectVariant(open.key, index, variant)
                        },
                        onClearChat = { chat.clear(open.key) },
                        loreHits = loreHits[open.key].orEmpty(),
                        onRenameGroup = { name -> open.group?.let { tavern.renameGroup(it.id, name) } },
                        onDeleteGroup = {
                            open.group?.let { group ->
                                chat.clear(open.key)
                                tavern.removeGroup(group.id)
                                selectedKey = null
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text("左边选一个角色或群聊", color = Muted, fontSize = 12.sp)
                    }
                }
            }
        } else if (open == null) {
            ConversationPane(
                tavern = tavern,
                allMessages = allMessages,
                selectedKey = null,
                onBack = onBack,
                onSelect = { selectedKey = it },
                onNewGroup = { newGroupOpen = true },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            ChatPane(
                open = open,
                history = historyOf(open.key),
                input = input,
                onInput = { input = it },
                busy = busy,
                error = error,
                summarizing = summarizing,
                settings = settings,
                onSend = { send() },
                onRegenerate = { send(regenerate = true) },
                onContinue = { send(continueGen = true) },
                onSummarize = { summarizeMemory() },
                onToggleThink = {
                    settings.deepThink = !settings.deepThink
                    settings.saveChatFlags()
                },
                onToggleSearch = {
                    settings.webSearch = !settings.webSearch
                    settings.saveChatFlags()
                },
                listState = listState,
                onCopy = { copyToClipboard(it) },
                onDeleteMessage = { index -> chat.removeAt(open.key, index) },
                onSelectVariant = { index, variant ->
                    chat.selectVariant(open.key, index, variant)
                },
                onClearChat = { chat.clear(open.key) },
                loreHits = loreHits[open.key].orEmpty(),
                onRenameGroup = { name -> open.group?.let { tavern.renameGroup(it.id, name) } },
                onDeleteGroup = {
                    open.group?.let { group ->
                        chat.clear(open.key)
                        tavern.removeGroup(group.id)
                        selectedKey = null
                    }
                },
                modifier = Modifier.fillMaxSize(),
                onBack = { selectedKey = null },
            )
        }
    }

    if (newGroupOpen) {
        NewGroupDialog(
            characters = tavern.characters.toList(),
            onClose = { newGroupOpen = false },
            onCreate = { name, members ->
                val group = tavern.addGroup(name, members)
                selectedKey = "g:${group.id}"
                newGroupOpen = false
            },
        )
    }
}

/** 群聊提示词：所有成员的人设 + 只由一人回复的格式约束。 */
private fun groupLayers(
    group: GroupChat,
    members: List<CharacterCard>,
    preset: Preset?,
    userName: String,
): List<dev.ink.moxianji.domain.LayeredMessage> {
    val who = members.joinToString("、") { it.name }
    val blocks = buildString {
        append("这是一个群聊「${group.name}」，成员：$who。")
        append("用户名字是 ${userName.ifBlank { "我" }}。")
        append("你要扮演其中一位成员，用「名字：内容」的格式回复一句，只发这一条，不要旁白解释。")
        append("每次可以换不同成员说话，但只选一个。")
        members.forEach { member ->
            append("\n\n【${member.name}】")
            if (member.description.isNotBlank()) append("设定：${member.description}")
            if (member.personality.isNotBlank()) append("性格：${member.personality}")
            if (member.memory.isNotBlank()) append("记忆：${member.memory}")
        }
    }
    val list = mutableListOf(dev.ink.moxianji.domain.LayeredMessage(999, 0, "system", blocks))
    preset?.prompts?.filter { it.enabled }?.forEach { block ->
        list.add(
            dev.ink.moxianji.domain.LayeredMessage(
                depth = block.depth.coerceAtLeast(0),
                order = block.order,
                role = block.role.ifBlank { "system" },
                content = block.content,
            ),
        )
    }
    return list
}

private fun Slice.toStored(): StoredMessage =
    if (narration) StoredMessage("narrator", text) else StoredMessage("assistant", text, speaker = speaker)

@Composable
private fun ConversationPane(
    tavern: TavernStore,
    allMessages: Map<String, List<StoredMessage>>,
    selectedKey: String?,
    onBack: () -> Unit,
    onSelect: (String) -> Unit,
    onNewGroup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.padding(horizontal = 14.dp, vertical = 14.dp)) {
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
            Spacer(Modifier.weight(1f))
            Text(
                "＋ 群聊",
                color = Muted,
                fontSize = 11.5.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, Color(0xFFE4E4E4), RoundedCornerShape(10.dp))
                    .clickable { onNewGroup() }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text("聊天", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(tavern.groups.toList()) { group ->
                val key = "g:${group.id}"
                val last = allMessages[key]?.lastOrNull()
                ConversationRow(
                    title = group.name,
                    subtitle = last?.text?.replace('\n', ' ')?.take(22) ?: "群聊",
                    avatar = "👥",
                    color = "3A4250",
                    time = fmtClock(last?.ts ?: 0),
                    selected = key == selectedKey,
                    onClick = { onSelect(key) },
                )
            }
            items(tavern.characters.toList()) { card ->
                val last = allMessages[card.id]?.lastOrNull()
                ConversationRow(
                    title = card.name,
                    subtitle = last?.let { msg ->
                        (if (msg.role == "user") "我：" else "") + msg.text.replace('\n', ' ')
                    }?.take(22) ?: card.description.ifBlank { card.personality }.take(22),
                    avatar = card.avatar,
                    color = card.avatarColor,
                    time = fmtClock(last?.ts ?: 0),
                    selected = card.id == selectedKey,
                    onClick = { onSelect(card.id) },
                )
            }
        }
    }
}

@Composable
private fun ConversationRow(
    title: String,
    subtitle: String,
    avatar: String,
    color: String,
    selected: Boolean,
    time: String = "",
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) Color(0xFFF0F0F0) else Color.Transparent)
            .clickable { onClick() }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(avatar, color, 42.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = Muted, fontSize = 11.sp, maxLines = 1)
        }
        if (time.isNotEmpty()) {
            Text(time, color = Muted.copy(alpha = 0.8f), fontSize = 9.5.sp)
        }
    }
}

@Composable
private fun Avatar(emoji: String, colorHex: String, size: Dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(rgbFrom(colorHex)),
        contentAlignment = Alignment.Center,
    ) {
        Text(emoji.ifBlank { "🌙" }, fontSize = (size.value * 0.42f).sp)
    }
}

private fun rgbFrom(hex: String): Color {
    val clean = hex.removePrefix("#")
    val value = clean.toLongOrNull(16) ?: 0x2A2E34
    return Color(0xFF000000 or value)
}

@Composable
private fun ChatPane(
    open: OpenChat,
    history: List<StoredMessage>,
    input: String,
    onInput: (String) -> Unit,
    busy: Boolean,
    error: String?,
    summarizing: Boolean,
    settings: AppSettings,
    onSend: () -> Unit,
    onRegenerate: () -> Unit,
    onContinue: () -> Unit,
    onSummarize: () -> Unit,
    onToggleThink: () -> Unit,
    onToggleSearch: () -> Unit,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onCopy: (String) -> Unit,
    onDeleteMessage: (Int) -> Unit,
    onSelectVariant: (Int, Int) -> Unit,
    onClearChat: () -> Unit,
    loreHits: List<String>,
    onRenameGroup: (String) -> Unit,
    onDeleteGroup: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    var menuIndex by remember { mutableStateOf<Int?>(null) }
    var showLore by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var renameText by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    LaunchedEffect(open.key) {
        showLore = false
        renaming = false
        confirmDelete = false
    }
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
            Avatar(open.avatar, open.avatarColor, 28.dp)
            Spacer(Modifier.width(8.dp))
            if (renaming) {
                Box(
                    Modifier
                        .width(150.dp)
                        .height(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White)
                        .border(1.dp, Color(0xFFE8E8E8), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    BasicTextField(
                        value = renameText,
                        onValueChange = { renameText = it },
                        textStyle = TextStyle(color = Ink, fontSize = 13.sp),
                        cursorBrush = SolidColor(Ink),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    "保存",
                    color = Ink,
                    fontSize = 11.5.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color(0xFFF0F0F0))
                        .clickable {
                            if (renameText.isNotBlank()) onRenameGroup(renameText.trim())
                            renaming = false
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
                Spacer(Modifier.weight(1f))
            } else {
                Text(open.title, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.width(6.dp))
                Text(
                    if (open.group != null) "群聊" else if (open.card?.memory?.isNotBlank() == true) "有记忆" else "",
                    color = Muted,
                    fontSize = 9.5.sp,
                )
                Spacer(Modifier.weight(1f))
            }
            SmallChip(if (settings.deepThink) "深度思考·开" else "深度思考", settings.deepThink, onToggleThink)
            Spacer(Modifier.width(4.dp))
            SmallChip(if (settings.webSearch) "联网·开" else "联网", settings.webSearch, onToggleSearch)
        }
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (loreHits.isNotEmpty()) {
                SmallChip("设定命中 ${loreHits.size}", showLore, { showLore = !showLore })
                Spacer(Modifier.width(4.dp))
            }
            SmallChip(if (summarizing) "整理记忆…" else "记忆", false, onSummarize, enabled = !summarizing)
            Spacer(Modifier.width(4.dp))
            SmallChip("继续", false, onContinue)
            Spacer(Modifier.width(4.dp))
            SmallChip("重新生成", false, onRegenerate)
            Spacer(Modifier.width(4.dp))
            SmallChip("清空", false, onClearChat)
        }
        if (open.group != null) {
            Spacer(Modifier.height(4.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (confirmDelete) {
                    Text("确认解散这个群？", color = Color(0xFFB3261E), fontSize = 11.sp)
                    Spacer(Modifier.width(8.dp))
                    SmallChip("确认", true, onDeleteGroup)
                    Spacer(Modifier.width(4.dp))
                    SmallChip("取消", false, { confirmDelete = false })
                } else {
                    SmallChip("改名", false, {
                        renameText = open.title
                        renaming = true
                    })
                    Spacer(Modifier.width(4.dp))
                    SmallChip("解散群聊", false, { confirmDelete = true })
                }
            }
        }
        if (showLore) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White)
                    .border(1.dp, Color(0xFFEDEDED), RoundedCornerShape(12.dp))
                    .padding(10.dp),
            ) {
                Text("这次请求用到的世界书设定", color = Muted, fontSize = 10.sp)
                loreHits.forEach {
                    Text(it, color = Ink, fontSize = 11.5.sp, modifier = Modifier.padding(top = 3.dp))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(history) { index, msg ->
                val previousDay = history.getOrNull(index - 1)?.let { fmtDay(it.ts) }.orEmpty()
                val thisDay = fmtDay(msg.ts)
                Column {
                    if (thisDay.isNotEmpty() && thisDay != previousDay) {
                        Text(
                            thisDay,
                            color = Muted,
                            fontSize = 10.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        )
                    }
                    MessageRow(
                        open = open,
                        msg = msg,
                        index = index,
                        onLongPress = { menuIndex = index },
                        onSelectVariant = onSelectVariant,
                    )
                }
            }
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
                    Text("复制", color = Ink, fontSize = 12.sp, modifier = Modifier.clickable {
                        onCopy(msg.text)
                        menuIndex = null
                    })
                    Text("删除这条", color = Color(0xFFB3261E), fontSize = 12.sp, modifier = Modifier.clickable {
                        onDeleteMessage(index)
                        menuIndex = null
                    })
                    Spacer(Modifier.weight(1f))
                    Text("关闭", color = Muted, fontSize = 11.sp, modifier = Modifier.clickable { menuIndex = null })
                }
                Spacer(Modifier.height(6.dp))
            }
        }
        error?.let {
            Text(it, color = Color(0xFFB3261E), fontSize = 11.sp, modifier = Modifier.padding(vertical = 6.dp))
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
                            Text(
                                if (open.group != null) "在群里说点什么…" else "发消息…",
                                color = Muted.copy(alpha = 0.6f),
                                fontSize = 13.5.sp,
                            )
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

@Composable
private fun SmallChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    Text(
        text,
        color = if (selected) Ink else Muted,
        fontSize = 11.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, if (selected) Ink else Color(0xFFE4E4E4), RoundedCornerShape(10.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 8.dp, vertical = 5.dp),
    )
}

@Composable
private fun MessageRow(
    open: OpenChat,
    msg: StoredMessage,
    index: Int,
    onLongPress: () -> Unit,
    onSelectVariant: (Int, Int) -> Unit,
) {
    if (msg.role == "narrator") {
        Text(
            msg.text,
            color = Muted,
            fontSize = 11.5.sp,
            fontStyle = FontStyle.Italic,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(index) { detectTapGestures(onLongPress = { onLongPress() }) }
                .padding(horizontal = 28.dp, vertical = 2.dp),
        )
        return
    }
    val mine = msg.role == "user"
    val showSpeaker = !mine && open.group != null && msg.speaker.isNotBlank()
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
    ) {
        if (!mine && open.group == null) {
            Avatar(open.avatar, open.avatarColor, 26.dp)
            Spacer(Modifier.width(6.dp))
        }
        Column(horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
            if (showSpeaker) {
                Text(msg.speaker, color = Muted, fontSize = 10.sp, modifier = Modifier.padding(bottom = 2.dp))
            }
            Box(
                Modifier
                    .widthIn(max = 520.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .pointerInput(index) { detectTapGestures(onLongPress = { onLongPress() }) }
                    .background(if (mine) Ink else Color.White)
                    .border(1.dp, if (mine) Ink else Color(0xFFEDEDED), RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text(msg.text, color = if (mine) Color.White else Ink, fontSize = 13.5.sp)
            }
            val clock = fmtClock(msg.ts)
            if (msg.variants.size > 1 || clock.isNotEmpty()) {
                Row(Modifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (msg.variants.size > 1) {
                        Text("‹", color = Muted, fontSize = 14.sp, modifier = Modifier
                            .clickable { onSelectVariant(index, (msg.variantIndex - 1).coerceAtLeast(0)) }
                            .padding(horizontal = 6.dp))
                        Text("${msg.variantIndex + 1}/${msg.variants.size}", color = Muted, fontSize = 10.sp)
                        Text("›", color = Muted, fontSize = 14.sp, modifier = Modifier
                            .clickable {
                                onSelectVariant(index, (msg.variantIndex + 1).coerceAtMost(msg.variants.size - 1))
                            }
                            .padding(horizontal = 6.dp))
                    }
                    if (clock.isNotEmpty()) {
                        Text(
                            clock,
                            color = Muted.copy(alpha = 0.8f),
                            fontSize = 9.sp,
                            modifier = Modifier.padding(start = if (msg.variants.size > 1) 6.dp else 0.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NewGroupDialog(
    characters: List<CharacterCard>,
    onClose: () -> Unit,
    onCreate: (String, List<String>) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    val picked = remember { mutableStateOf(setOf<String>()) }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x3316181B))
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                }
            }
            .clickable { onClose() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .widthIn(max = 460.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color.White)
                .border(1.dp, Color(0xFFEDEDED), RoundedCornerShape(24.dp))
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                        } while (event.changes.any { it.pressed })
                    }
                }
                .padding(18.dp),
        ) {
            Text("新建群聊", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFF7F7F7))
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                BasicTextField(
                    value = name,
                    onValueChange = { name = it },
                    textStyle = TextStyle(color = Ink, fontSize = 13.sp),
                    cursorBrush = SolidColor(Ink),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        if (name.isEmpty()) Text("群名", color = Muted.copy(alpha = 0.6f), fontSize = 12.5.sp)
                        inner()
                    },
                )
            }
            Spacer(Modifier.height(10.dp))
            Text("选成员", color = Muted, fontSize = 10.5.sp)
            Spacer(Modifier.height(6.dp))
            Column(Modifier.height(220.dp)) {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(characters) { card ->
                        val on = picked.value.contains(card.id)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (on) Color(0xFFF0F0F0) else Color.Transparent)
                                .clickable {
                                    picked.value = if (on) picked.value - card.id else picked.value + card.id
                                }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Avatar(card.avatar, card.avatarColor, 30.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(card.name, color = Ink, fontSize = 12.5.sp)
                            Spacer(Modifier.weight(1f))
                            Text(if (on) "已选" else "", color = Muted, fontSize = 10.5.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "创建",
                    color = Color.White,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (picked.value.size >= 2) Ink else Color(0xFFB9B9B9))
                        .clickable(enabled = picked.value.size >= 2) {
                            onCreate(name, picked.value.toList())
                        }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                )
                Text(
                    "至少选 2 个角色",
                    color = Muted,
                    fontSize = 10.5.sp,
                    modifier = Modifier.padding(vertical = 10.dp),
                )
            }
        }
    }
}
