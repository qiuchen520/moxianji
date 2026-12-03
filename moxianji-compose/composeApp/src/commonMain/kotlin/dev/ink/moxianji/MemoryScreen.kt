package dev.ink.moxianji

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

private enum class MemoryTab(val label: String) {
    Inbox("候选箱"),
    Library("记忆库"),
    Archive("归档"),
}

/** 记忆工作台（原生实现）：候选箱 → 记忆库，检索、标签、归档。 */
@Composable
fun MemoryScreen(store: MemoryStore, onBack: () -> Unit) {
    var tab by remember { mutableStateOf(MemoryTab.Inbox) }
    var query by remember { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    var draftTags by remember { mutableStateOf("") }

    val all = store.items.toList()
    val filtered = all.filter { memory ->
        val inTab = when (tab) {
            MemoryTab.Inbox -> !memory.archived
            MemoryTab.Library -> memory.archived
            MemoryTab.Archive -> memory.archived
        }
        val match = query.isBlank() ||
            memory.text.contains(query, ignoreCase = true) ||
            memory.tags.any { it.contains(query, ignoreCase = true) }
        inTab && match
    }

    Box(Modifier.fillMaxSize().background(Wallpaper)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 16.dp)) {
            MxHeader("记忆", onBack) {
                MxButton("＋ 记一条", onClick = { adding = true })
            }
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (option in MemoryTab.entries) {
                    val count = when (option) {
                        MemoryTab.Inbox -> all.count { !it.archived }
                        else -> all.count { it.archived }
                    }
                    MxChip(
                        text = "${option.label} $count",
                        selected = option == tab,
                        onClick = { tab = option },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            TextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                label = "搜索记忆或标签",
                useLabelAsPlaceholder = true,
                singleLine = true,
                cornerRadius = 14.dp,
            )
            Spacer(Modifier.height(10.dp))
            if (filtered.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).cardShadow(RoundedCornerShape(18.dp)),
                        cornerRadius = 18.dp,
                        insideMargin = PaddingValues(18.dp),
                    ) {
                        MiuixText(
                            when {
                                all.isEmpty() -> "还没有记忆。点右上角「＋ 记一条」开始。"
                                else -> "这里空着。"
                            },
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onBackgroundVariant,
                        )
                    }
                }
            } else {
                LazyColumn(
                    Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(filtered) { memory ->
                        MemoryCard(
                            memory = memory,
                            onArchive = { store.archive(memory.id) },
                            onRestore = { store.restore(memory.id) },
                            onDelete = { store.remove(memory.id) },
                        )
                    }
                }
            }
        }

        if (adding) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0x2216181B))
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                    .clickable { adding = false },
                contentAlignment = Alignment.Center,
            ) {
                MxCard(
                    Modifier
                        .widthIn(max = 420.dp)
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
                    Text("记一条", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(10.dp))
                    TextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = "记一条记忆…",
                        useLabelAsPlaceholder = true,
                        maxLines = 5,
                        cornerRadius = 14.dp,
                    )
                    Spacer(Modifier.height(10.dp))
                    TextField(
                        value = draftTags,
                        onValueChange = { draftTags = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = "标签，用逗号分隔（可空）",
                        useLabelAsPlaceholder = true,
                        singleLine = true,
                        cornerRadius = 12.dp,
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        MxButton("取消", onClick = { adding = false }, primary = false)
                        Spacer(Modifier.widthIn(min = 4.dp))
                        MxButton(
                            "存进候选箱",
                            onClick = {
                                store.add(
                                    draft,
                                    draftTags.split(",", "，").map { it.trim() },
                                    nowMillis(),
                                )
                                draft = ""
                                draftTags = ""
                                adding = false
                                tab = MemoryTab.Inbox
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MemoryCard(
    memory: Memory,
    onArchive: () -> Unit,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().cardShadow(RoundedCornerShape(18.dp)),
        cornerRadius = 18.dp,
        insideMargin = PaddingValues(16.dp),
    ) {
        MiuixText(memory.text, style = MiuixTheme.textStyles.body1)
        if (memory.tags.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                memory.tags.forEach { tag ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MiuixTheme.colorScheme.secondaryContainer,
                    ) {
                        MiuixText(
                            "#$tag",
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (memory.archived) {
                MxChip("回到候选箱", false) { onRestore() }
            } else {
                MxChip("归档", false) { onArchive() }
            }
            MxChip("删除", false) { onDelete() }
        }
    }
}

/** 安卓/iOS 都能用的当前时间（毫秒）。 */
expect fun nowMillis(): Long
