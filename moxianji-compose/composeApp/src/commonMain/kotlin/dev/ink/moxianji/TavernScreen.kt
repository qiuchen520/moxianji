package dev.ink.moxianji

import dev.ink.moxianji.designsystem.MoxAvatar

import dev.ink.moxianji.designsystem.MoxBar
import dev.ink.moxianji.designsystem.MoxBg
import dev.ink.moxianji.designsystem.MoxChip

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val Tabs = listOf("角色", "世界书", "预设", "正则")

/** 列表头像：上传的图片优先，其次首字 + 底色。 */
@Composable
private fun TavernAvatar(image: String, name: String, colorHex: String, size: androidx.compose.ui.unit.Dp = 40.dp) {
    MoxAvatar(imagePath = image, fallback = name, color = tavernColor(colorHex), size = size)
}

private fun tavernColor(hex: String): Color {
    val clean = hex.removePrefix("#")
    val value = clean.toLongOrNull(16) ?: 0x2A2E34
    return Color(0xFF000000 or value)
}

/** 弹窗里的输入框：单行或多行。 */
@Composable
private fun TavernField(
    label: String,
    value: String,
    multiline: Boolean = false,
    onChange: (String) -> Unit,
) {
    TextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        label = label,
        useLabelAsPlaceholder = true,
        singleLine = !multiline,
        minLines = if (multiline) 3 else 1,
        maxLines = if (multiline) 8 else 1,
        cornerRadius = 14.dp,
    )
}

/** 全屏半透明遮罩 + 点外部关闭 + 居中卡片，弹窗统一走这里。 */
@Composable
private fun TavernDialog(onClose: () -> Unit, content: @Composable () -> Unit) {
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
                .widthIn(max = 560.dp)
                .padding(20.dp)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                        } while (event.changes.any { it.pressed })
                    }
                },
            cornerRadius = 24.dp,
            insideMargin = PaddingValues(18.dp),
        ) {
            content()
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
    var editing by remember { mutableStateOf<CharacterCard?>(null) }
    var editingBook by remember { mutableStateOf<Lorebook?>(null) }
    var editingPreset by remember { mutableStateOf<Preset?>(null) }
    var editingRegex by remember { mutableStateOf<RegexRule?>(null) }

    Box(Modifier.fillMaxSize().background(MoxBg)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 10.dp)) {
            MoxBar(
                title = if (lockTab) Tabs.getOrNull(tab) ?: "角色" else "角色卡",
                subtitle = "人设 · 世界书 · 预设 · 正则",
                onBack = onBack,
                trailing = {
                    MoxChip("＋ 新建", selected = true) {
                        when (tab) {
                            0 -> editing = CharacterCard(id = "", name = "新角色")
                            1 -> tavern.addLorebook("新世界书")
                            2 -> tavern.addPreset()
                            else -> tavern.addRegex()
                        }
                    }
                },
            )
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Tabs.forEachIndexed { index, label ->
                    MoxChip(label, tab == index) { tab = index }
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
    LazyColumn(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item { SmallTitle("全部角色") }
        items(tavern.characters.toList()) { card ->
            val summary = card.description.take(40).ifBlank {
                if (card.builtin) "内置角色" else "未填写人设"
            }
            Card(
                modifier = Modifier.fillMaxWidth().cardShadow(RoundedCornerShape(18.dp)),
                cornerRadius = 18.dp,
                insideMargin = PaddingValues(0.dp),
            ) {
                BasicComponent(
                    title = card.name,
                    summary = summary,
                    startAction = { TavernAvatar(card.avatarImage, card.name, card.avatarColor) },
                    endActions = {
                        if (card.builtin) {
                            MiuixText(
                                "内置",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onBackgroundVariant,
                            )
                        }
                    },
                    onClick = { onEdit(card) },
                )
            }
        }
    }
}

@Composable
private fun CharacterEditor(card: CharacterCard, tavern: TavernStore, onClose: () -> Unit) {
    var draft by remember { mutableStateOf(card) }
    val pickAvatar = rememberImagePicker { bytes ->
        val path = saveImageBytes(bytes)
        if (path.isNotBlank()) draft = draft.copy(avatarImage = path)
    }
    TavernDialog(onClose = onClose) {
        LazyColumn(Modifier.height(520.dp)) {
            item {
                MiuixText(
                    if (card.id.isBlank()) "新建角色" else "编辑角色",
                    style = MiuixTheme.textStyles.subtitle,
                )
                Spacer(Modifier.height(10.dp))
                TavernField("名字", draft.name) { draft = draft.copy(name = it) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TavernAvatar(draft.avatarImage, draft.name, draft.avatarColor, 56.dp)
                    Spacer(Modifier.width(12.dp))
                    MxChip("上传头像", selected = false) { pickAvatar() }
                }
                Spacer(Modifier.height(8.dp))
                TavernField("头像底色 #hex", draft.avatarColor) {
                    draft = draft.copy(avatarColor = it)
                }
                TavernField("人设 description", draft.description, multiline = true) {
                    draft = draft.copy(description = it)
                }
                TavernField("性格 personality", draft.personality) {
                    draft = draft.copy(personality = it)
                }
                TavernField("场景 scenario", draft.scenario) { draft = draft.copy(scenario = it) }
                TavernField("开场白 first_mes", draft.firstMes, multiline = true) {
                    draft = draft.copy(firstMes = it)
                }
                TavernField("对话示例 mes_example", draft.mesExample, multiline = true) {
                    draft = draft.copy(mesExample = it)
                }
                TavernField("角色系统提示 system_prompt", draft.systemPrompt, multiline = true) {
                    draft = draft.copy(systemPrompt = it)
                }
                TavernField("后置指令 post_history", draft.postHistory, multiline = true) {
                    draft = draft.copy(postHistory = it)
                }
                TavernField(
                    "更多开场白（每行一条）",
                    draft.alternateGreetings.joinToString("\n"),
                    multiline = true,
                ) { draft = draft.copy(alternateGreetings = it.split("\n").filter { l -> l.isNotBlank() }) }
                TavernField("标签（逗号分隔）", draft.tags.joinToString(",")) {
                    draft = draft.copy(
                        tags = it.split(",", "，").map { t -> t.trim() }.filter { t -> t.isNotBlank() },
                    )
                }
                TavernField("长期记忆（可手改，聊天里点「记忆」自动总结）", draft.memory, multiline = true) {
                    draft = draft.copy(memory = it)
                }
                TavernField("模型（留空用全局）", draft.model) { draft = draft.copy(model = it) }
                MiuixText(
                    "关联世界书",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MxChip("不关联", draft.lorebookId.isBlank()) { draft = draft.copy(lorebookId = "") }
                    tavern.lorebooks.forEach { book ->
                        MxChip(book.name, draft.lorebookId == book.id) {
                            draft = draft.copy(lorebookId = book.id)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                MiuixText(
                    "关联预设",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    tavern.presets.forEach { preset ->
                        MxChip(preset.name, draft.presetId == preset.id) {
                            draft = draft.copy(presetId = preset.id)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MxChip("导出 JSON（复制）", false) {
                        copyToClipboard(CharacterJson.export(draft))
                    }
                    MxChip("从剪贴板导入", false) {
                        CharacterJson.import(clipboardText(), draft.id.ifBlank { "c${tavern.characters.size + 1}" })
                            ?.let { draft = it.copy(id = draft.id) }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MxButton(
                        "保存",
                        onClick = {
                            if (card.id.isBlank()) {
                                tavern.addCharacter(draft.copy(firstMes = draft.firstMes))
                            } else {
                                tavern.updateCharacter(draft)
                            }
                            onClose()
                        },
                    )
                    if (!card.builtin && card.id.isNotBlank()) {
                        MxButton(
                            "删除",
                            primary = false,
                            onClick = {
                                tavern.removeCharacter(card.id)
                                onClose()
                            },
                        )
                    }
                    MxButton("取消", primary = false) { onClose() }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun LoreTab(tavern: TavernStore, onEdit: (Lorebook) -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item { SmallTitle("世界书") }
        items(tavern.lorebooks.toList()) { book ->
            Card(
                modifier = Modifier.fillMaxWidth().cardShadow(RoundedCornerShape(18.dp)),
                cornerRadius = 18.dp,
                insideMargin = PaddingValues(0.dp),
            ) {
                BasicComponent(
                    title = book.name,
                    summary = "${book.entries.size} 条设定",
                    onClick = { onEdit(book) },
                )
            }
        }
    }
}

@Composable
private fun LorebookEditor(book: Lorebook, tavern: TavernStore, onClose: () -> Unit) {
    var draft by remember { mutableStateOf(book) }
    TavernDialog(onClose = onClose) {
        Column(Modifier.height(520.dp)) {
            MiuixText(draft.name, style = MiuixTheme.textStyles.subtitle)
            Spacer(Modifier.height(8.dp))
            MiuixText(
                "${draft.entries.size} 条设定",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onBackgroundVariant,
            )
            Spacer(Modifier.height(10.dp))
            MxChip("＋ 加一条设定", false) {
                draft = draft.copy(
                    entries = draft.entries + LoreEntry(
                        id = "e${draft.entries.size + 1}",
                        keys = emptyList(),
                        content = "",
                        order = draft.entries.size * 10,
                    ),
                )
            }
            Spacer(Modifier.height(10.dp))
            LazyColumn(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 4.dp),
            ) {
                items(draft.entries.toList()) { entry ->
                    Card(
                        modifier = Modifier.fillMaxWidth().cardShadow(RoundedCornerShape(18.dp)),
                        cornerRadius = 18.dp,
                        insideMargin = PaddingValues(14.dp),
                    ) {
                        TavernField("关键词（逗号分隔）", entry.keys.joinToString(",")) { text ->
                            draft = draft.copy(
                                entries = draft.entries.map {
                                    if (it.id == entry.id) {
                                        it.copy(
                                            keys = text.split(",", "，").map { k -> k.trim() }
                                                .filter { k -> k.isNotBlank() },
                                        )
                                    } else it
                                },
                            )
                        }
                        TavernField("内容", entry.content, multiline = true) { text ->
                            draft = draft.copy(
                                entries = draft.entries.map {
                                    if (it.id == entry.id) it.copy(content = text) else it
                                },
                            )
                        }
                        TavernField("插入深度（0=末尾，N=倒数第 N 条之前）", entry.depth.toString()) { text ->
                            val depth = text.toIntOrNull() ?: 0
                            draft = draft.copy(
                                entries = draft.entries.map {
                                    if (it.id == entry.id) it.copy(depth = depth) else it
                                },
                            )
                        }
                        TavernField("触发概率 0~1", entry.probability.toString()) { text ->
                            val probability = text.toFloatOrNull()?.coerceIn(0f, 1f) ?: 1f
                            draft = draft.copy(
                                entries = draft.entries.map {
                                    if (it.id == entry.id) it.copy(probability = probability) else it
                                },
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MxChip(if (entry.enabled) "启用" else "停用", entry.enabled) {
                                draft = draft.copy(
                                    entries = draft.entries.map {
                                        if (it.id == entry.id) it.copy(enabled = !it.enabled) else it
                                    },
                                )
                            }
                            MxChip(if (entry.constant) "常驻" else "关键词触发", entry.constant) {
                                draft = draft.copy(
                                    entries = draft.entries.map {
                                        if (it.id == entry.id) it.copy(constant = !it.constant) else it
                                    },
                                )
                            }
                            MxChip("删除", false) {
                                draft = draft.copy(
                                    entries = draft.entries.filter { it.id != entry.id },
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MxButton("保存") { tavern.updateLorebook(draft); onClose() }
                MxButton("取消", primary = false) { onClose() }
            }
        }
    }
}

@Composable
private fun PresetsTab(tavern: TavernStore, onEdit: (Preset) -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item { SmallTitle("预设") }
        items(tavern.presets.toList()) { preset ->
            Card(
                modifier = Modifier.fillMaxWidth().cardShadow(RoundedCornerShape(18.dp)),
                cornerRadius = 18.dp,
                insideMargin = PaddingValues(0.dp),
            ) {
                BasicComponent(
                    title = preset.name,
                    summary = "T=${preset.temperature} · 最大 ${preset.maxTokens} tokens",
                    onClick = { onEdit(preset) },
                )
            }
        }
    }
}

@Composable
private fun PresetEditor(preset: Preset, tavern: TavernStore, onClose: () -> Unit) {
    var draft by remember { mutableStateOf(preset) }
    TavernDialog(onClose = onClose) {
        LazyColumn(Modifier.height(520.dp)) {
            item {
                MiuixText("预设：${draft.name}", style = MiuixTheme.textStyles.subtitle)
                Spacer(Modifier.height(10.dp))
                TavernField("名字", draft.name) { draft = draft.copy(name = it) }
                TavernField("温度 temperature", draft.temperature.toString()) {
                    draft = draft.copy(temperature = it.toFloatOrNull() ?: draft.temperature)
                }
                TavernField("top_p", draft.topP.toString()) {
                    draft = draft.copy(topP = it.toFloatOrNull() ?: draft.topP)
                }
                TavernField("最大回复 tokens", draft.maxTokens.toString()) {
                    draft = draft.copy(maxTokens = it.toIntOrNull() ?: draft.maxTokens)
                }
                TavernField("系统提示", draft.systemPrompt, multiline = true) {
                    draft = draft.copy(systemPrompt = it)
                }
                MiuixText(
                    "分层提示块（depth 越大越靠前，同 depth 按 order）",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                )
                Spacer(Modifier.height(8.dp))
                draft.prompts.forEach { block ->
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).cardShadow(RoundedCornerShape(18.dp)),
                        cornerRadius = 18.dp,
                        insideMargin = PaddingValues(14.dp),
                    ) {
                        TavernField("块名字", block.name) { text ->
                            draft = draft.copy(prompts = draft.prompts.map { if (it.id == block.id) it.copy(name = text) else it })
                        }
                        TavernField("内容（可用 {{char}} {{user}}）", block.content, multiline = true) { text ->
                            draft = draft.copy(prompts = draft.prompts.map { if (it.id == block.id) it.copy(content = text) else it })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.weight(1f)) {
                                TavernField("depth", block.depth.toString()) { text ->
                                    val depth = text.toIntOrNull() ?: block.depth
                                    draft = draft.copy(prompts = draft.prompts.map { if (it.id == block.id) it.copy(depth = depth) else it })
                                }
                            }
                            Box(Modifier.weight(1f)) {
                                TavernField("order", block.order.toString()) { text ->
                                    val order = text.toIntOrNull() ?: block.order
                                    draft = draft.copy(prompts = draft.prompts.map { if (it.id == block.id) it.copy(order = order) else it })
                                }
                            }
                            Box(Modifier.weight(1f)) {
                                TavernField("角色", block.role) { text ->
                                    draft = draft.copy(prompts = draft.prompts.map { if (it.id == block.id) it.copy(role = text) else it })
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MxChip(if (block.enabled) "启用" else "停用", block.enabled) {
                                draft = draft.copy(prompts = draft.prompts.map { if (it.id == block.id) it.copy(enabled = !it.enabled) else it })
                            }
                            MxChip("删除", false) {
                                draft = draft.copy(prompts = draft.prompts.filter { it.id != block.id })
                            }
                        }
                    }
                }
                MxChip("＋ 加提示块", false) {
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
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MxButton("保存") { tavern.updatePreset(draft); onClose() }
                    if (!preset.builtin) {
                        MxButton(
                            "删除",
                            primary = false,
                            onClick = {
                                tavern.removePreset(preset.id)
                                onClose()
                            },
                        )
                    }
                    MxButton("取消", primary = false) { onClose() }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun RegexTab(tavern: TavernStore, onEdit: (RegexRule) -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item { SmallTitle("正则") }
        items(tavern.regexes.toList()) { rule ->
            Card(
                modifier = Modifier.fillMaxWidth().cardShadow(RoundedCornerShape(18.dp)),
                cornerRadius = 18.dp,
                insideMargin = PaddingValues(0.dp),
            ) {
                BasicComponent(
                    title = rule.name,
                    summary = "${rule.find} → ${rule.replace}",
                    endActions = {
                        MiuixText(
                            if (rule.enabled) "开" else "关",
                            style = MiuixTheme.textStyles.footnote1,
                            color = if (rule.enabled) {
                                MiuixTheme.colorScheme.primary
                            } else {
                                MiuixTheme.colorScheme.onBackgroundVariant
                            },
                        )
                    },
                    onClick = { onEdit(rule) },
                )
            }
        }
    }
}

@Composable
private fun RegexEditor(rule: RegexRule, tavern: TavernStore, onClose: () -> Unit) {
    var draft by remember { mutableStateOf(rule) }
    TavernDialog(onClose = onClose) {
        Column {
            MiuixText("正则规则", style = MiuixTheme.textStyles.subtitle)
            Spacer(Modifier.height(10.dp))
            TavernField("名字", draft.name) { draft = draft.copy(name = it) }
            TavernField("查找（正则）", draft.find) { draft = draft.copy(find = it) }
            TavernField("替换成", draft.replace) { draft = draft.copy(replace = it) }
            MxChip(if (draft.enabled) "启用" else "停用", draft.enabled) {
                draft = draft.copy(enabled = !draft.enabled)
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MxButton("保存") { tavern.updateRegex(draft); onClose() }
                MxButton(
                    "删除",
                    primary = false,
                    onClick = {
                        tavern.removeRegex(rule.id)
                        onClose()
                    },
                )
                MxButton("取消", primary = false) { onClose() }
            }
        }
    }
}
