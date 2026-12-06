package dev.ink.moxianji

// 聊天页：Telegram 参考重写（气泡/头像/输入条），逻辑层未动


import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Icon
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Shape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.CallSplit
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.MaterialTheme
import dev.ink.moxianji.designsystem.MxAction
import dev.ink.moxianji.chat.ManageChatScreen
import dev.ink.moxianji.account.AccountStore
import dev.ink.moxianji.account.ProfileScreen
import dev.ink.moxianji.designsystem.MxAvatarCircle
import dev.ink.moxianji.designsystem.MxPanel
import dev.ink.moxianji.designsystem.MxRow
import dev.ink.moxianji.designsystem.MoxBar
import dev.ink.moxianji.designsystem.MoxTextField
import dev.ink.moxianji.designsystem.MoxChip
import dev.ink.moxianji.designsystem.MoxPrimaryButton
import dev.ink.moxianji.designsystem.MoxField
import dev.ink.moxianji.designsystem.MoxMarkdown
import dev.ink.moxianji.designsystem.mox
import dev.ink.moxianji.domain.ChatRepository
import dev.ink.moxianji.domain.PromptLayering
import dev.ink.moxianji.domain.Slice
import dev.ink.moxianji.domain.StoredMessage
import dev.ink.moxianji.domain.TextSlicing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.launch
import androidx.compose.material3.Text

/** 群聊头像用第一个成员的头像图（没有就留空用首字）。 */
private fun firstMemberAvatar(tavern: TavernStore, group: GroupChat): String =
    group.memberIds.firstOrNull()
        ?.let { id -> tavern.characters.firstOrNull { it.id == id }?.avatarImage }
        .orEmpty()

/** 选中了一个聊天：私聊是某个角色，群聊是某个群。 */
private data class OpenChat(
    val key: String,      // 会话 ID（群聊是 g:<id>）
    val title: String,
    val avatar: String,
    val avatarColor: String,
    val avatarImage: String = "",
    val group: GroupChat?, // null = 私聊
    val card: CharacterCard?,
    /** 群聊里「说话人 → 头像图」；私聊为空。 */
    val memberImages: Map<String, String> = emptyMap(),
)

/** 聊天页额外能力：收藏、标题、分支。打包传，免得 ChatPane 参数越加越长。 */
private data class ChatExtras(
    val title: String,
    val favorites: FavoritesStore,
    val meta: ConvMeta,
    val onFork: (Int) -> Unit,
    val onOpenFavorites: () -> Unit,
    val onDeleteFork: (() -> Unit)?,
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
    var showSettings by remember { mutableStateOf(false) }
    var showFavorites by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    // 从收藏跳回某条消息：请求号 + 目标时间戳（用请求号区分「已经处理过」）
    var scrollReq by remember { mutableStateOf(0) }
    var scrollReqTs by remember { mutableStateOf(0L) }
    var handledReq by remember { mutableStateOf(0) }
    var visibleCount by remember(selectedKey) { mutableStateOf(PAGE_SIZE) }
    val loreHits = remember { mutableStateMapOf<String, List<String>>() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val env = LocalAppEnv.current
    val customStore = env.custom
    val favorites = remember { FavoritesStore(env.store) }
    val meta = remember { ConvMeta(env.store) }

    fun historyOf(key: String?): List<StoredMessage> =
        if (key == null) emptyList() else allMessages[key] ?: emptyList()

    val open: OpenChat? = remember(selectedKey, tavern.characters.toList(), tavern.groups.toList(), meta.version) {
        val key = selectedKey ?: return@remember null
        if (key.startsWith("f:")) {
            val cardId = key.split(":").getOrNull(1).orEmpty()
            val card = tavern.characters.firstOrNull { it.id == cardId } ?: return@remember null
            return@remember OpenChat(
                key,
                meta.title(key).ifBlank { "${card.name} · 分支" },
                card.avatar,
                card.avatarColor,
                card.avatarImage,
                null,
                card,
            )
        }
        if (key.startsWith("g:")) {
            val group = tavern.groups.firstOrNull { "g:${it.id}" == key } ?: return@remember null
            OpenChat(
                key,
                group.name,
                "",
                "3A4250",
                firstMemberAvatar(tavern, group),
                group,
                null,
                group.memberIds.mapNotNull { id -> tavern.characters.firstOrNull { it.id == id } }
                    .associate { it.name to it.avatarImage },
            )
        } else {
            val card = tavern.characters.firstOrNull { it.id == key } ?: return@remember null
            OpenChat(key, card.name, card.avatar, card.avatarColor, card.avatarImage, null, card)
        }
    }

    /** 从某条消息分出一个新分支会话（群聊不支持）。 */
    fun forkFrom(index: Int) {
        val current = open ?: return
        val card = current.card ?: return
        val history = chat.messages(current.key)
        if (index !in history.indices) return
        val ref = meta.newFork(card.id)
        chat.replace(ref.key, history.take(index + 1))
        meta.setTitle(ref.key, "${card.name} · 分支 ${ref.n}")
        selectedKey = ref.key
    }

    val extras = ChatExtras(
        title = open?.let { meta.title(it.key).ifBlank { it.title } }.orEmpty(),
        favorites = favorites,
        meta = meta,
        onFork = { index -> forkFrom(index) },
        onOpenFavorites = { showFavorites = true },
        onDeleteFork = {
            val current = open
            if (current != null && current.key.startsWith("f:")) {
                val parts = current.key.split(":")
                chat.clear(current.key)
                meta.removeFork(ForkRef(parts.getOrNull(1).orEmpty(), parts.getOrNull(2)?.toIntOrNull() ?: 0))
                selectedKey = null
            }
        },
    )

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
        // 用户偷偷破了规矩：角色进来先点破，不用等用户开口
        val unseen = env.guard.unseenHits()
        if (unseen.isNotEmpty()) {
            val grouped = unseen.groupBy { it.label }.mapValues { it.value.size }
            val detail = grouped.entries.joinToString("、") { "${it.key} ${it.value} 次" }
            env.guard.seenAt = nowMillis()
            chat.append(
                current.key,
                StoredMessage(
                    "assistant",
                    "（我看见你又在看$detail。你是不是觉得我看不见？）",
                    speaker = current.card?.name ?: "",
                ),
            )
        }
    }
    LaunchedEffect(selectedKey, historyOf(selectedKey).size, scrollReq) {
        val history = historyOf(selectedKey)
        if (history.isEmpty()) return@LaunchedEffect
        if (scrollReq != handledReq) {
            handledReq = scrollReq
            val target = history.indexOfFirst { it.ts > 0 && it.ts == scrollReqTs }
            if (target >= 0) {
                // 先确保目标消息在分页窗口里，再按窗口内下标滚动
                visibleCount = (history.size - target).coerceAtLeast(PAGE_SIZE)
                val start = (history.size - visibleCount).coerceAtLeast(0)
                listState.animateScrollToItem((target - start).coerceAtLeast(0))
                return@LaunchedEffect
            }
        }
        visibleCount = PAGE_SIZE
        listState.animateScrollToItem((history.size - 1).coerceAtLeast(0))
    }
    LaunchedEffect(listState, selectedKey) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .collect { index ->
                if (index <= 2) visibleCount = (visibleCount + PAGE_SIZE).coerceAtMost(historyOf(selectedKey).size)
            }
    }

    fun send(
        regenerate: Boolean = false,
        continueGen: Boolean = false,
        queued: List<String> = emptyList(),
    ) {
        val current = open ?: return
        if (busy) return
        var previousVariant: StoredMessage? = null
        if (queued.isNotEmpty()) {
            // RP 连发：先把待发的一串消息按顺序发出去，再统一让模型接话
            queued.map { it.trim() }.filter { it.isNotEmpty() }.forEach { text ->
                chat.append(current.key, StoredMessage("user", text))
            }
        } else if (regenerate) {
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

        val me = tavern.currentPersona()
        val systemLayers = if (current.group != null) {
            groupLayers(current.group, members, preset, me.name)
        } else {
            PromptLayering.baseBlocks(
                current.card ?: return,
                preset,
                me.name,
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
        val sceneValue = current.card?.rpScene?.takeIf { it.isNotBlank() } ?: settings.rpScene
        val sceneSetting = current.card?.rpSetting?.takeIf { it.isNotBlank() } ?: settings.rpSetting
        val rpScene = when (sceneValue) {
            "online" -> "现在只能线上聊天（文字/语音），不可能真的见面。"
            else -> "现在是线下见面，你们在同一个空间里，可以描述动作、表情、距离和环境。"
        }
        val rpPrompt = buildString {
            append("扮演提示：")
            append(rpScene)
            if (sceneSetting.isNotBlank()) append("场景设定：$sceneSetting")
            append("和你对话的人是「${me.name}」")
            if (me.desc.isNotBlank()) append("，对方的身份与设定：${me.desc}")
            append("。")
        }
        val guardLine = env.guard.pressureLine().ifBlank { null }
        // 时间宏 + 「距上次聊天多久」：模型对时间有概念，不会把昨天当成刚才
        val nowTs = nowMillis()
        fun withTime(text: String): String = text
            .replace("{{time}}", fmtClock(nowTs))
            .replace("{{date}}", fmtDay(nowTs))
        val systemWithTime = systemLayers.map { it.copy(content = withTime(it.content)) }
        val loreWithTime = lore.map { it.copy(content = withTime(it.content)) }
        val lastTs = historyNow.lastOrNull()?.ts ?: 0L
        val gapMinutes = if (lastTs > 0) (nowTs - lastTs) / 60_000 else 0
        val gapLine = when {
            gapMinutes >= 24 * 60 -> "（距上次对话过了 ${gapMinutes / (24 * 60)} 天，现在是 ${fmtClock(nowTs)}。）"
            gapMinutes >= 60 -> "（距上次对话过了 ${gapMinutes / 60} 小时 ${gapMinutes % 60} 分，现在是 ${fmtClock(nowTs)}。）"
            else -> ""
        }
        val messages = PromptLayering.build(
            systemWithTime,
            loreWithTime,
            listOf(
                ChatTurn("system", AgentToolsPrompt),
                ChatTurn("system", dev.ink.moxianji.domain.tools.ActionRunner.hint()),
            ) + listOfNotNull(
                env.skills.catalogBlock().takeIf { it.isNotBlank() }?.let { ChatTurn("system", it) },
                ChatTurn("system", rpPrompt),
            ).let { it } + listOfNotNull(
                gapLine.takeIf { it.isNotBlank() }?.let { ChatTurn("system", it) },
                guardLine?.let { ChatTurn("system", it) },
            ) + historyTurns,
        )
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
            var lastUiAt = 0L
            try {
                val returned = streamChat(
                    url = normalizeApiUrl(settings.apiBase),
                    headers = mapOf(
                        "Authorization" to "Bearer ${settings.apiKey}",
                        "Content-Type" to "application/json",
                    ),
                    body = body,
                    onDelta = { full ->
                        val clean = PromptLayering.applyRegex(full, tavern.regexes.toList())
                        ticks += 1
                        // 每 80ms 才刷新一次界面，流式输出不再一个字一次重组
                        val nowMs = nowMillis()
                        if (nowMs - lastUiAt >= 80 || nowMs < lastUiAt) {
                            lastUiAt = nowMs
                            chat.updateLast(current.key, clean, persistNow = ticks % 4 == 0)
                        }
                    },
                    onReasoning = { thinking -> chat.updateLastReasoning(current.key, thinking) },
                )
                val finalText = returned.ifBlank { chat.messages(current.key).lastOrNull()?.text.orEmpty() }
                val cleaned = PromptLayering.applyRegex(finalText, tavern.regexes.toList())
                // 模型要是写了 ```widget / ```html / ```tool，就当成工具调用执行掉，聊天里只留「做好了什么」
                val (noToolText, toolActions) = dev.ink.moxianji.domain.tools.ToolFences.extract(cleaned)
                val toolResults = toolActions.map { action ->
                    val result = dev.ink.moxianji.domain.tools.ActionRunner.run(action, env.guard, env.skills, env.mcp)
                    "${action.name}：$result"
                }
                val created = createFromReply(noToolText.ifBlank { cleaned }, customStore)
                val toolNames = created.widgets.map { "桌面组件「${it.name}」" } + created.apps.map { "小应用「${it.name}」" } +
                    toolResults
                val cleanedSafe = (
                    created.text.trimEnd() +
                        if (toolNames.isNotEmpty()) "\n\n（已调用工具：${toolNames.joinToString("、")}）" else ""
                    ).trim()
                val parts = TextSlicing.sliceReply(
                    text = cleanedSafe,
                    members = if (isGroup) members.map { it.name } else emptyList(),
                    maxBubbles = settings.bubbleCount.coerceIn(1, 5),
                    fallbackSpeaker = if (isGroup) "群友" else "",
                ).ifEmpty { listOf(Slice("", "……")) }
                // 同一轮的气泡共用基准时间：它们是一组，组内不显示时间
                val baseTs = nowMillis()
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
                // 流式期间思考是记在占位消息上的，替换成气泡时要带过来，否则「思考过程」会消失
                val streamedReasoning = chat.messages(current.key).lastOrNull()?.reasoning.orEmpty()
                chat.replace(
                    current.key,
                    chat.messages(current.key).dropLast(1) +
                        parts.first().toStored(ts = baseTs).copy(reasoning = streamedReasoning),
                )
                chat.flush(current.key)
                for (part in parts.drop(1)) {
                    delay(settings.bubbleDelay.toLong() + part.text.length * 4L)
                    chat.append(current.key, part.toStored(ts = baseTs))
                }
                // 第一次聊完自动起个短标题（失败就当没发生，不打扰）
                if (settings.autoTitle && meta.title(current.key).isBlank() && !meta.titleTried(current.key)) {
                    val title = TitleGen.generate(settings, chat.messages(current.key), settings.userName)
                    meta.markTitleTried(current.key, failed = title.isBlank())
                    if (title.isNotBlank()) meta.setTitle(current.key, title)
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
    if (showSettings) {
        SettingsScreen(onBack = { showSettings = false })
        return
    }
    if (showSearch) {
        SearchScreen(
            tavern = tavern,
            allMessages = allMessages,
            meta = meta,
            onBack = { showSearch = false },
            onOpen = { key, ts ->
                showSearch = false
                scrollReqTs = ts
                scrollReq += 1
                selectedKey = key
            },
        )
        return
    }
    if (showFavorites) {
        FavoritesScreen(
            store = favorites,
            onBack = { showFavorites = false },
            onOpen = { item ->
                showFavorites = false
                scrollReqTs = item.ts
                scrollReq += 1
                selectedKey = item.convKey
            },
        )
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.White)) {
        val wide = maxWidth > 720.dp
        if (wide) {
            Row(Modifier.fillMaxSize().padding(10.dp)) {
                ConversationPane(
                    tavern = tavern,
                    allMessages = allMessages,
                    meta = meta,
                    selectedKey = selectedKey,
                    onBack = onBack,
                    onSelect = { selectedKey = it },
                    onNewGroup = { newGroupOpen = true },
                    onOpenProfile = { showProfile = true },
                    onOpenSettings = { showSettings = true },
                    onOpenSearch = { showSearch = true },
                    showExit = false,
                    modifier = Modifier.width(300.dp),
                )
                Spacer(Modifier.width(10.dp))
                if (open != null) {
                    val fullHistory = historyOf(open.key)
                    val visibleHistory = fullHistory.takeLast(visibleCount)
                    val paneShape = RoundedCornerShape(20.dp)
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .shadow(6.dp, paneShape, clip = false)
                            .glassSurface(paneShape, Color(0xCCFFFFFF)),
                    ) {
                    ChatPane(
                        open = open,
                        extras = extras,
                        history = visibleHistory,
                        historyStart = (fullHistory.size - visibleHistory.size).coerceAtLeast(0),
                        input = input,
                        onInput = { input = it },
                        busy = busy,
                        error = error,
                        summarizing = summarizing,
                        settings = settings,
                        onSend = { send() },
                        onSendQueue = { texts -> send(queued = texts) },
                        onSendImage = { path -> open?.let { chat.append(it.key, StoredMessage("user", "", imagePath = path)) } },
                        onEditMessage = { index, text -> open?.let { chat.editAt(it.key, index, text) } },
                        onChangeCardAvatar = { path ->
                            open?.card?.let { card -> tavern.updateCharacter(card.copy(avatarImage = path)) }
                        },
                        onChangeCardBg = { path ->
                            open?.card?.let { card -> tavern.updateCharacter(card.copy(bgImage = path)) }
                        },
                        onChangeCardRp = { card -> tavern.updateCharacter(card) },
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
                        onDeleteMessages = { indices -> chat.removeAll(open.key, indices) },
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
                            color = MaterialTheme.mox.textSecondary,
                        )
                    }
                }
            }
        } else if (open == null) {
            ConversationPane(
                tavern = tavern,
                allMessages = allMessages,
                meta = meta,
                selectedKey = null,
                onBack = onBack,
                onSelect = { selectedKey = it },
                onNewGroup = { newGroupOpen = true },
                onOpenProfile = { showProfile = true },
                onOpenSettings = { showSettings = true },
                onOpenSearch = { showSearch = true },
                showExit = true,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val fullHistory = historyOf(open.key)
            val visibleHistory = fullHistory.takeLast(visibleCount)
            ChatPane(
                open = open,
                extras = extras,
                history = visibleHistory,
                historyStart = (fullHistory.size - visibleHistory.size).coerceAtLeast(0),
                input = input,
                onInput = { input = it },
                busy = busy,
                error = error,
                summarizing = summarizing,
                settings = settings,
                onSend = { send() },
                onSendQueue = { texts -> send(queued = texts) },
                onSendImage = { path -> open?.let { chat.append(it.key, StoredMessage("user", "", imagePath = path)) } },
                onEditMessage = { index, text -> open?.let { chat.editAt(it.key, index, text) } },
                onChangeCardAvatar = { path ->
                    open?.card?.let { card -> tavern.updateCharacter(card.copy(avatarImage = path)) }
                },
                onChangeCardBg = { path ->
                    open?.card?.let { card -> tavern.updateCharacter(card.copy(bgImage = path)) }
                },
                onChangeCardRp = { card -> tavern.updateCharacter(card) },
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
                        onDeleteMessages = { indices -> chat.removeAll(open.key, indices) },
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

private fun Slice.toStored(ts: Long = nowMillis()): StoredMessage =
    if (narration) StoredMessage("narrator", text, ts = ts)
    else StoredMessage("assistant", text, speaker = speaker, ts = ts)

@Composable
private fun ConversationPane(
    tavern: TavernStore,
    allMessages: Map<String, List<StoredMessage>>,
    meta: ConvMeta,
    selectedKey: String?,
    onBack: () -> Unit,
    onSelect: (String) -> Unit,
    onNewGroup: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: () -> Unit,
    showExit: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val env = LocalAppEnv.current
    val account = remember { AccountStore(env.store) }
    var query by remember { mutableStateOf("") }
    // 读一下 version：新建/删除分支后列表要重组
    val metaVersion = meta.version
    val groups = tavern.groups.toList()
    val characters = tavern.characters.toList()
    val forks = meta.forks().filter { ref -> characters.any { it.id == ref.cardId } }
    val titleOf: (String, String) -> String = { key, fallback -> meta.title(key).ifBlank { fallback } }
    val visibleForks = if (query.isBlank()) forks else forks.filter { titleOf(it.key, "").contains(query, ignoreCase = true) }
    val visibleGroups = groups.filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }
    val visibleCharacters = characters.filter {
        query.isBlank() ||
            it.name.contains(query, ignoreCase = true) ||
            titleOf(it.id, it.name).contains(query, ignoreCase = true) ||
            it.description.contains(query, ignoreCase = true)
    }
    val noChats = visibleForks.isEmpty() && visibleGroups.isEmpty() && visibleCharacters.isEmpty()
    // 左栏做成一张圆角卡片（surfaceContainerLow）：用户行 / 搜索 / 会话 / 设置
    Column(modifier.fillMaxSize().background(Color.White).padding(6.dp)) {
        Column(Modifier.fillMaxSize().clip(RoundedCornerShape(19.dp)).glassSurface(RoundedCornerShape(19.dp), Color(0xE6FFFFFF))) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onOpenProfile() }
                    .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TgUserAvatar(38.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        account.nickname.ifBlank { env.settings.userName },
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text("墨线机，在这里", fontSize = 12.sp, color = TgGrey, maxLines = 1)
                }
                TelegramIconButton(Icons.Outlined.Add, "新建会话", onNewGroup)
                if (showExit) TgThinBack("退出聊天", onBack)
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TgSearchBar(value = query, onValueChange = { query = it }, modifier = Modifier.weight(1f))
                TelegramIconButton(Icons.Outlined.Search, "全局搜索", onOpenSearch)
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.weight(1f)) { MoxPrimaryButton("＋ 新建群聊") { onNewGroup() } }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, top = 8.dp)
                    .height(1.dp)
                    .background(TgHairline),
            )
            Box(Modifier.weight(1f)) {
                if (noChats) {
                    Text("还没有聊天", color = TgGrey, fontSize = 13.sp, modifier = Modifier.align(Alignment.Center))
                } else {
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 6.dp)) {
                        if (visibleForks.isNotEmpty()) {
                            item {
                                Text(
                                    "分支 · ${visibleForks.size}",
                                    fontSize = 12.sp,
                                    color = TgGrey,
                                    modifier = Modifier.padding(start = 16.dp, top = 6.dp, bottom = 2.dp),
                                )
                            }
                        }
                        items(visibleForks, key = { it.key }) { ref ->
                            val key = ref.key
                            val card = characters.firstOrNull { it.id == ref.cardId }
                            val last = allMessages[key]?.lastOrNull()
                            val name = titleOf(key, "${card?.name.orEmpty()} · 分支 ${ref.n}")
                            TelegramChatRow(
                                title = name,
                                preview = last?.let { msg ->
                                    (if (msg.role == "user") "我：" else "") +
                                        if (msg.text.isBlank() && msg.imagePath.isNotBlank()) "[图片]" else msg.text.replace('\n', ' ')
                                } ?: "从一条消息分出来的对话",
                                time = fmtClock(last?.ts ?: 0),
                                avatarColor = avatarColorFor(name),
                                avatarImage = card?.avatarImage.orEmpty(),
                                selected = key == selectedKey,
                                onClick = { onSelect(key) },
                            )
                        }
                        if (visibleGroups.isNotEmpty()) {
                            item {
                                Text(
                                    "群聊 · ${visibleGroups.size}",
                                    fontSize = 12.sp,
                                    color = TgGrey,
                                    modifier = Modifier.padding(start = 16.dp, top = if (visibleForks.isEmpty()) 6.dp else 12.dp, bottom = 2.dp),
                                )
                            }
                        }
                        items(visibleGroups) { group ->
                            val key = "g:${group.id}"
                            val last = allMessages[key]?.lastOrNull()
                            TelegramChatRow(
                                title = group.name,
                                preview = last?.let { if (it.text.isBlank() && it.imagePath.isNotBlank()) "[图片]" else it.text.replace('\n', ' ') }
                                    ?: "群聊",
                                time = fmtClock(last?.ts ?: 0),
                                avatarColor = avatarColorFor(group.name),
                                avatarImage = firstMemberAvatar(tavern, group),
                                selected = key == selectedKey,
                                onClick = { onSelect(key) },
                            )
                        }
                        if (visibleCharacters.isNotEmpty()) {
                            item {
                                Text(
                                    "角色 · ${visibleCharacters.size}",
                                    fontSize = 12.sp,
                                    color = TgGrey,
                                    modifier = Modifier.padding(start = 16.dp, top = if (visibleGroups.isEmpty()) 6.dp else 12.dp, bottom = 2.dp),
                                )
                            }
                        }
                        items(visibleCharacters) { card ->
                            val last = allMessages[card.id]?.lastOrNull()
                            TelegramChatRow(
                                title = card.name,
                                preview = last?.let { msg ->
                                    (if (msg.role == "user") "我：" else "") +
                                        if (msg.text.isBlank() && msg.imagePath.isNotBlank()) "[图片]" else msg.text.replace('\n', ' ')
                                } ?: card.description.ifBlank { card.personality },
                                time = fmtClock(last?.ts ?: 0),
                                avatarColor = avatarColorFor(card.name),
                                avatarImage = card.avatarImage,
                                selected = card.id == selectedKey,
                                onClick = { onSelect(card.id) },
                            )
                        }
                    }
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .height(1.dp)
                    .background(TgHairline),
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onOpenSettings() }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Settings, contentDescription = null, tint = TgIcon, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Text("设置", fontSize = 15.sp, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** 会话行：纯色字母圆头像 + 名字 + 最后一条 + 右侧时间。 */
@Composable
private fun TelegramChatRow(
    title: String,
    preview: String,
    time: String,
    avatarColor: Color,
    avatarImage: String = "",
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 3.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .shadow(if (selected) 3.dp else 0.dp, RoundedCornerShape(18.dp), clip = false)
                .clip(RoundedCornerShape(18.dp))
                .background(if (selected) Color.White else Color.Transparent)
                .clickable { onClick() }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TelegramAvatar(title.take(1), avatarColor, 46.dp, image = avatarImage)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(time, fontSize = 11.sp, color = TgGrey)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    preview,
                    fontSize = 13.sp,
                    color = TgGrey,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Telegram 的灰色搜索条。 */
@Composable
private fun TgSearchBar(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(TgInputGrey)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, contentDescription = null, tint = TgGrey, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            singleLine = true,
            textStyle = TextStyle(fontSize = 14.sp, color = Color.Black),
            decorationBox = { inner ->
                if (value.isEmpty()) {
                    Text("搜索", fontSize = 14.sp, color = TgGrey)
                }
                inner()
            },
        )
    }
}

/** 圆头像：Telegram 的彩色首字头像（角色卡 emoji 也能用）。 */
@Composable
private fun TelegramAvatar(
    text: String,
    color: Color,
    size: Dp,
    image: String? = null,
    onClick: (() -> Unit)? = null,
) {
    dev.ink.moxianji.designsystem.MoxAvatar(imagePath = image, fallback = text, color = color, size = size, onClick = onClick)
}

@Composable
private fun TelegramIconButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = TgBlue, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun ChatPane(
    open: OpenChat,
    extras: ChatExtras,
    history: List<StoredMessage>,
    /** history[0] 在完整会话里的下标：history 只是分页窗口，回调用绝对下标才不会删错。 */
    historyStart: Int,
    input: String,
    onInput: (String) -> Unit,
    busy: Boolean,
    error: String?,
    summarizing: Boolean,
    settings: AppSettings,
    onSend: () -> Unit,
    onSendQueue: (List<String>) -> Unit,
    onSendImage: (String) -> Unit,
    onEditMessage: (Int, String) -> Unit,
    onChangeCardAvatar: (String) -> Unit,
    onChangeCardBg: (String) -> Unit,
    onChangeCardRp: (CharacterCard) -> Unit,
    onRegenerate: () -> Unit,
    onContinue: () -> Unit,
    onSummarize: () -> Unit,
    onToggleThink: () -> Unit,
    onToggleSearch: () -> Unit,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onCopy: (String) -> Unit,
    onDeleteMessage: (Int) -> Unit,
    onDeleteMessages: (List<Int>) -> Unit,
    onSelectVariant: (Int, Int) -> Unit,
    onClearChat: () -> Unit,
    loreHits: List<String>,
    onRenameGroup: (String) -> Unit,
    onDeleteGroup: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    var menuIndex by remember { mutableStateOf<Int?>(null) }
    var editIndex by remember { mutableStateOf<Int?>(null) }
    var editText by remember { mutableStateOf("") }
    var modelPicker by remember { mutableStateOf(false) }
    // 多选：null = 不在多选模式
    var selectedIndices by remember { mutableStateOf<Set<Int>?>(null) }
    // 收藏列表（读 version 订阅变更）
    val favKeys = remember(extras.favorites.version) {
        extras.favorites.all().map { it.convKey to it.ts }.toSet()
    }
    val pendingSend = remember { mutableStateListOf<String>() }
    var inputField by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(input)) }
    val inputFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(input) {
        if (inputField.text != input) {
            inputField = androidx.compose.ui.text.input.TextFieldValue(
                input,
                androidx.compose.ui.text.TextRange(input.length),
            )
        }
    }
    var settingsOpen by remember { mutableStateOf(false) }
    var memoryOpen by remember { mutableStateOf(false) }
    var manageOpen by remember { mutableStateOf(false) }
    val pickImage = rememberImagePicker { bytes ->
        val path = saveImageBytes(bytes)
        if (path.isNotBlank()) onSendImage(path)
    }
    LaunchedEffect(open.key) {
        settingsOpen = false
        memoryOpen = false
        manageOpen = false
        menuIndex = null
        selectedIndices = null
    }
    if (memoryOpen) {
        MemoryScreen(LocalAppEnv.current.memory) { memoryOpen = false }
        return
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
    if (settingsOpen) {
        ChatSettingsPane(
            open = open,
            settings = settings,
            summarizing = summarizing,
            loreHits = loreHits,
            onBack = { settingsOpen = false },
            onToggleThink = onToggleThink,
            onToggleSearch = onToggleSearch,
            onSummarize = onSummarize,
            onContinue = onContinue,
            onRegenerate = onRegenerate,
            onClearChat = onClearChat,
            onManage = if (open.group != null) ({ manageOpen = true }) else null,
            onDeleteGroup = if (open.group != null) onDeleteGroup else null,
            onOpenMemory = { memoryOpen = true },
            onSwitchModel = { modelPicker = true },
            onOpenFavorites = extras.onOpenFavorites,
            onDeleteFork = extras.onDeleteFork,
            resolvedTitle = extras.title.ifBlank { open.title },
            onRenameTitle = { extras.meta.setTitle(open.key, it) },
            autoTitle = settings.autoTitle,
            onToggleAutoTitle = {
                settings.autoTitle = !settings.autoTitle
                settings.saveChatFlags()
            },
            onChangeAvatar = { path -> open.card?.let { onChangeCardAvatar(path) } },
            onChangeBg = { path -> open.card?.let { onChangeCardBg(path) } },
            onCardRp = open.card?.let { card ->
                { scene: String, setting: String ->
                    onChangeCardRp(card.copy(rpScene = scene, rpSetting = setting))
                }
            },
        )
        return
    }
    Box(modifier.fillMaxSize()) {
        val chatBg = open.card?.bgImage.orEmpty()
        if (chatBg.isNotBlank()) {
            LocalImage(chatBg, Modifier.fillMaxSize())
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFFF4F6FA), Color(0xFFE9EEF6)))),
            )
        }
        Column(Modifier.fillMaxSize()) {
        // 顶部：左返回 / 正中名字小胶囊 / 右细三杠，统一 56dp 高度
        Box(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp)) {
            TgThinBack("退出聊天", onBack ?: {}, Modifier.align(Alignment.CenterStart))
            Row(
                Modifier
                    .align(Alignment.Center)
                    .height(52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color.White)
                    .border(1.dp, TgBorder, RoundedCornerShape(26.dp))
                    .clickable { settingsOpen = true }
                    .padding(start = 4.dp, end = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TelegramAvatar(open.title.take(1), avatarColorFor(open.title), 44.dp, image = open.avatarImage)
                Spacer(Modifier.width(10.dp))
                Text(
                    open.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 200.dp),
                )
            }
            TgThinMenu(Modifier.align(Alignment.CenterEnd)) { settingsOpen = true }
        }
        // 消息列表：底部渐隐，滑到输入条附近就淡出被挡住
        Box(Modifier.weight(1f).fillMaxWidth()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 28.dp),
        ) {
            itemsIndexed(history) { index, msg ->
                val prev = history.getOrNull(index - 1)
                val next = history.getOrNull(index + 1)
                val day = fmtDay(msg.ts)
                val prevDay = prev?.let { fmtDay(it.ts) }.orEmpty()
                // 同一个人连续说话：气泡靠紧、只在最后一条旁边显示头像（TG 的分组方式）
                fun senderKey(m: StoredMessage?): String = when {
                    m == null -> ""
                    m.role == "user" -> "me"
                    m.role == "narrator" -> "narrator"
                    open.group != null -> if (m.speaker.isBlank()) "assistant" else m.speaker
                    else -> "assistant"
                }
                fun closeTo(a: StoredMessage?, b: StoredMessage?): Boolean =
                    a != null && b != null && kotlin.math.abs(b.ts - a.ts) < 5 * 60 * 1000
                val groupStart = senderKey(prev) != senderKey(msg) || !closeTo(prev, msg)
                val groupEnd = senderKey(next) != senderKey(msg) || !closeTo(msg, next)
                val gap = if (prev == null) Long.MAX_VALUE else msg.ts - prev.ts
                if (msg.ts > 0 && (prev == null || gap > 5 * 60 * 1000)) {
                    Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                        Text(fmtClock(msg.ts), fontSize = 11.sp, color = TgGrey)
                    }
                }
                if (day.isNotEmpty() && day != prevDay) {
                    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Text(day, fontSize = 11.sp, color = TgGrey)
                    }
                }
                TelegramMessageRow(
                    open = open,
                    msg = msg,
                    index = index,
                    isLast = index == history.lastIndex,
                    busy = busy,
                    showAvatar = groupEnd,
                    groupStart = groupStart,
                    groupEnd = groupEnd,
                    selectionMode = selectedIndices != null,
                    selected = selectedIndices?.contains(historyStart + index) == true,
                    onTap = {
                        val sel = selectedIndices
                        val abs = historyStart + index
                        if (sel != null) {
                            selectedIndices = if (sel.contains(abs)) sel - abs else sel + abs
                        }
                    },
                    onLongPress = {
                        val sel = selectedIndices
                        val abs = historyStart + index
                        if (sel != null) {
                            selectedIndices = if (sel.contains(abs)) sel - abs else sel + abs
                        } else {
                            menuIndex = index
                        }
                    },
                    onSelectVariant = { i, variant -> onSelectVariant(historyStart + i, variant) },
                )
            }
        }
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.White))),
            )
        }
        error?.let {
            Text(
                it,
                fontSize = 12.sp,
                color = Color(0xFFD9534F),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
        if (settings.rpMulti && pendingSend.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 10.dp, vertical = 6.dp)) {
                pendingSend.forEachIndexed { i, text ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text,
                            fontSize = 13.sp,
                            color = Color(0xFF1A1A1A),
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "移除",
                            fontSize = 12.sp,
                            color = TgGrey,
                            modifier = Modifier.clickable { pendingSend.removeAt(i) }.padding(8.dp),
                        )
                    }
                }
                MoxPrimaryButton("生成（${pendingSend.size} 条）") {
                    val texts = pendingSend.toList()
                    pendingSend.clear()
                    onSendQueue(texts)
                }
            }
        }
        val selection = selectedIndices
        if (selection != null) {
            SelectionBar(
                count = selection.size,
                allSelected = selection.size == history.size,
                onToggleAll = {
                    selectedIndices = if (selection.size == history.size) {
                        emptySet()
                    } else {
                        history.indices.map { historyStart + it }.toSet()
                    }
                },
                onCopy = {
                    val picked = history.filterIndexed { i, _ -> (historyStart + i) in selection }
                    onCopy(ConversationExport.plain(settings.userName, picked))
                    selectedIndices = null
                },
                onDelete = {
                    onDeleteMessages(selection.toList())
                    selectedIndices = null
                },
                onFavorite = {
                    history.forEachIndexed { i, msg ->
                        if (i in selection && msg.text.isNotBlank()) {
                            extras.favorites.toggle(
                                FavoriteItem(
                                    convKey = open.key,
                                    title = extras.title.ifBlank { open.title },
                                    role = msg.role,
                                    speaker = msg.speaker,
                                    text = msg.text,
                                    ts = msg.ts,
                                ),
                            )
                        }
                    }
                    selectedIndices = null
                },
                onExport = {
                    val picked = history.filterIndexed { i, _ -> (historyStart + i) in selection }
                    shareText(
                        ConversationExport.markdown(
                            extras.title.ifBlank { open.title },
                            settings.userName,
                            picked,
                        ),
                    )
                    selectedIndices = null
                },
                onCancel = { selectedIndices = null },
            )
        } else {
        // 底部：描边胶囊输入框（左加号）+ 蓝色发送胶囊
        Row(
            Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val fieldShape = RoundedCornerShape(28.dp)
            Row(
                Modifier
                    .weight(1f)
                    .height(56.dp)
                    .glassSurface(shape = fieldShape, tint = Color(0xD9FFFFFF))
                    .clickable { inputFocus.requestFocus() }
                    .padding(start = 6.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(40.dp).clip(CircleShape).clickable(enabled = !busy) { pickImage() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "发图片", tint = TgIcon, modifier = Modifier.size(22.dp))
                }
                androidx.compose.foundation.layout.Box(
                    Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.CenterStart,
                ) {
                BasicTextField(
                    value = inputField,
                    onValueChange = {
                        inputField = it
                        onInput(it.text)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(inputFocus),
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 15.sp, color = Color(0xFF1A1A1A)),
                    cursorBrush = SolidColor(TgBlue),
                    decorationBox = { inner ->
                        if (inputField.text.isEmpty()) Text("说点什么…", fontSize = 15.sp, color = TgGrey)
                        inner()
                    },
                )
            }
            Spacer(Modifier.width(8.dp))
            Row(
                Modifier
                    .height(56.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(if (busy) TgSendIdle else TgBlue)
                    .clickable(enabled = !busy) {
                        if (settings.rpMulti) {
                            if (input.isNotBlank()) {
                                pendingSend.add(input.trim())
                                onInput("")
                            }
                        } else {
                            onSend()
                        }
                    }
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.Send,
                    contentDescription = "发送",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("发送", fontSize = 14.sp, color = Color.White, fontWeight = FontWeight.Medium)
            }
        }
        }
        }
    }
        editIndex?.let { index ->
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0x5516181B))
                    .clickable { editIndex = null }
                    .imePadding(),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier
                        .padding(20.dp)
                        .widthIn(max = 460.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.White)
                        .clickable { }
                        .padding(16.dp),
                ) {
                    Text("编辑这条消息", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(10.dp))
                    MoxField("内容", editText, { editText = it }, multiline = true)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MoxPrimaryButton("保存") {
                            val text = editText.trim()
                            if (text.isNotEmpty()) onEditMessage(index, text)
                            editIndex = null
                        }
                        MoxChip("取消") { editIndex = null }
                    }
                }
            }
        }
        if (modelPicker) {
            val cached = settings.models.split(",").filter { it.isNotBlank() }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0x5516181B))
                    .clickable { modelPicker = false },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier
                        .padding(20.dp)
                        .widthIn(max = 460.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.White)
                        .clickable { }
                        .padding(16.dp),
                ) {
                    Text("切换模型", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text("只影响这个会话的下一句", fontSize = 12.sp, color = TgGrey)
                    Spacer(Modifier.height(10.dp))
                    if (cached.isEmpty()) {
                        Text("还没拉过模型列表。去「设置 → 接口配置」点一次「拉取模型列表」。", fontSize = 13.sp, color = TgGrey)
                    } else {
                        LazyColumn(Modifier.heightIn(max = 320.dp)) {
                            items(cached) { id ->
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            settings.model = id
                                            settings.saveApi()
                                            modelPicker = false
                                        }
                                        .padding(vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(id, fontSize = 14.sp, color = Color(0xFF1A1A1A), modifier = Modifier.weight(1f))
                                    if (settings.model == id) Text("使用中", fontSize = 11.sp, color = TgBlue)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    MoxChip("关闭") { modelPicker = false }
                }
            }
        }
        menuIndex?.let { index ->
            val msg = history.getOrNull(index)
            if (msg != null) {
                val isFav = favKeys.contains(open.key to msg.ts)
                val title = extras.title.ifBlank { open.title }
                MessageActionSheet(
                    title = title,
                    subtitle = buildString {
                        if (msg.ts > 0) append(fmtClock(msg.ts))
                        if (msg.ts > 0) append(" · ")
                        append(if (msg.role == "user") "我" else msg.speaker.ifBlank { open.title })
                    },
                    actions = buildList {
                        add(
                            SheetAction("复制全文", icon = Icons.Outlined.ContentCopy) {
                                onCopy(msg.text)
                                menuIndex = null
                            },
                        )
                        add(
                            SheetAction("编辑", icon = Icons.Outlined.Edit) {
                                editText = msg.text
                                editIndex = historyStart + index
                                menuIndex = null
                            },
                        )
                        if (msg.text.isNotBlank()) {
                            add(
                                SheetAction(
                                    if (isFav) "取消收藏" else "收藏",
                                    icon = Icons.Outlined.Star,
                                ) {
                                    extras.favorites.toggle(
                                        FavoriteItem(
                                            convKey = open.key,
                                            title = title,
                                            role = msg.role,
                                            speaker = msg.speaker,
                                            text = msg.text,
                                            ts = msg.ts,
                                        ),
                                    )
                                    menuIndex = null
                                },
                            )
                        }
                        if (msg.role != "user" && msg.text.isNotBlank() && ttsAvailable()) {
                            add(
                                SheetAction("朗读这条", icon = Icons.Outlined.VolumeUp) {
                                    speakText(msg.text)
                                    menuIndex = null
                                },
                            )
                            add(
                                SheetAction("停止朗读", icon = Icons.Outlined.Stop) {
                                    stopSpeaking()
                                    menuIndex = null
                                },
                            )
                        }
                        add(
                            SheetAction("分享这条", icon = Icons.Outlined.Share) {
                                shareText(ConversationExport.markdown(title, settings.userName, listOf(msg)))
                                menuIndex = null
                            },
                        )
                        if (open.card != null) {
                            add(
                                SheetAction("从这条分叉", "把这条之前的历史复制成一个新会话", icon = Icons.Outlined.CallSplit) {
                                    menuIndex = null
                                    extras.onFork(historyStart + index)
                                },
                            )
                        }
                        add(
                            SheetAction("多选", icon = MultiSelectIcon) {
                                selectedIndices = setOf(historyStart + index)
                                menuIndex = null
                            },
                        )
                        add(
                            SheetAction("删除", icon = Icons.Outlined.Delete, danger = true) {
                                onDeleteMessage(historyStart + index)
                                menuIndex = null
                            },
                        )
                    },
                    onDismiss = { menuIndex = null },
                )
            }
        }
    }
}

private val TgBlue = Color(0xFF33B6FF)
private val TgSendIdle = Color(0xFFB8DFFF)
private val TgHairline = Color(0xFFE9ECEF)
private val TgIcon = Color(0xFF3F4650)
private val TgPanel = Color(0xFFF5F6F8)
private val TgBubble = Color(0xFFF2F3F5)
private val TgMineBubble = Color(0xFFE4EFFF)
private val TgMineText = Color(0xFF10233F)
private val TgAvatarPalette = listOf(
    Color(0xFF5B8DEF), Color(0xFF7C9CF5), Color(0xFF4FB6A8), Color(0xFFE0A24E),
    Color(0xFFE07A8B), Color(0xFF9B7BE0), Color(0xFF5BB8E0), Color(0xFF7FA65A),
)

/** 按名字散列取一个稳定、柔和的头像一个色。 */
private fun avatarColorFor(seed: String): Color =
    TgAvatarPalette[(seed.hashCode() and 0x7fffffff) % TgAvatarPalette.size]
private val TgBorder = Color(0xFFE3E5EA)
private val TgPillBg = Color(0xFFF0F2F5)
private val TgPill = Color(0xFFF2F3F5)
private val TgGrey = Color(0xFF8A8A8A)
private val TgInputGrey = Color(0xFFE6E6E6)
private val TgDivider = Color(0xFFEDEDED)
private val TgSelected = Color(0xFFEFF7FF)

/** 一条消息：胶囊气泡，时间做成小胶囊放在气泡下方。 */
@Composable
private fun TelegramMessageRow(
    open: OpenChat,
    msg: StoredMessage,
    index: Int,
    isLast: Boolean,
    busy: Boolean,
    showAvatar: Boolean,
    groupStart: Boolean = true,
    groupEnd: Boolean = true,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onTap: () -> Unit = {},
    onLongPress: () -> Unit,
    onSelectVariant: (Int, Int) -> Unit,
) {
    if (msg.role == "narrator") {
        Text(
            msg.text,
            fontSize = 13.sp,
            fontStyle = FontStyle.Italic,
            textAlign = TextAlign.Center,
            color = TgGrey,
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(index) { detectTapGestures(onTap = { onTap() }, onLongPress = { onLongPress() }) }
                .padding(horizontal = 24.dp, vertical = 2.dp),
        )
        return
    }
    val mine = msg.role == "user"
    // 只有「组尾那一角」是尖的当尾巴，其它三个角永远圆
    val round = LocalAppEnv.current.settings.bubbleRadius.dp
    val tail = 7.dp
    val bubbleShape = if (mine) {
        RoundedCornerShape(
            topStart = round, topEnd = round,
            bottomEnd = if (groupEnd) tail else round,
            bottomStart = round,
        )
    } else {
        RoundedCornerShape(
            topStart = round, topEnd = round,
            bottomEnd = round,
            bottomStart = if (groupEnd) tail else round,
        )
    }
    Row(
        Modifier.fillMaxWidth().padding(top = if (groupStart) 8.dp else 2.dp),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (selectionMode && mine) {
            Box(Modifier.padding(end = 8.dp, bottom = 6.dp)) { SelectionDot(selected) }
        }
        if (!mine) {
            if (selectionMode) {
                Box(Modifier.padding(end = 8.dp, bottom = 6.dp)) { SelectionDot(selected) }
            }
            val speaker = msg.speaker.ifBlank { open.title }
            val speakerImage = if (open.group != null) open.memberImages[speaker].orEmpty() else open.avatarImage
            if (showAvatar) {
                TelegramAvatar(speaker.take(1), avatarColorFor(speaker), 40.dp, image = speakerImage)
            } else {
                Spacer(Modifier.width(40.dp))
            }
            Spacer(Modifier.width(8.dp))
        }
        Column(horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
            Column(
                Modifier
                    .widthIn(max = 520.dp)
                    .pointerInput(index) { detectTapGestures(onTap = { onTap() }, onLongPress = { onLongPress() }) }
                    .border(
                        if (selectionMode && selected) 2.dp else 0.dp,
                        if (selectionMode && selected) TgBlue else Color.Transparent,
                        bubbleShape,
                    )
                    .background(if (mine) Color(0xF2E4EFFF) else Color(0xF7FFFFFF), bubbleShape)
                    .border(1.dp, if (mine) Color(0xFFD3E3FF) else Color(0xFFEFF1F4), bubbleShape)
                    .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
            ) {
                if (!mine && open.group != null && msg.speaker.isNotBlank()) {
                    Text(msg.speaker, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TgBlue)
                    Spacer(Modifier.height(2.dp))
                }
                if (msg.reasoning.isNotBlank()) {
                    var thinkOpen by remember(index) { mutableStateOf(false) }
                    Text(
                        if (thinkOpen) "收起思考" else "思考过程",
                        fontSize = 11.sp,
                        color = TgGrey,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(TgPill)
                            .clickable { thinkOpen = !thinkOpen }
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                    if (thinkOpen) {
                        Spacer(Modifier.height(6.dp))
                        Text(msg.reasoning, fontSize = 12.sp, color = TgGrey)
                        Spacer(Modifier.height(6.dp))
                    }
                }
                if (msg.imagePath.isNotBlank()) {
                    LocalImage(
                        path = msg.imagePath,
                        modifier = Modifier.size(180.dp).clip(RoundedCornerShape(18.dp)),
                    )
                    Spacer(Modifier.height(6.dp))
                }
                if (msg.text.isNotBlank()) {
                    MoxMarkdown(
                        msg.text,
                        color = if (mine) TgMineText else Color(0xFF1A1A1A),
                        fontSize = 15f,
                    )
                }
            }
            if (msg.variants.size > 1) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "‹",
                        fontSize = 14.sp,
                        color = TgGrey,
                        modifier = Modifier.clickable {
                            onSelectVariant(index, (msg.variantIndex - 1).coerceAtLeast(0))
                        }.padding(horizontal = 6.dp),
                    )
                    Text("${msg.variantIndex + 1}/${msg.variants.size}", fontSize = 10.sp, color = TgGrey)
                    Text(
                        "›",
                        fontSize = 14.sp,
                        color = TgGrey,
                        modifier = Modifier.clickable {
                            onSelectVariant(index, (msg.variantIndex + 1).coerceAtMost(msg.variants.size - 1))
                        }.padding(horizontal = 6.dp),
                    )
                }
            }
        }
        if (mine) {
            Spacer(Modifier.width(8.dp))
            TgUserAvatar(40.dp)
        }
    }
}

/** 细线返回箭头（40dp 圆形点击区，无底色）。 */
@Composable
private fun TgThinBack(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.size(40.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(18.dp)) {
            val stroke = 1.6.dp.toPx()
            val w = size.width
            val h = size.height
            drawLine(Color(0xFF16181C), Offset(w * 0.62f, h * 0.12f), Offset(w * 0.3f, h * 0.5f), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(Color(0xFF16181C), Offset(w * 0.3f, h * 0.5f), Offset(w * 0.62f, h * 0.88f), strokeWidth = stroke, cap = StrokeCap.Round)
        }
    }
}

/** 细线三杠菜单（40dp 圆形点击区，无底色）。 */
@Composable
private fun TgThinMenu(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.size(40.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(18.dp)) {
            val stroke = 1.4.dp.toPx()
            val w = size.width
            listOf(0.18f, 0.5f, 0.82f).forEach { f ->
                drawLine(
                    Color(0xFF16181C),
                    Offset(stroke / 2, size.height * f),
                    Offset(w - stroke / 2, size.height * f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

/** 圆形图标按钮：默认白圈浮起，bare=true 时只剩极简黑色线条。 */
@Composable
private fun TgCircleButton(icon: ImageVector, label: String, bare: Boolean = false, onClick: () -> Unit) {
    val base = Modifier.size(38.dp).clip(CircleShape)
    Box(
        if (bare) base.clickable(onClick = onClick)
        else base
            .shadow(3.dp, CircleShape, clip = false)
            .background(Color.White, CircleShape)
            .border(1.dp, TgHairline, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = Color(0xFF16181C), modifier = Modifier.size(21.dp))
    }
}

/** 用户头像：上传的图片优先，否则浅灰圆 + 首字。 */
@Composable
private fun TgUserAvatar(size: Dp, onClick: (() -> Unit)? = null) {
    val env = LocalAppEnv.current
    val account = remember { AccountStore(env.store) }
    val path = account.avatarPath
    dev.ink.moxianji.designsystem.MoxAvatar(
        imagePath = path.ifBlank { null },
        fallback = account.nickname.ifBlank { env.settings.userName },
        color = TgBlue,
        size = size,
        onClick = onClick,
    )
}

/** 胶囊里的小头像：白底细描边 + 黑色线条，和右边的三杠统一。 */
@Composable
private fun TgMiniAvatar(size: Dp) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.White, CircleShape)
            .border(1.dp, TgHairline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Outlined.Person,
            contentDescription = null,
            tint = Color(0xFF16181C),
            modifier = Modifier.size(size * 0.55f),
        )
    }
}

/** 会话设置一页：针对这个好友（或群）的调整，从聊天页三杠进入。 */
@Composable
private fun ChatSettingsPane(
    open: OpenChat,
    settings: AppSettings,
    summarizing: Boolean,
    loreHits: List<String>,
    onBack: () -> Unit,
    onToggleThink: () -> Unit,
    onToggleSearch: () -> Unit,
    onSummarize: () -> Unit,
    onContinue: () -> Unit,
    onRegenerate: () -> Unit,
    onClearChat: () -> Unit,
    onManage: (() -> Unit)? = null,
    onDeleteGroup: (() -> Unit)? = null,
    onOpenMemory: (() -> Unit)? = null,
    onSwitchModel: (() -> Unit)? = null,
    onChangeAvatar: ((String) -> Unit)? = null,
    onChangeBg: ((String) -> Unit)? = null,
    onCardRp: ((String, String) -> Unit)? = null,
    onOpenFavorites: (() -> Unit)? = null,
    onDeleteFork: (() -> Unit)? = null,
    resolvedTitle: String = "",
    onRenameTitle: ((String) -> Unit)? = null,
    autoTitle: Boolean = true,
    onToggleAutoTitle: (() -> Unit)? = null,
) {
    var showLore by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var renameOpen by remember { mutableStateOf(false) }
    var titleDraft by remember(resolvedTitle) { mutableStateOf(resolvedTitle) }
    Column(Modifier.fillMaxSize().background(Color(0xFFF5F6F8))) {
        MoxBar("会话设置", resolvedTitle.ifBlank { open.title }, onBack)
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TelegramAvatar(open.avatar, hexColor(open.avatarColor), 56.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(resolvedTitle.ifBlank { open.title }, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(
                            if (open.group != null) "${open.group.memberIds.size} 位成员" else "在线",
                            fontSize = 12.sp,
                            color = TgGrey,
                        )
                    }
                }
            }
            item {
                TgSection("对话") {
                    TgTextRow("深度思考", if (settings.deepThink) "开" else "关", onClick = onToggleThink)
                    TgTextRow("联网", if (settings.webSearch) "开" else "关", onClick = onToggleSearch)
                    if (onOpenMemory != null) {
                        TgTextRow("记忆", "候选箱 · 记忆库", onClick = onOpenMemory)
                    }
                    if (onSwitchModel != null) {
                        TgTextRow("模型", settings.model.ifBlank { "未设置" }, onClick = onSwitchModel)
                    }
                    if (onRenameTitle != null) {
                        TgTextRow("会话标题", resolvedTitle.ifBlank { "未命名" }, onClick = { titleDraft = resolvedTitle; renameOpen = true })
                    }
                    if (onToggleAutoTitle != null) {
                        TgTextRow("自动起标题", if (autoTitle) "开" else "关", onClick = onToggleAutoTitle)
                    }
                    if (onOpenFavorites != null) {
                        TgTextRow("收藏消息", "长按消息就能收藏", onClick = onOpenFavorites)
                    }
                    if (renameOpen && onRenameTitle != null) {
                        Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                            MoxField(
                                "会话标题",
                                titleDraft,
                                { titleDraft = it.take(24) },
                                placeholder = "起个短一点的名字",
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MoxPrimaryButton("保存") {
                                    onRenameTitle(titleDraft.trim())
                                    renameOpen = false
                                }
                                MoxChip("取消") { renameOpen = false }
                            }
                        }
                    }
                    TgTextRow(
                        "扮演场景",
                        if (settings.rpScene == "online") "线上聊天" else "线下见面",
                        onClick = {
                            settings.rpScene = if (settings.rpScene == "online") "offline" else "online"
                            settings.saveRp()
                        },
                    )
                    TgTextRow(
                        "连发模式",
                        if (settings.rpMulti) "开" else "关",
                        onClick = {
                            settings.rpMulti = !settings.rpMulti
                            settings.saveRp()
                        },
                    )
                    if (onChangeBg != null && open.card != null) {
                        val pickBg = rememberImagePicker { bytes ->
                            val path = saveImageBytes(bytes)
                            if (path.isNotBlank()) onChangeBg(path)
                        }
                        TgTextRow("聊天背景", if (open.card?.bgImage.isNullOrBlank()) "默认" else "已自定义", onClick = pickBg)
                        TgTextRow("恢复默认背景", "", onClick = { onChangeBg("") })
                    }
                    if (onChangeAvatar != null && open.card != null) {
                        val pickCardAvatar = rememberImagePicker { bytes ->
                            val path = saveImageBytes(bytes)
                            if (path.isNotBlank()) onChangeAvatar(path)
                        }
                        TgTextRow("角色头像", "点一下换图片", onClick = pickCardAvatar)
                    }
                }
            }
            item {
                TgSection("操作") {
                    TgTextRow("记忆总结", if (summarizing) "进行中…" else "", onClick = { if (!summarizing) onSummarize() })
                    TgTextRow("继续生成", "", onClick = onContinue)
                    TgTextRow("重新生成", "", onClick = onRegenerate)
                    TgTextRow("清空聊天记录", "", danger = true, onClick = onClearChat)
                }
            }
            item {
                TgSection("场景设定") {
                    MoxField(
                        "地点 / 时间 / 关系（会写进提示词）",
                        settings.rpSetting,
                        {
                            settings.rpSetting = it
                            settings.saveRp()
                        },
                        placeholder = "例如：周末傍晚，街角咖啡店，认识三个月",
                        multiline = true,
                    )
                }
            }
            if (onCardRp != null && open.card != null) {
                item {
                    TgSection("这个角色专属") {
                        TgTextRow(
                            "场景",
                            when (open.card?.rpScene) {
                                "online" -> "线上聊天"
                                "offline" -> "线下见面"
                                else -> "跟随全局"
                            },
                            onClick = {
                                val next = when (open.card?.rpScene) {
                                    "" -> "offline"
                                    "offline" -> "online"
                                    else -> ""
                                }
                                onCardRp(next, open.card?.rpSetting.orEmpty())
                            },
                        )
                        MoxField(
                            "专属场景设定",
                            open.card?.rpSetting.orEmpty(),
                            { text -> onCardRp(open.card?.rpScene.orEmpty(), text) },
                            placeholder = "可空；空 = 用全局设定",
                            multiline = true,
                        )
                    }
                }
            }
            if (loreHits.isNotEmpty()) {
                item {
                    TgSection("设定命中（${loreHits.size}）") {
                        TgTextRow(if (showLore) "收起" else "展开查看", "", onClick = { showLore = !showLore })
                        if (showLore) {
                            loreHits.forEach {
                                Text(
                                    it,
                                    fontSize = 12.sp,
                                    color = TgGrey,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }
            }
            if (onDeleteFork != null) {
                item {
                    TgSection("分支") {
                        TgTextRow("删除这个分支", "这个分支的聊天记录会一起删掉", danger = true, onClick = { onDeleteFork?.invoke() })
                    }
                }
            }
            if (onManage != null) {
                item {
                    TgSection("群聊") {
                        TgTextRow("管理会话（改名 / 成员）", "", onClick = onManage)
                        TgTextRow(
                            if (confirmDelete) "点一下确认解散" else "解散群聊",
                            "",
                            danger = true,
                            onClick = { if (confirmDelete) onDeleteGroup?.invoke() else confirmDelete = true },
                        )
                    }
                }
            }
        }
    }
}

/** 设置分组：标题 + 白色圆角卡片。 */
@Composable
private fun TgSection(title: String, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column {
        Text(
            title,
            fontSize = 12.sp,
            color = TgGrey,
            modifier = Modifier.padding(start = 6.dp, bottom = 6.dp),
        )
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White),
        ) { content() }
    }
}

/** 设置行：左标题，右值，点击执行。 */
@Composable
private fun TgTextRow(title: String, value: String, danger: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            fontSize = 15.sp,
            color = if (danger) Color(0xFFD9534F) else Color(0xFF1A1A1A),
            modifier = Modifier.weight(1f),
        )
        Text(value, fontSize = 13.sp, color = TgGrey)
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
        MxPanel(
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
            MoxTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "群名",
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "选成员（至少 2 个）",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.mox.textSecondary,
            )
            Spacer(Modifier.height(6.dp))
            Column(Modifier.height(260.dp)) {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(characters) { card ->
                        val on = picked.value.contains(card.id)
                        MxPanel(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 14.dp,
                            color = if (on) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                        ) {
                            MxRow(
                                title = card.name,
                                startAction = { TelegramAvatar(card.avatar, hexColor(card.avatarColor), 36.dp) },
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
                MxAction(
                    text = "创建",
                    enabled = picked.value.size >= 2,
                    onClick = { onCreate(name, picked.value.toList()) },
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    if (picked.value.size >= 2) "${picked.value.size} 位成员" else "至少选 2 个角色",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.mox.textSecondary,
                )
            }
        }
    }
}

/** 告诉模型能调用哪些本机工具，以及不要把源码丢给用户。 */
private const val AgentToolsPrompt =
    "你可以调用本机工具：用 \u0060\u0060\u0060widget {\"name\":\"名称\",\"kind\":\"note\",\"text\":\"内容\"} \u0060\u0060\u0060 创建桌面组件；" +
        "用 \u0060\u0060\u0060html ... \u0060\u0060\u0060 创建可直接打开的 HTML 小应用。" +
        "调用工具时不要向用户展示任何源码，直接说「做好了什么」。"

private const val PAGE_SIZE = 80

private fun hexColor(hex: String): Color {
    val value = hex.removePrefix("#").toLongOrNull(16) ?: 0x2A2E34
    return Color(0xFF000000 or value)
}
