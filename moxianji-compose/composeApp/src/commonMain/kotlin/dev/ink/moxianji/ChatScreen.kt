package dev.ink.moxianji

// 聊天页：结构照 QQ（会话列表/气泡分组/底部输入条），配色照 Chirp 的设计系统

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.text.style.TextOverflow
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
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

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

    // 切换会话：取消上一个请求、清空输入与错误，杜绝串台；空会话补开场白
    LaunchedEffect(selectedKey) {
        job?.cancel()
        busy = false
        error = null
        input = ""
        val current = open ?: return@LaunchedEffect
        // 用仓储的同步读取判空：读 allMessages（Compose 状态）会晚一拍，导致每次进会话都再补一条开场白
        if (chat.messages(current.key).isEmpty()) {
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
                        MiuixText(
                            "左边选一个角色或群聊",
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onBackgroundVariant,
                        )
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
    var query by remember { mutableStateOf("") }
    val groups = tavern.groups.toList()
    val characters = tavern.characters.toList()
    Column(modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MxBackButton(onBack)
            Spacer(Modifier.width(12.dp))
            MiuixText(
                "消息",
                style = MiuixTheme.textStyles.title1,
                modifier = Modifier.weight(1f),
            )
            TextButton(text = "＋", onClick = onNewGroup)
        }
        // QQ 顶部搜索条
        TextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            label = "搜索",
            useLabelAsPlaceholder = true,
            singleLine = true,
            cornerRadius = 18.dp,
            backgroundColor = MiuixTheme.colorScheme.secondaryContainer,
        )
        Spacer(Modifier.height(6.dp))
        LazyColumn(Modifier.fillMaxSize()) {
            items(groups.filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }) { group ->
                val key = "g:${group.id}"
                val last = allMessages[key]?.lastOrNull()
                ConversationRow(
                    title = group.name,
                    subtitle = last?.text?.replace('\n', ' ')?.take(60) ?: "群聊",
                    avatar = "👥",
                    color = "3A4250",
                    time = fmtClock(last?.ts ?: 0),
                    onClick = { onSelect(key) },
                )
                RowDivider()
            }
            items(
                characters.filter {
                    query.isBlank() ||
                        it.name.contains(query, ignoreCase = true) ||
                        it.description.contains(query, ignoreCase = true)
                },
            ) { card ->
                val last = allMessages[card.id]?.lastOrNull()
                ConversationRow(
                    title = card.name,
                    subtitle = last?.let { msg ->
                        (if (msg.role == "user") "我：" else "") + msg.text.replace('\n', ' ')
                    }?.take(60) ?: card.description.ifBlank { card.personality }.take(60),
                    avatar = card.avatar,
                    color = card.avatarColor,
                    time = fmtClock(last?.ts ?: 0),
                    onClick = { onSelect(card.id) },
                )
                RowDivider()
            }
        }
    }
}

@Composable
private fun RowDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = 74.dp)
            .height(1.dp)
            .background(MiuixTheme.colorScheme.dividerLine),
    )
}

/** QQ 风会话行：头像 48 + 名字/最后一条（单行省略）+ 右上时间，平铺不带卡片。 */
@Composable
private fun ConversationRow(
    title: String,
    subtitle: String,
    avatar: String,
    color: String,
    time: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(avatar, color, 48.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MiuixText(
                    title,
                    style = MiuixTheme.textStyles.body1,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.weight(1f))
                if (time.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    MiuixText(
                        time,
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onBackgroundVariant,
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            MiuixText(
                subtitle,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onBackgroundVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Avatar(emoji: String, colorHex: String, size: Dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(rgbFrom(colorHex)),
        contentAlignment = Alignment.Center,
    ) {
        MiuixText(emoji.ifBlank { "🌙" }, fontSize = (size.value * 0.42f).sp)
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
    var actionsOpen by remember { mutableStateOf(false) }
    LaunchedEffect(open.key) {
        showLore = false
        renaming = false
        confirmDelete = false
        actionsOpen = false
        menuIndex = null
    }
    Column(modifier.fillMaxSize().background(MiuixTheme.colorScheme.background)) {
        // 头部：返回 + 头像 + 名字/状态 + 更多
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                MxBackButton(onBack)
                Spacer(Modifier.width(10.dp))
            }
            Avatar(open.avatar, open.avatarColor, 38.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                MiuixText(
                    open.title,
                    style = MiuixTheme.textStyles.title2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (open.group == null) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF34C759)))
                        Spacer(Modifier.width(5.dp))
                    }
                    MiuixText(
                        when {
                            open.group != null -> "群聊 · ${open.group.memberIds.size} 人"
                            open.card?.memory?.isNotBlank() == true -> "在线 · 有记忆"
                            else -> "在线"
                        },
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onBackgroundVariant,
                    )
                }
            }
            TextButton(text = "⋯", onClick = { actionsOpen = !actionsOpen })
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(MiuixTheme.colorScheme.dividerLine))
        if (renaming) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    modifier = Modifier.weight(1f),
                    label = "群名",
                    useLabelAsPlaceholder = true,
                    singleLine = true,
                    cornerRadius = 16.dp,
                )
                Spacer(Modifier.width(8.dp))
                MxButton("保存") {
                    if (renameText.isNotBlank()) onRenameGroup(renameText.trim())
                    renaming = false
                }
            }
        }
        if (showLore && loreHits.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                cornerRadius = 14.dp,
            ) {
                Column(Modifier.padding(14.dp)) {
                    MiuixText(
                        "这次请求用到的世界书设定",
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onBackgroundVariant,
                    )
                    loreHits.forEach {
                        MiuixText(it, style = MiuixTheme.textStyles.body2, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
        // 消息区：同一个人连着发的几条贴在一起，换人/换天才拉开；日期居中胶囊
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        ) {
            itemsIndexed(history) { index, msg ->
                val prev = history.getOrNull(index - 1)
                val day = fmtDay(msg.ts)
                val prevDay = prev?.let { fmtDay(it.ts) }.orEmpty()
                if (day.isNotEmpty() && day != prevDay) {
                    DayChip(day)
                }
                val sameSpeaker = prev != null &&
                    prev.role == msg.role &&
                    prev.speaker == msg.speaker &&
                    msg.ts - prev.ts < 120_000L &&
                    day == prevDay
                val topPad = when {
                    prev == null || day != prevDay -> 0.dp
                    sameSpeaker -> 3.dp
                    else -> 12.dp
                }
                MessageRow(
                    open = open,
                    msg = msg,
                    index = index,
                    topPad = topPad,
                    showAvatar = prev == null ||
                        prev.role != msg.role ||
                        prev.speaker != msg.speaker ||
                        day != prevDay,
                    showTime = !sameSpeaker,
                    onLongPress = { menuIndex = index },
                    onSelectVariant = onSelectVariant,
                )
            }
        }
        if (actionsOpen) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                cornerRadius = 16.dp,
                insideMargin = PaddingValues(12.dp),
            ) {
                Column {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MxChip("记忆", false, enabled = !summarizing) { onSummarize() }
                        Spacer(Modifier.width(6.dp))
                        MxChip("继续", false) { onContinue() }
                        Spacer(Modifier.width(6.dp))
                        MxChip("重新生成", false) { onRegenerate() }
                        Spacer(Modifier.width(6.dp))
                        MxChip("清空", false) { onClearChat() }
                        Spacer(Modifier.width(6.dp))
                        MxChip("思考", settings.deepThink) { onToggleThink() }
                        Spacer(Modifier.width(6.dp))
                        MxChip("联网", settings.webSearch) { onToggleSearch() }
                        if (loreHits.isNotEmpty()) {
                            Spacer(Modifier.width(6.dp))
                            MxChip("设定命中 ${loreHits.size}", showLore) { showLore = !showLore }
                        }
                    }
                    if (open.group != null) {
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (confirmDelete) {
                                MxChip("确认解散", true) { onDeleteGroup() }
                                Spacer(Modifier.width(6.dp))
                                MxChip("取消", false) { confirmDelete = false }
                            } else {
                                MxChip("改名", false) {
                                    renameText = open.title
                                    renaming = true
                                }
                                Spacer(Modifier.width(6.dp))
                                MxChip("解散群聊", false) { confirmDelete = true }
                            }
                        }
                    }
                }
            }
        }
        menuIndex?.let { index ->
            val msg = history.getOrNull(index)
            if (msg != null) {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                    cornerRadius = 14.dp,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(text = "复制", onClick = {
                            onCopy(msg.text)
                            menuIndex = null
                        })
                        TextButton(
                            text = "删除这条",
                            colors = ButtonDefaults.textButtonColors(
                                textColor = MiuixTheme.colorScheme.error,
                            ),
                            onClick = {
                                onDeleteMessage(index)
                                menuIndex = null
                            },
                        )
                        Spacer(Modifier.weight(1f))
                        TextButton(text = "关闭", onClick = { menuIndex = null })
                    }
                }
            }
        }
        error?.let {
            MiuixText(
                it,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            )
        }
        // 底部输入条：左「＋」功能、中间输入、右边发送
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MxCircleButton("＋", onClick = { actionsOpen = !actionsOpen })
            Spacer(Modifier.width(8.dp))
            TextField(
                value = input,
                onValueChange = onInput,
                modifier = Modifier.weight(1f),
                label = if (open.group != null) "在群里说点什么…" else "发消息…",
                useLabelAsPlaceholder = true,
                singleLine = true,
                cornerRadius = 22.dp,
            )
            Spacer(Modifier.width(10.dp))
            Button(
                onClick = onSend,
                enabled = !busy,
                cornerRadius = 20.dp,
                minWidth = 72.dp,
                minHeight = 44.dp,
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) {
                MiuixText("发送", style = MiuixTheme.textStyles.body2)
            }
        }
    }
}

/** 聊天里居中的日期胶囊。 */
@Composable
private fun DayChip(day: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
        Surface(
            shape = RoundedCornerShape(9.dp),
            color = Color.Black.copy(alpha = 0.05f),
        ) {
            MiuixText(
                day,
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onBackgroundVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun MessageRow(
    open: OpenChat,
    msg: StoredMessage,
    index: Int,
    topPad: Dp,
    showAvatar: Boolean,
    showTime: Boolean,
    onLongPress: () -> Unit,
    onSelectVariant: (Int, Int) -> Unit,
) {
    if (msg.role == "narrator") {
        MiuixText(
            msg.text,
            style = MiuixTheme.textStyles.footnote1,
            fontStyle = FontStyle.Italic,
            textAlign = TextAlign.Center,
            color = MiuixTheme.colorScheme.onBackgroundVariant,
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(index) { detectTapGestures(onLongPress = { onLongPress() }) }
                .padding(horizontal = 24.dp, vertical = 4.dp),
        )
        return
    }
    val mine = msg.role == "user"
    val showSpeaker = !mine && open.group != null && msg.speaker.isNotBlank()
    Row(
        Modifier.fillMaxWidth().padding(top = topPad),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        if (!mine) {
            if (showAvatar) {
                Avatar(open.avatar, open.avatarColor, 36.dp)
            } else {
                Spacer(Modifier.width(36.dp))
            }
            Spacer(Modifier.width(8.dp))
        }
        Column(horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
            if (showSpeaker) {
                MiuixText(
                    msg.speaker,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            Card(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .pointerInput(index) { detectTapGestures(onLongPress = { onLongPress() }) },
                cornerRadius = 16.dp,
                colors = CardDefaults.defaultColors(
                    color = if (mine) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.surfaceContainer,
                    contentColor = if (mine) {
                        MiuixTheme.colorScheme.onPrimary
                    } else {
                        MiuixTheme.colorScheme.onSurface
                    },
                ),
            ) {
                MiuixText(
                    msg.text,
                    style = MiuixTheme.textStyles.body1,
                    color = if (mine) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
            val clock = fmtClock(msg.ts)
            if (msg.variants.size > 1 || (showTime && clock.isNotEmpty())) {
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (msg.variants.size > 1) {
                        MiuixText(
                            "‹",
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onBackgroundVariant,
                            modifier = Modifier
                                .clickable { onSelectVariant(index, (msg.variantIndex - 1).coerceAtLeast(0)) }
                                .padding(horizontal = 8.dp),
                        )
                        MiuixText(
                            "${msg.variantIndex + 1}/${msg.variants.size}",
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onBackgroundVariant,
                        )
                        MiuixText(
                            "›",
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onBackgroundVariant,
                            modifier = Modifier
                                .clickable {
                                    onSelectVariant(index, (msg.variantIndex + 1).coerceAtMost(msg.variants.size - 1))
                                }
                                .padding(horizontal = 8.dp),
                        )
                    }
                    if (showTime && clock.isNotEmpty()) {
                        MiuixText(
                            clock,
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onBackgroundVariant,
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
        Card(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                        } while (event.changes.any { it.pressed })
                    }
                }
                .padding(20.dp),
            cornerRadius = 24.dp,
            insideMargin = PaddingValues(18.dp),
        ) {
            MiuixText("新建群聊", style = MiuixTheme.textStyles.subtitle)
            Spacer(Modifier.height(12.dp))
            TextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                label = "群名",
                useLabelAsPlaceholder = true,
                singleLine = true,
                cornerRadius = 16.dp,
            )
            Spacer(Modifier.height(12.dp))
            MiuixText(
                "选成员（至少 2 个）",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onBackgroundVariant,
            )
            Spacer(Modifier.height(6.dp))
            Column(Modifier.height(260.dp)) {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(characters) { card ->
                        val on = picked.value.contains(card.id)
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 14.dp,
                            insideMargin = PaddingValues(0.dp),
                            colors = CardDefaults.defaultColors(
                                color = if (on) {
                                    MiuixTheme.colorScheme.secondaryContainer
                                } else {
                                    MiuixTheme.colorScheme.surfaceContainer
                                },
                            ),
                        ) {
                            BasicComponent(
                                startAction = { Avatar(card.avatar, card.avatarColor, 36.dp) },
                                title = card.name,
                                endActions = {
                                    if (on) {
                                        MiuixText(
                                            "已选",
                                            style = MiuixTheme.textStyles.footnote1,
                                            color = MiuixTheme.colorScheme.primary,
                                        )
                                    }
                                },
                                onClick = {
                                    picked.value = if (on) picked.value - card.id else picked.value + card.id
                                },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                MxButton("创建", enabled = picked.value.size >= 2) {
                    onCreate(name, picked.value.toList())
                }
                Spacer(Modifier.width(12.dp))
                MiuixText(
                    if (picked.value.size >= 2) "${picked.value.size} 位成员" else "至少选 2 个角色",
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                )
            }
        }
    }
}
