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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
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

private val Tabs = listOf("角色", "世界书", "预设", "正则")

@Composable
private fun TavernField(
    label: String,
    value: String,
    minHeight: Int = 44,
    onChange: (String) -> Unit,
) {
    Column(Modifier.padding(bottom = 10.dp)) {
        Text(label, color = Muted, fontSize = 10.5.sp)
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(minHeight.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White)
                .border(1.dp, Color(0xFFE8E8E8), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            if (value.isEmpty()) {
                Text("未填写", color = Muted.copy(alpha = 0.55f), fontSize = 12.sp)
            }
            BasicTextField(
                value = value,
                onValueChange = onChange,
                textStyle = TextStyle(color = Ink, fontSize = 12.5.sp),
                cursorBrush = SolidColor(Ink),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text,
        color = if (selected) Color.White else Ink,
        fontSize = 11.5.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Ink else Color.White)
            .border(1.dp, if (selected) Ink else Color(0xFFE4E4E4), RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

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
        Column(
            Modifier
                .widthIn(max = 560.dp)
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
            content()
        }
    }
}

/** 角色应用：角色卡 / 世界书 / 预设 / 正则（酒馆标准）。 */
@Composable
fun TavernScreen(tavern: TavernStore, onBack: () -> Unit) {
    var tab by remember { mutableStateOf(0) }
    var editing by remember { mutableStateOf<CharacterCard?>(null) }
    var editingBook by remember { mutableStateOf<Lorebook?>(null) }
    var editingPreset by remember { mutableStateOf<Preset?>(null) }
    var editingRegex by remember { mutableStateOf<RegexRule?>(null) }

    Box(Modifier.fillMaxSize().background(Wallpaper)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp)) {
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
                Spacer(Modifier.width(8.dp))
                Text("角色", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.weight(1f))
                if (tab == 0) {
                    Text(
                        "＋ 新建角色",
                        color = Color.White,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Ink)
                            .clickable { editing = CharacterCard(id = "", name = "新角色") }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tabs.forEachIndexed { index, label ->
                    Chip(label, tab == index) { tab = index }
                }
            }
            Spacer(Modifier.height(10.dp))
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
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(tavern.characters.toList()) { card ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White)
                    .border(1.dp, Color(0xFFEDEDED), RoundedCornerShape(16.dp))
                    .clickable { onEdit(card) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF2A2E34)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(card.avatar.ifBlank { "🌙" }, fontSize = 20.sp)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(card.name, color = Ink, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                    if (card.description.isNotBlank()) {
                        Text(
                            card.description.take(40),
                            color = Muted,
                            fontSize = 11.sp,
                            maxLines = 1,
                        )
                    }
                }
                if (card.builtin) {
                    Text("内置", color = Muted, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun CharacterEditor(card: CharacterCard, tavern: TavernStore, onClose: () -> Unit) {
    var draft by remember { mutableStateOf(card) }
    TavernDialog(onClose = onClose) {
        LazyColumn(Modifier.height(520.dp)) {
            item {
                Text(
                    if (card.id.isBlank()) "新建角色" else "编辑角色",
                    color = Ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(10.dp))
                TavernField("名字", draft.name) { draft = draft.copy(name = it) }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) {
                        TavernField("头像（emoji）", draft.avatar) { draft = draft.copy(avatar = it) }
                    }
                    Box(Modifier.weight(1f)) {
                        TavernField("头像底色 #hex", draft.avatarColor) {
                            draft = draft.copy(avatarColor = it)
                        }
                    }
                }
                TavernField("人设 description", draft.description, minHeight = 90) {
                    draft = draft.copy(description = it)
                }
                TavernField("性格 personality", draft.personality) {
                    draft = draft.copy(personality = it)
                }
                TavernField("场景 scenario", draft.scenario) { draft = draft.copy(scenario = it) }
                TavernField("开场白 first_mes", draft.firstMes, minHeight = 70) {
                    draft = draft.copy(firstMes = it)
                }
                TavernField("对话示例 mes_example", draft.mesExample, minHeight = 70) {
                    draft = draft.copy(mesExample = it)
                }
                TavernField("角色系统提示 system_prompt", draft.systemPrompt, minHeight = 70) {
                    draft = draft.copy(systemPrompt = it)
                }
                TavernField("后置指令 post_history", draft.postHistory, minHeight = 60) {
                    draft = draft.copy(postHistory = it)
                }
                TavernField(
                    "更多开场白（每行一条）",
                    draft.alternateGreetings.joinToString("\n"),
                    minHeight = 60,
                ) { draft = draft.copy(alternateGreetings = it.split("\n").filter { l -> l.isNotBlank() }) }
                TavernField("标签（逗号分隔）", draft.tags.joinToString(",")) {
                    draft = draft.copy(
                        tags = it.split(",", "，").map { t -> t.trim() }.filter { t -> t.isNotBlank() },
                    )
                }
                TavernField("长期记忆（可手改，聊天里点「记忆」自动总结）", draft.memory, minHeight = 70) {
                    draft = draft.copy(memory = it)
                }
                TavernField("模型（留空用全局）", draft.model) { draft = draft.copy(model = it) }
                Text("关联世界书", color = Muted, fontSize = 10.5.sp)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("不关联", draft.lorebookId.isBlank()) { draft = draft.copy(lorebookId = "") }
                    tavern.lorebooks.forEach { book ->
                        Chip(book.name, draft.lorebookId == book.id) {
                            draft = draft.copy(lorebookId = book.id)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("关联预设", color = Muted, fontSize = 10.5.sp)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    tavern.presets.forEach { preset ->
                        Chip(preset.name, draft.presetId == preset.id) {
                            draft = draft.copy(presetId = preset.id)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Chip("导出 JSON（复制）", false) {
                        copyToClipboard(CharacterJson.export(draft))
                    }
                    Chip("从剪贴板导入", false) {
                        CharacterJson.import(clipboardText(), draft.id.ifBlank { "c${tavern.characters.size + 1}" })
                            ?.let { draft = it.copy(id = draft.id) }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "保存",
                        color = Color.White,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(Ink)
                            .clickable {
                                if (card.id.isBlank()) {
                                    tavern.addCharacter(draft.copy(firstMes = draft.firstMes))
                                } else {
                                    tavern.updateCharacter(draft)
                                }
                                onClose()
                            }
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                    )
                    if (!card.builtin && card.id.isNotBlank()) {
                        Text(
                            "删除",
                            color = Color(0xFFB3261E),
                            fontSize = 13.sp,
                            modifier = Modifier
                                .clickable {
                                    tavern.removeCharacter(card.id)
                                    onClose()
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun LoreTab(tavern: TavernStore, onEdit: (Lorebook) -> Unit) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text(
                "＋ 新建世界书",
                color = Color.White,
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Ink)
                    .clickable { tavern.addLorebook("新世界书") }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
        items(tavern.lorebooks.toList()) { book ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White)
                    .border(1.dp, Color(0xFFEDEDED), RoundedCornerShape(16.dp))
                    .clickable { onEdit(book) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(book.name, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text("${book.entries.size} 条设定", color = Muted, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun LorebookEditor(book: Lorebook, tavern: TavernStore, onClose: () -> Unit) {
    var draft by remember { mutableStateOf(book) }
    TavernDialog(onClose = onClose) {
        Column(Modifier.height(500.dp)) {
            Text(draft.name, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "＋ 加一条设定",
                    color = Color.White,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Ink)
                        .clickable {
                            draft = draft.copy(
                                entries = draft.entries + LoreEntry(
                                    id = "e${draft.entries.size + 1}",
                                    keys = emptyList(),
                                    content = "",
                                    order = draft.entries.size * 10,
                                ),
                            )
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
                Text(
                    "保存",
                    color = Ink,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, Color(0xFFE4E4E4), RoundedCornerShape(12.dp))
                        .clickable {
                            tavern.updateLorebook(draft)
                            onClose()
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(draft.entries.toList()) { entry ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFFF7F7F7))
                            .padding(10.dp),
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
                        TavernField("内容", entry.content, minHeight = 60) { text ->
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
                            Chip(if (entry.enabled) "启用" else "停用", entry.enabled) {
                                draft = draft.copy(
                                    entries = draft.entries.map {
                                        if (it.id == entry.id) it.copy(enabled = !it.enabled) else it
                                    },
                                )
                            }
                            Chip(if (entry.constant) "常驻" else "关键词触发", entry.constant) {
                                draft = draft.copy(
                                    entries = draft.entries.map {
                                        if (it.id == entry.id) it.copy(constant = !it.constant) else it
                                    },
                                )
                            }
                            Text(
                                "删除",
                                color = Muted,
                                fontSize = 11.sp,
                                modifier = Modifier
                                    .clickable {
                                        draft = draft.copy(
                                            entries = draft.entries.filter { it.id != entry.id },
                                        )
                                    }
                                    .padding(vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetsTab(tavern: TavernStore, onEdit: (Preset) -> Unit) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text(
                "＋ 新建预设",
                color = Color.White,
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Ink)
                    .clickable { tavern.addPreset() }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
        items(tavern.presets.toList()) { preset ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White)
                    .border(1.dp, Color(0xFFEDEDED), RoundedCornerShape(16.dp))
                    .clickable { onEdit(preset) }
                    .padding(12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(preset.name, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text(
                        "T=${preset.temperature} · 最大 ${preset.maxTokens} tokens",
                        color = Muted,
                        fontSize = 11.sp,
                    )
                }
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
            Text("预设：${draft.name}", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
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
            TavernField("系统提示", draft.systemPrompt, minHeight = 80) {
                draft = draft.copy(systemPrompt = it)
            }
            Text("分层提示块（depth 越大越靠前，同 depth 按 order）", color = Muted, fontSize = 10.5.sp)
            Spacer(Modifier.height(6.dp))
            draft.prompts.forEach { block ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFF7F7F7))
                        .padding(10.dp)
                        .padding(bottom = 2.dp),
                ) {
                    TavernField("块名字", block.name) { text ->
                        draft = draft.copy(prompts = draft.prompts.map { if (it.id == block.id) it.copy(name = text) else it })
                    }
                    TavernField("内容（可用 {{char}} {{user}}）", block.content, minHeight = 60) { text ->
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
                        Chip(if (block.enabled) "启用" else "停用", block.enabled) {
                            draft = draft.copy(prompts = draft.prompts.map { if (it.id == block.id) it.copy(enabled = !it.enabled) else it })
                        }
                        Chip("删除", false) {
                            draft = draft.copy(prompts = draft.prompts.filter { it.id != block.id })
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
                Spacer(Modifier.height(8.dp))
            }
            Chip("＋ 加提示块", false) {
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
            Spacer(Modifier.height(10.dp))
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "保存",
                    color = Color.White,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Ink)
                        .clickable {
                            tavern.updatePreset(draft)
                            onClose()
                        }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                )
                if (!preset.builtin) {
                    Text(
                        "删除",
                        color = Color(0xFFB3261E),
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clickable {
                                tavern.removePreset(preset.id)
                                onClose()
                            }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun RegexTab(tavern: TavernStore, onEdit: (RegexRule) -> Unit) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text(
                "＋ 新建规则",
                color = Color.White,
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Ink)
                    .clickable { tavern.addRegex() }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
        items(tavern.regexes.toList()) { rule ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White)
                    .border(1.dp, Color(0xFFEDEDED), RoundedCornerShape(16.dp))
                    .clickable { onEdit(rule) }
                    .padding(12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(rule.name, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text("${rule.find} → ${rule.replace}", color = Muted, fontSize = 11.sp, maxLines = 1)
                }
                Text(if (rule.enabled) "开" else "关", color = Muted, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun RegexEditor(rule: RegexRule, tavern: TavernStore, onClose: () -> Unit) {
    var draft by remember { mutableStateOf(rule) }
    TavernDialog(onClose = onClose) {
        Column {
            Text("正则规则", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(10.dp))
            TavernField("名字", draft.name) { draft = draft.copy(name = it) }
            TavernField("查找（正则）", draft.find) { draft = draft.copy(find = it) }
            TavernField("替换成", draft.replace) { draft = draft.copy(replace = it) }
            Chip(if (draft.enabled) "启用" else "停用", draft.enabled) {
                draft = draft.copy(enabled = !draft.enabled)
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "保存",
                    color = Color.White,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Ink)
                        .clickable {
                            tavern.updateRegex(draft)
                            onClose()
                        }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                )
                Text(
                    "删除",
                    color = Color(0xFFB3261E),
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clickable {
                            tavern.removeRegex(rule.id)
                            onClose()
                        }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                )
            }
        }
    }
}
