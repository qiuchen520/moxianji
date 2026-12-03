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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.MaterialTheme
import dev.ink.moxianji.designsystem.ChirpButton
import dev.ink.moxianji.designsystem.ChirpChip
import dev.ink.moxianji.designsystem.ChirpIconButton
import dev.ink.moxianji.chat.ManageChatScreen
import dev.ink.moxianji.account.AccountStore
import dev.ink.moxianji.account.ProfileScreen
import dev.ink.moxianji.designsystem.ChirpAvatar
import dev.ink.moxianji.designsystem.ChirpDivider
import dev.ink.moxianji.designsystem.ChirpEmptyState
import dev.ink.moxianji.designsystem.ChirpPanel
import dev.ink.moxianji.designsystem.ChirpRow
import dev.ink.moxianji.designsystem.ChirpTextField
import dev.ink.moxianji.designsystem.chirp
import dev.ink.moxianji.domain.ChatRepository
import dev.ink.moxianji.domain.PromptLayering
import dev.ink.moxianji.domain.Slice
import dev.ink.moxianji.domain.StoredMessage
import dev.ink.moxianji.domain.TextSlicing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.snapshotFlow
import kotlinx.coroutines.launch
import androidx.compose.material3.Text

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
    var showProfile by remember { mutableStateOf(false) }
    var visibleCount by remember(selectedKey) { mutableStateOf(PAGE_SIZE) }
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
        if (history.isNotEmpty()) {
            visibleCount = PAGE_SIZE
            listState.animateScrollToItem((history.size - 1).coerceAtLeast(0))
        }
    }
    // 照 Chirp 的 PaginationScrollListener：滚到顶部附近就多放一页出来
    LaunchedEffect(listState, selectedKey) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .collect { index ->
                if (index <= 2) visibleCount = (visibleCount + PAGE_SIZE).coerceAtMost(historyOf(selectedKey).size)
            }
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

    if (showProfile) {
        ProfileScreen(onBack = { showProfile = false })
        return
    }
    BoxWithConstraints(
        Modifier.fillMaxSize().background(MaterialTheme.chirp.surfaceLower),
    ) {
        val wide = maxWidth > 720.dp
        if (wide) {
            Row(Modifier.fillMaxSize().padding(8.dp)) {
                ConversationPane(
                    tavern = tavern,
                    allMessages = allMessages,
                    selectedKey = selectedKey,
                    onBack = onBack,
                    onSelect = { selectedKey = it },
                    onNewGroup = { newGroupOpen = true },
                    onOpenProfile = { showProfile = true },
                    modifier = Modifier.width(340.dp),
                )
                Spacer(Modifier.width(8.dp))
                if (open != null) {
                    androidx.compose.material3.Surface(
                        modifier = Modifier.weight(1f).fillMaxSize(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                    ) {
                    ChatPane(
                        open = open,
                        history = historyOf(open.key).takeLast(visibleCount),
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
                    )
                    }
                } else {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(
                            "左边选一个角色或群聊",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.chirp.textSecondary,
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
                onOpenProfile = { showProfile = true },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            ChatPane(
                open = open,
                history = historyOf(open.key).takeLast(visibleCount),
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
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val env = LocalAppEnv.current
    val account = remember { AccountStore(env.store) }
    var query by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }
    val groups = tavern.groups.toList()
    val characters = tavern.characters.toList()
    val visibleGroups = groups.filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }
    val visibleCharacters = characters.filter {
        query.isBlank() ||
            it.name.contains(query, ignoreCase = true) ||
            it.description.contains(query, ignoreCase = true)
    }

    Column(modifier.fillMaxSize().background(MaterialTheme.chirp.surfaceLower)) {
        // Chirp 的 ChatListHeader：左边我的头像，中间标题，右边搜索/新建
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.clickable { onOpenProfile() }) {
                ChirpAvatar(
                    name = account.nickname.ifBlank { env.settings.userName },
                    color = MaterialTheme.colorScheme.primary,
                    size = 44.dp,
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                if (searchOpen) "搜索会话" else "消息",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            ChirpIconButton(
                icon = Icons.Outlined.Search,
                contentDescription = "搜索",
                onClick = {
                    searchOpen = !searchOpen
                    if (!searchOpen) query = ""
                },
                background = MaterialTheme.colorScheme.surface,
            )
            Spacer(Modifier.width(8.dp))
            ChirpIconButton(
                icon = Icons.Outlined.Add,
                contentDescription = "新建会话",
                onClick = onNewGroup,
                background = MaterialTheme.colorScheme.surface,
            )
        }
        if (searchOpen) {
            ChirpTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                placeholder = "搜索名字或聊天内容",
            )
            Spacer(Modifier.height(8.dp))
        }
        if (visibleGroups.isEmpty() && visibleCharacters.isEmpty()) {
            ChirpEmptyState(title = "还没有会话", message = "点右上角「＋」拉一群角色开始聊天。")
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(visibleGroups) { group ->
                    val key = "g:${group.id}"
                    val last = allMessages[key]?.lastOrNull()
                    ChatListItem(
                        title = group.name,
                        preview = last?.text?.replace('\n', ' ') ?: "群聊",
                        time = fmtClock(last?.ts ?: 0),
                        avatarText = "群",
                        avatarColor = MaterialTheme.colorScheme.secondary,
                        selected = key == selectedKey,
                        onClick = { onSelect(key) },
                    )
                }
                items(visibleCharacters) { card ->
                    val last = allMessages[card.id]?.lastOrNull()
                    ChatListItem(
                        title = card.name,
                        preview = last?.let { msg ->
                            (if (msg.role == "user") "我：" else "") + msg.text.replace('\n', ' ')
                        } ?: card.description.ifBlank { card.personality },
                        time = fmtClock(last?.ts ?: 0),
                        avatarText = card.avatar,
                        avatarColor = hexColor(card.avatarColor),
                        selected = card.id == selectedKey,
                        onClick = { onSelect(card.id) },
                    )
                }
            }
        }
    }
}

/** Chirp 的 ChatListItemUi：行底不同、右侧 4dp 选中条、预览两行、16dp 内边距。 */
@Composable
private fun ChatListItem(
    title: String,
    preview: String,
    time: String,
    avatarText: String,
    avatarColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.chirp.surfaceLower)
            .clickable { onClick() },
    ) {
        Column(
            Modifier.weight(1f).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ChirpAvatar(name = avatarText, color = avatarColor, size = 44.dp)
                Spacer(Modifier.width(12.dp))
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (time.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        time,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.chirp.textSecondary,
                    )
                }
            }
            Text(
                preview,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.chirp.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            Modifier
                .width(4.dp)
                .fillMaxHeight()
                .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent),
        )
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
    var actionsOpen by remember { mutableStateOf(false) }
    var manageOpen by remember { mutableStateOf(false) }
    LaunchedEffect(open.key) {
        showLore = false
        renaming = false
        confirmDelete = false
        actionsOpen = false
        manageOpen = false
        menuIndex = null
    }
    if (manageOpen && open.group != null) {
        ManageChatScreen(
            groupId = open.group.id,
            onBack = { manageOpen = false },
            onDeleted = {
                manageOpen = false
                onDeleteGroup()
            },
        )
        return
    }
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        // Chirp 的 ChatDetailHeader
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                ChirpIconButton(
                    icon = Icons.Outlined.ChevronLeft,
                    contentDescription = "返回",
                    onClick = onBack,
                )
                Spacer(Modifier.width(4.dp))
            }
            ChirpAvatar(name = open.avatar, color = hexColor(open.avatarColor), size = 44.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    open.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    when {
                        busy -> "对方正在输入…"
                        open.group != null -> "${open.group.memberIds.size} 位成员"
                        open.card?.memory?.isNotBlank() == true -> "在线 · 有记忆"
                        else -> "在线"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.chirp.textSecondary,
                )
            }
            ChirpIconButton(
                icon = Icons.Outlined.MoreVert,
                contentDescription = "更多",
                onClick = { actionsOpen = !actionsOpen },
            )
        }
        ChirpDivider()
        if (actionsOpen) {
            // Chirp 的下拉菜单位置：这里用 Chirp 面板承载聊天操作
            ChirpPanel(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                cornerRadius = 16.dp,
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ChirpChip("深度思考", settings.deepThink) { onToggleThink() }
                    Spacer(Modifier.width(6.dp))
                    ChirpChip("联网", settings.webSearch) { onToggleSearch() }
                    Spacer(Modifier.width(6.dp))
                    ChirpChip("记忆总结", false, enabled = !summarizing) { onSummarize() }
                    Spacer(Modifier.width(6.dp))
                    ChirpChip("继续", false) { onContinue() }
                    Spacer(Modifier.width(6.dp))
                    ChirpChip("重新生成", false) { onRegenerate() }
                    Spacer(Modifier.width(6.dp))
                    ChirpChip("清空", false) { onClearChat() }
                    if (open.group != null) {
                        Spacer(Modifier.width(6.dp))
                        ChirpChip("管理会话", false) { manageOpen = true }
                        Spacer(Modifier.width(6.dp))
                        ChirpChip(if (confirmDelete) "确认解散" else "解散群聊", confirmDelete) {
                            if (confirmDelete) onDeleteGroup() else confirmDelete = true
                        }
                    }
                    if (loreHits.isNotEmpty()) {
                        Spacer(Modifier.width(6.dp))
                        ChirpChip("设定命中 ${loreHits.size}", showLore) { showLore = !showLore }
                    }
                }
                if (showLore && loreHits.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "这次请求用到的世界书设定",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.chirp.textSecondary,
                    )
                    loreHits.forEach {
                        Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
        // Chirp 的 MessageList：日期胶囊 + 气泡 + 头像
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(history) { index, msg ->
                val prev = history.getOrNull(index - 1)
                val day = fmtDay(msg.ts)
                val prevDay = prev?.let { fmtDay(it.ts) }.orEmpty()
                if (day.isNotEmpty() && day != prevDay) {
                    ChirpDateChip(day)
                }
                MessageRow(
                    open = open,
                    msg = msg,
                    index = index,
                    isLast = index == history.lastIndex,
                    busy = busy,
                    showAvatar = prev == null ||
                        prev.role != msg.role ||
                        prev.speaker != msg.speaker ||
                        day != prevDay,
                    onLongPress = { menuIndex = index },
                    onSelectVariant = onSelectVariant,
                )
            }
        }
        menuIndex?.let { index ->
            val msg = history.getOrNull(index)
            if (msg != null) {
                ChirpPanel(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    cornerRadius = 14.dp,
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        ChirpButton("复制", primary = false, onClick = {
                            onCopy(msg.text)
                            menuIndex = null
                        })
                        Spacer(Modifier.width(8.dp))
                        ChirpButton("删除这条", primary = false, onClick = {
                            onDeleteMessage(index)
                            menuIndex = null
                        })
                        Spacer(Modifier.weight(1f))
                        ChirpButton("关闭", primary = false, onClick = { menuIndex = null })
                    }
                }
            }
        }
        error?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            )
        }
        // Chirp 的 MessageBox：底部输入栏 + 右侧发送
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChirpTextField(
                value = input,
                onValueChange = onInput,
                modifier = Modifier.weight(1f),
                placeholder = "发消息…",
            )
            Spacer(Modifier.width(8.dp))
            ChirpButton(text = "发送", onClick = onSend, enabled = !busy)
        }
    }
}

/** Chirp 的 DateChip：居中的日期胶囊。 */
@Composable
private fun ChirpDateChip(day: String) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        androidx.compose.material3.Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Text(
                day,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.chirp.textSecondary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun MessageRow(
    open: OpenChat,
    msg: StoredMessage,
    index: Int,
    showAvatar: Boolean,
    isLast: Boolean,
    busy: Boolean,
    onLongPress: () -> Unit,
    onSelectVariant: (Int, Int) -> Unit,
) {
    if (msg.role == "narrator") {
        Text(
            msg.text,
            style = MaterialTheme.typography.bodySmall,
            fontStyle = FontStyle.Italic,
            textAlign = TextAlign.Center,
            color = MaterialTheme.chirp.textSecondary,
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(index) { detectTapGestures(onLongPress = { onLongPress() }) }
                .padding(horizontal = 24.dp, vertical = 4.dp),
        )
        return
    }
    val mine = msg.role == "user"
    val speaker = msg.speaker.ifBlank { open.title }
    val bubbleColor = if (mine) {
        MaterialTheme.colorScheme.primary
    } else {
        CakeBubbles[((speaker.hashCode() % CakeBubbles.size) + CakeBubbles.size) % CakeBubbles.size]
    }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (!mine) {
            if (showAvatar) {
                ChirpAvatar(name = open.avatar, color = hexColor(open.avatarColor), size = 34.dp)
            } else {
                Spacer(Modifier.width(34.dp))
            }
            Spacer(Modifier.width(8.dp))
        }
        Column(horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
            ChatBubble(
                text = msg.text,
                time = fmtClock(msg.ts),
                sender = if (!mine && open.group != null) msg.speaker.ifBlank { "群友" } else null,
                mine = mine,
                color = bubbleColor,
                contentColor = if (mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.chirp.textPrimary,
                onLongPress = onLongPress,
            )
            if (mine && isLast) {
                Text(
                    if (busy) "发送中…" else "已发送",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.chirp.textSecondary,
                    modifier = Modifier.padding(top = 4.dp, end = 4.dp),
                )
            }
            if (msg.variants.size > 1) {
                Row(Modifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "‹",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.chirp.textSecondary,
                        modifier = Modifier
                            .clickable { onSelectVariant(index, (msg.variantIndex - 1).coerceAtLeast(0)) }
                            .padding(horizontal = 8.dp),
                    )
                    Text(
                        "${msg.variantIndex + 1}/${msg.variants.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.chirp.textSecondary,
                    )
                    Text(
                        "›",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.chirp.textSecondary,
                        modifier = Modifier
                            .clickable {
                                onSelectVariant(index, (msg.variantIndex + 1).coerceAtMost(msg.variants.size - 1))
                            }
                            .padding(horizontal = 8.dp),
                    )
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
        ChirpPanel(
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
        ) {
            Text("新建群聊", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            ChirpTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "群名",
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "选成员（至少 2 个）",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.chirp.textSecondary,
            )
            Spacer(Modifier.height(6.dp))
            Column(Modifier.height(260.dp)) {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(characters) { card ->
                        val on = picked.value.contains(card.id)
                        ChirpPanel(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 14.dp,
                            color = if (on) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                        ) {
                            ChirpRow(
                                title = card.name,
                                startAction = { Avatar(card.avatar, card.avatarColor, 36.dp) },
                                endActions = {
                                    if (on) {
                                        Text(
                                            "已选",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary,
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
                ChirpButton(
                    text = "创建",
                    enabled = picked.value.size >= 2,
                    onClick = { onCreate(name, picked.value.toList()) },
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    if (picked.value.size >= 2) "${picked.value.size} 位成员" else "至少选 2 个角色",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.chirp.textSecondary,
                )
            }
        }
    }
}

/** 角色卡里的 avatarColor（hex 字符串）→ Compose Color。 */
private const val PAGE_SIZE = 80

private fun hexColor(hex: String): Color {
    val value = hex.removePrefix("#").toLongOrNull(16) ?: 0x2A2E34
    return Color(0xFF000000 or value)
}
