package dev.ink.moxianji

import dev.ink.moxianji.domain.tavern.PngCharacterCard

import dev.ink.moxianji.designsystem.MoxAccent
import dev.ink.moxianji.designsystem.MoxAvatar
import dev.ink.moxianji.designsystem.MoxBar
import dev.ink.moxianji.designsystem.MoxBg
import dev.ink.moxianji.designsystem.MoxChip
import dev.ink.moxianji.designsystem.MoxField
import dev.ink.moxianji.designsystem.MoxGroup
import dev.ink.moxianji.designsystem.MoxHairline
import dev.ink.moxianji.designsystem.MoxInk
import dev.ink.moxianji.designsystem.MoxNavRow
import dev.ink.moxianji.designsystem.MoxNotice
import dev.ink.moxianji.designsystem.MoxPrimaryButton
import dev.ink.moxianji.designsystem.MoxSection
import dev.ink.moxianji.designsystem.MoxSub

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Tabs = listOf("角色", "世界书", "预设", "正则")

private fun tabHint(tab: Int): String = when (tab) {
    0 -> "角色卡：决定谁陪你聊，人设、开场白、头像都在这里。点角色进编辑，右上「＋新建」。"
    1 -> "世界书：关键词触发或常驻的设定，聊天时自动带进提示词。"
    2 -> "预设：采样参数和分层提示块，决定模型怎么写。"
    else -> "正则规则：把回复里的固定文本替换掉，比如去掉某种标记。"
}

private val DialogShape = RoundedCornerShape(20.dp)

/** 头像底色：用户填的 hex，填错就用强调色。 */
private fun tavernColor(hex: String): Color {
    val clean = hex.removePrefix("#")
    val value = clean.toLongOrNull(16) ?: return MoxAccent
    return Color(0xFF000000 or value)
}

/** 分组卡里带头像的一行（其余列表行走 MoxNavRow）。 */
@Composable
private fun TavernAvatarRow(
    avatarImage: String,
    name: String,
    colorHex: String,
    subtitle: String?,
    showDivider: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MoxAvatar(imagePath = avatarImage, fallback = name, color = tavernColor(colorHex), size = 44.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                name,
                fontSize = 15.sp,
                color = MoxInk,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, fontSize = 12.sp, color = MoxSub, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Icon(
            Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = MoxHairline,
            modifier = Modifier.size(18.dp),
        )
    }
    if (showDivider) {
        Box(Modifier.fillMaxWidth().padding(start = 70.dp).height(1.dp).background(MoxHairline))
    }
}

/** 编辑器：整页滑道（和列表页同一套顶栏），不再用弹窗。 */
@Composable
private fun TavernDialog(
    title: String,
    onClose: () -> Unit,
    subtitle: String? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().background(MoxBg)) {
        MoxBar(title, subtitle, onClose)
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp),
        ) {
            content()
        }
    }
}

/** 弹窗底部：主按钮 + 取消/删除胶囊。 */
@Composable
private fun TavernFooter(
    onSave: () -> Unit,
    onClose: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
        MoxPrimaryButton("保存", onClick = onSave)
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            if (onDelete != null) {
                MoxChip("删除") { onDelete() }
            }
            MoxChip("取消") { onClose() }
        }
    }
}

/** 角色应用：角色卡 / 世界书 / 预设 / 正则（酒馆标准）。 */
@Composable
fun TavernScreen(
    tavern: TavernStore,
    onBack: () -> Unit,
    initialTab: Int = 0,
    lockTab: Boolean = false,
) {
    var tab by remember { mutableStateOf(initialTab) }
    var hintOpen by remember { mutableStateOf(true) }
    var importNotice by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<CharacterCard?>(null) }
    var editingBook by remember { mutableStateOf<Lorebook?>(null) }
    var editingPreset by remember { mutableStateOf<Preset?>(null) }
    var editingRegex by remember { mutableStateOf<RegexRule?>(null) }
    val pickTavernFile = rememberFilePicker { bytes, fileName ->
        importNotice = importTavernFile(bytes, fileName, tavern)
    }

    val subtitle = when (tab) {
        0 -> "${tavern.characters.size} 个角色"
        1 -> "${tavern.lorebooks.size} 本世界书"
        2 -> "${tavern.presets.size} 个预设"
        else -> "${tavern.regexes.size} 条正则"
    }

    Column(Modifier.fillMaxSize().background(MoxBg)) {
        MoxBar(
            title = if (lockTab) Tabs.getOrNull(tab) ?: "角色" else "角色卡",
            subtitle = subtitle,
            onBack = onBack,
            trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MoxChip("导入") { pickTavernFile() }
                    MoxChip("新建", selected = true) {
                        when (tab) {
                            0 -> editing = CharacterCard(id = "", name = "新角色")
                            1 -> tavern.addLorebook("新世界书")
                            2 -> tavern.addPreset()
                            else -> tavern.addRegex()
                        }
                    }
                }
            },
        )
        importNotice?.let { message ->
            Box(Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) {
                MoxNotice(message, error = message.startsWith("认不出") || message.endsWith("失败"))
            }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Tabs.forEachIndexed { index, label ->
                MoxChip(label, selected = tab == index) {
                    tab = index
                    importNotice = null
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        when (tab) {
            0 -> CharactersTab(tavern, onEdit = { editing = it })
            1 -> LoreTab(tavern, onEdit = { editingBook = it })
            2 -> PresetsTab(tavern, onEdit = { editingPreset = it })
            else -> RegexTab(tavern, onEdit = { editingRegex = it })
        }
    }

    editing?.let { card ->
        CharacterEditor(
            card = card,
            tavern = tavern,
            onClose = { editing = null },
        )
    }
    editingBook?.let { book ->
        LorebookEditor(book = book, tavern = tavern, onClose = { editingBook = null })
    }
    editingPreset?.let { preset ->
        PresetEditor(preset = preset, tavern = tavern, onClose = { editingPreset = null })
    }
    editingRegex?.let { rule ->
        RegexEditor(rule = rule, tavern = tavern, onClose = { editingRegex = null })
    }
}

@Composable
private fun CharactersTab(tavern: TavernStore, onEdit: (CharacterCard) -> Unit) {
    val list = tavern.characters.toList()
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { MoxSection("全部角色") }
        if (list.isEmpty()) {
            item { MoxNotice("还没有角色，点右上角新建。") }
        } else {
            item {
                MoxGroup {
                    list.forEachIndexed { index, card ->
                        val summary = listOfNotNull(
                            if (card.builtin) "内置" else null,
                            card.description.take(40).ifBlank { "未填写人设" },
                        ).joinToString(" · ")
                        TavernAvatarRow(
                            avatarImage = card.avatarImage,
                            name = card.name,
                            colorHex = card.avatarColor,
                            subtitle = summary,
                            showDivider = index != list.lastIndex,
                            onClick = { onEdit(card) },
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun CharacterEditor(card: CharacterCard, tavern: TavernStore, onClose: () -> Unit) {
    var draft by remember { mutableStateOf(card) }
    val pickAvatar = rememberImagePicker { bytes ->
        val path = saveImageBytes(bytes)
        if (path.isNotBlank()) draft = draft.copy(avatarImage = path)
    }
    TavernDialog(
        title = if (card.id.isBlank()) "新建角色" else "编辑角色",
        onClose = onClose,
    ) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MoxAvatar(draft.avatarImage, draft.name, tavernColor(draft.avatarColor), 56.dp)
                    Spacer(Modifier.width(12.dp))
                    MoxChip("更换头像") { pickAvatar() }
                }
                MoxField("名字", draft.name, { draft = draft.copy(name = it) }, placeholder = "角色名字")
                MoxField("头像底色", draft.avatarColor, { draft = draft.copy(avatarColor = it) }, placeholder = "例如 2F63C8")
                MoxField(
                    "人设",
                    draft.description,
                    { draft = draft.copy(description = it) },
                    placeholder = "这个角色是谁、怎么说话",
                    multiline = true,
                )
                MoxField("性格", draft.personality, { draft = draft.copy(personality = it) }, placeholder = "可空")
                MoxField("场景", draft.scenario, { draft = draft.copy(scenario = it) }, placeholder = "可空")
                MoxField("开场白", draft.firstMes, { draft = draft.copy(firstMes = it) }, multiline = true)
                MoxField("对话示例", draft.mesExample, { draft = draft.copy(mesExample = it) }, multiline = true)
                MoxField("系统提示", draft.systemPrompt, { draft = draft.copy(systemPrompt = it) }, multiline = true)
                MoxField("末尾提醒", draft.postHistory, { draft = draft.copy(postHistory = it) }, multiline = true)
                MoxField(
                    "备选开场白",
                    draft.alternateGreetings.joinToString("\n"),
                    { draft = draft.copy(alternateGreetings = it.split("\n").filter { l -> l.isNotBlank() }) },
                    placeholder = "每行一条，可空",
                    multiline = true,
                )
                MoxField(
                    "标签",
                    draft.tags.joinToString(","),
                    {
                        draft = draft.copy(
                            tags = it.split(",", "，").map { t -> t.trim() }.filter { t -> t.isNotBlank() },
                        )
                    },
                    placeholder = "用逗号分隔，可空",
                )
                MoxField(
                    "长期记忆",
                    draft.memory,
                    { draft = draft.copy(memory = it) },
                    placeholder = "聊天里点「记忆」会自动总结",
                    multiline = true,
                )
                MoxField("模型", draft.model, { draft = draft.copy(model = it) }, placeholder = "留空用全局模型")
                Text(
                    "关联世界书",
                    fontSize = 12.sp,
                    color = MoxSub,
                    modifier = Modifier.padding(start = 14.dp, top = 8.dp, bottom = 8.dp),
                )
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MoxChip("不关联", selected = draft.lorebookId.isBlank()) {
                        draft = draft.copy(lorebookId = "")
                    }
                    tavern.lorebooks.forEach { book ->
                        MoxChip(book.name, selected = draft.lorebookId == book.id) {
                            draft = draft.copy(lorebookId = book.id)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "关联预设",
                    fontSize = 12.sp,
                    color = MoxSub,
                    modifier = Modifier.padding(start = 14.dp, bottom = 8.dp),
                )
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    tavern.presets.forEach { preset ->
                        MoxChip(preset.name, selected = draft.presetId == preset.id) {
                            draft = draft.copy(presetId = preset.id)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MoxChip("导出 JSON") { copyToClipboard(CharacterJson.export(draft)) }
                    MoxChip("从剪贴板导入") {
                        CharacterJson.import(clipboardText(), draft.id.ifBlank { "c${tavern.characters.size + 1}" })
                            ?.let { draft = it.copy(id = draft.id) }
                    }
                }
                TavernFooter(
                    onSave = {
                        if (card.id.isBlank()) {
                            tavern.addCharacter(draft.copy(firstMes = draft.firstMes))
                        } else {
                            tavern.updateCharacter(draft)
                        }
                        onClose()
                    },
                    onClose = onClose,
                    onDelete = if (!card.builtin && card.id.isNotBlank()) {
                        {
                            tavern.removeCharacter(card.id)
                            onClose()
                        }
                    } else {
                        null
                    },
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun LoreTab(tavern: TavernStore, onEdit: (Lorebook) -> Unit) {
    val list = tavern.lorebooks.toList()
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { MoxSection("世界书") }
        if (list.isEmpty()) {
            item { MoxNotice("还没有世界书，点右上角新建。") }
        } else {
            item {
                MoxGroup {
                    list.forEachIndexed { index, book ->
                        MoxNavRow(
                            icon = Icons.Outlined.MenuBook,
                            title = book.name,
                            subtitle = "${book.entries.size} 条设定",
                            showDivider = index != list.lastIndex,
                        ) { onEdit(book) }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun LorebookEditor(book: Lorebook, tavern: TavernStore, onClose: () -> Unit) {
    var draft by remember { mutableStateOf(book) }
    TavernDialog(
        title = draft.name,
        subtitle = "${draft.entries.size} 条设定",
        onClose = onClose,
    ) {
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(draft.entries.toList()) { entry ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .padding(8.dp),
                ) {
                    MoxField(
                        "关键词",
                        entry.keys.joinToString(","),
                        { text ->
                            draft = draft.copy(
                                entries = draft.entries.map {
                                    if (it.id == entry.id) {
                                        it.copy(
                                            keys = text.split(",", "，").map { k -> k.trim() }
                                                .filter { k -> k.isNotBlank() },
                                        )
                                    } else {
                                        it
                                    }
                                },
                            )
                        },
                        placeholder = "用逗号分隔",
                    )
                    MoxField(
                        "内容",
                        entry.content,
                        { text ->
                            draft = draft.copy(
                                entries = draft.entries.map {
                                    if (it.id == entry.id) it.copy(content = text) else it
                                },
                            )
                        },
                        multiline = true,
                    )
                    Row(Modifier.fillMaxWidth()) {
                        Box(Modifier.weight(1f)) {
                            MoxField(
                                "插入深度",
                                entry.depth.toString(),
                                { text ->
                                    val depth = text.toIntOrNull() ?: 0
                                    draft = draft.copy(
                                        entries = draft.entries.map {
                                            if (it.id == entry.id) it.copy(depth = depth) else it
                                        },
                                    )
                                },
                                placeholder = "0 表示末尾",
                            )
                        }
                        Box(Modifier.weight(1f)) {
                            MoxField(
                                "触发概率",
                                entry.probability.toString(),
                                { text ->
                                    val probability = text.toFloatOrNull()?.coerceIn(0f, 1f) ?: 1f
                                    draft = draft.copy(
                                        entries = draft.entries.map {
                                            if (it.id == entry.id) it.copy(probability = probability) else it
                                        },
                                    )
                                },
                                placeholder = "0 到 1",
                            )
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MoxChip(if (entry.enabled) "已启用" else "已停用", selected = entry.enabled) {
                            draft = draft.copy(
                                entries = draft.entries.map {
                                    if (it.id == entry.id) it.copy(enabled = !it.enabled) else it
                                },
                            )
                        }
                        MoxChip(if (entry.constant) "常驻" else "关键词触发", selected = entry.constant) {
                            draft = draft.copy(
                                entries = draft.entries.map {
                                    if (it.id == entry.id) it.copy(constant = !it.constant) else it
                                },
                            )
                        }
                        MoxChip("删除") {
                            draft = draft.copy(entries = draft.entries.filter { it.id != entry.id })
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)) {
                    MoxChip("添加一条设定") {
                        draft = draft.copy(
                            entries = draft.entries + LoreEntry(
                                id = "e${draft.entries.size + 1}",
                                keys = emptyList(),
                                content = "",
                                order = draft.entries.size * 10,
                            ),
                        )
                    }
                }
            }
            item {
                TavernFooter(
                    onSave = { tavern.updateLorebook(draft); onClose() },
                    onClose = onClose,
                )
            }
        }
    }
}

@Composable
private fun PresetsTab(tavern: TavernStore, onEdit: (Preset) -> Unit) {
    val list = tavern.presets.toList()
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { MoxSection("预设") }
        if (list.isEmpty()) {
            item { MoxNotice("还没有预设，点右上角新建。") }
        } else {
            item {
                MoxGroup {
                    list.forEachIndexed { index, preset ->
                        val summary = listOfNotNull(
                            if (preset.builtin) "内置" else null,
                            "温度 ${preset.temperature}",
                            "最多 ${preset.maxTokens} tokens",
                        ).joinToString(" · ")
                        MoxNavRow(
                            icon = Icons.Outlined.Settings,
                            title = preset.name,
                            subtitle = summary,
                            showDivider = index != list.lastIndex,
                        ) { onEdit(preset) }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun PresetEditor(preset: Preset, tavern: TavernStore, onClose: () -> Unit) {
    var draft by remember { mutableStateOf(preset) }
    TavernDialog(
        title = "编辑预设",
        subtitle = draft.name,
        onClose = onClose,
    ) {
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                MoxField("名字", draft.name, { draft = draft.copy(name = it) })
                MoxField("温度", draft.temperature.toString(), {
                    draft = draft.copy(temperature = it.toFloatOrNull() ?: draft.temperature)
                })
                MoxField("top_p", draft.topP.toString(), {
                    draft = draft.copy(topP = it.toFloatOrNull() ?: draft.topP)
                })
                MoxField("最大回复 tokens", draft.maxTokens.toString(), {
                    draft = draft.copy(maxTokens = it.toIntOrNull() ?: draft.maxTokens)
                })
                MoxField("系统提示", draft.systemPrompt, { draft = draft.copy(systemPrompt = it) }, multiline = true)
                Text(
                    "提示块",
                    fontSize = 12.sp,
                    color = MoxSub,
                    modifier = Modifier.padding(start = 14.dp, top = 8.dp, bottom = 8.dp),
                )
            }
            items(draft.prompts.toList()) { block ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .padding(8.dp),
                ) {
                    MoxField("块名字", block.name, { text ->
                        draft = draft.copy(
                            prompts = draft.prompts.map {
                                if (it.id == block.id) it.copy(name = text) else it
                            },
                        )
                    })
                    MoxField("内容", block.content, { text ->
                        draft = draft.copy(
                            prompts = draft.prompts.map {
                                if (it.id == block.id) it.copy(content = text) else it
                            },
                        )
                    }, placeholder = "可用 {{char}} {{user}}", multiline = true)
                    Row(Modifier.fillMaxWidth()) {
                        Box(Modifier.weight(1f)) {
                            MoxField("depth", block.depth.toString(), { text ->
                                val depth = text.toIntOrNull() ?: block.depth
                                draft = draft.copy(
                                    prompts = draft.prompts.map {
                                        if (it.id == block.id) it.copy(depth = depth) else it
                                    },
                                )
                            })
                        }
                        Box(Modifier.weight(1f)) {
                            MoxField("order", block.order.toString(), { text ->
                                val order = text.toIntOrNull() ?: block.order
                                draft = draft.copy(
                                    prompts = draft.prompts.map {
                                        if (it.id == block.id) it.copy(order = order) else it
                                    },
                                )
                            })
                        }
                        Box(Modifier.weight(1f)) {
                            MoxField("角色", block.role, { text ->
                                draft = draft.copy(
                                    prompts = draft.prompts.map {
                                        if (it.id == block.id) it.copy(role = text) else it
                                    },
                                )
                            })
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MoxChip(if (block.enabled) "已启用" else "已停用", selected = block.enabled) {
                            draft = draft.copy(
                                prompts = draft.prompts.map {
                                    if (it.id == block.id) it.copy(enabled = !it.enabled) else it
                                },
                            )
                        }
                        MoxChip("删除") {
                            draft = draft.copy(prompts = draft.prompts.filter { it.id != block.id })
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)) {
                    MoxChip("添加提示块") {
                        draft = draft.copy(
                            prompts = draft.prompts + PromptBlock(
                                id = "b${draft.prompts.size + 1}",
                                name = "新提示块",
                                content = "",
                                depth = 999,
                                order = draft.prompts.size,
                            ),
                        )
                    }
                }
            }
            item {
                TavernFooter(
                    onSave = { tavern.updatePreset(draft); onClose() },
                    onClose = onClose,
                    onDelete = if (!preset.builtin) {
                        {
                            tavern.removePreset(preset.id)
                            onClose()
                        }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

@Composable
private fun RegexTab(tavern: TavernStore, onEdit: (RegexRule) -> Unit) {
    val list = tavern.regexes.toList()
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { MoxSection("正则") }
        if (list.isEmpty()) {
            item { MoxNotice("还没有正则规则，点右上角新建。") }
        } else {
            item {
                MoxGroup {
                    list.forEachIndexed { index, rule ->
                        val summary = listOfNotNull(
                            if (rule.enabled) "已启用" else "已停用",
                            if (rule.find.isBlank()) null else rule.find,
                            if (rule.replace.isBlank()) null else "替换成 ${rule.replace}",
                        ).joinToString(" · ")
                        MoxNavRow(
                            icon = Icons.Outlined.Code,
                            title = rule.name,
                            subtitle = summary,
                            showDivider = index != list.lastIndex,
                        ) { onEdit(rule) }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun RegexEditor(rule: RegexRule, tavern: TavernStore, onClose: () -> Unit) {
    var draft by remember { mutableStateOf(rule) }
    TavernDialog(title = "正则规则", onClose = onClose) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            item {
                MoxField("名字", draft.name, { draft = draft.copy(name = it) })
                MoxField("查找", draft.find, { draft = draft.copy(find = it) }, placeholder = "正则表达式")
                MoxField("替换成", draft.replace, { draft = draft.copy(replace = it) }, placeholder = "可空")
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                ) {
                    MoxChip(if (draft.enabled) "已启用" else "已停用", selected = draft.enabled) {
                        draft = draft.copy(enabled = !draft.enabled)
                    }
                }
                TavernFooter(
                    onSave = { tavern.updateRegex(draft); onClose() },
                    onClose = onClose,
                    onDelete = {
                        tavern.removeRegex(rule.id)
                        onClose()
                    },
                )
            }
        }
    }
}

/** 从酒馆文件导入：PNG 角色卡 / JSON 角色卡 / 世界书 JSON。返回一句结果文案。 */
private fun importTavernFile(bytes: ByteArray, fileName: String, tavern: TavernStore): String {
    val pngJson = dev.ink.moxianji.domain.tavern.PngCharacterCard.extractJson(bytes)
    val raw = pngJson ?: bytes.decodeToString().trim().takeIf { it.startsWith("{") }
        ?: return "认不出这个文件（支持酒馆角色卡 PNG / JSON 和世界书 JSON）"
    return when {
        raw.contains("\"entries\"") -> {
            val book = tavern.addLorebook(fileName.substringBeforeLast('.').ifBlank { "导入的世界书" })
            val entries = parseWorldInfoEntries(raw)
            tavern.updateLorebook(book.copy(entries = entries))
            "已导入世界书「${book.name}」共 ${entries.size} 条"
        }
        else -> {
            val card = CharacterJson.import(raw, "")
            if (card == null) "角色卡解析失败" else {
                tavern.addCharacter(card)
                "已导入角色「${card.name}」"
            }
        }
    }
}

private fun jsonText(body: String, key: String): String? =
    Regex("\"$key\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").find(body)
        ?.groupValues?.get(1)
        ?.replace("\\n", "\n")?.replace("\\\"", "\"")?.replace("\\\\", "\\")

private fun jsonInt(body: String, key: String): Int? =
    Regex("\"$key\"\\s*:\\s*(-?\\d+)").find(body)?.groupValues?.get(1)?.toIntOrNull()

private fun jsonKeys(body: String): List<String> {
    val start = body.indexOf("\"key\"")
    if (start < 0) return emptyList()
    val arr = body.indexOf('[', start)
    val end = body.indexOf(']', arr)
    if (arr < 0 || end < 0) return emptyList()
    return Regex("\"((?:\\\\.|[^\"\\\\])*)\"").findAll(body.substring(arr, end))
        .map { it.groupValues[1] }.toList()
}

private fun parseWorldInfoEntries(raw: String): List<LoreEntry> {
    val out = mutableListOf<LoreEntry>()
    var seq = 0
    Regex("\"\\d+\"\\s*:\\s*\\{((?:[^{}]|\\{[^{}]*\\})*)\\}").findAll(raw).forEach { match ->
        val body = match.groupValues[1]
        val content = jsonText(body, "content") ?: return@forEach
        if (content.isBlank()) return@forEach
        seq += 1
        out.add(
            LoreEntry(
                id = "wi$seq",
                keys = jsonKeys(body),
                content = content,
                order = jsonInt(body, "order") ?: 100,
                enabled = !body.contains("\"disable\":true"),
                constant = body.contains("\"constant\":true"),
                depth = jsonInt(body, "depth") ?: 0,
            ),
        )
    }
    return out
}
