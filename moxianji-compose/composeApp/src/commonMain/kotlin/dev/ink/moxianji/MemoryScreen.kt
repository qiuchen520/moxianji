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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
                Spacer(Modifier.widthIn(min = 10.dp))
                Text("记忆", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.weight(1f))
                Text(
                    "＋ 记一条",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Ink)
                        .clickable { adding = true }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (option in MemoryTab.entries) {
                    val selected = option == tab
                    val count = when (option) {
                        MemoryTab.Inbox -> all.count { !it.archived }
                        else -> all.count { it.archived }
                    }
                    Text(
                        "${option.label} $count",
                        fontSize = 11.5.sp,
                        color = if (selected) Color.White else Ink,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) Ink else Color.White)
                            .border(
                                1.dp,
                                if (selected) Ink else Color(0xFFE4E4E4),
                                RoundedCornerShape(12.dp),
                            )
                            .clickable { tab = option }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White)
                    .border(1.dp, Color(0xFFE8E8E8), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                if (query.isEmpty()) {
                    Text("搜索记忆或标签", color = Muted.copy(alpha = 0.6f), fontSize = 12.5.sp)
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    textStyle = TextStyle(color = Ink, fontSize = 12.5.sp),
                    cursorBrush = SolidColor(Ink),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(10.dp))
            if (filtered.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        when {
                            all.isEmpty() -> "还没有记忆。点右上角「＋ 记一条」开始。"
                            else -> "这里空着。"
                        },
                        color = Muted,
                        fontSize = 12.sp,
                    )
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
                Column(
                    Modifier
                        .widthIn(max = 420.dp)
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
                    Text("记一条", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(10.dp))
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        textStyle = TextStyle(color = Ink, fontSize = 13.sp),
                        cursorBrush = SolidColor(Ink),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFFF7F7F7))
                            .padding(12.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFF7F7F7))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        if (draftTags.isEmpty()) {
                            Text("标签，用逗号分隔（可空）", color = Muted.copy(alpha = 0.6f), fontSize = 12.sp)
                        }
                        BasicTextField(
                            value = draftTags,
                            onValueChange = { draftTags = it },
                            textStyle = TextStyle(color = Ink, fontSize = 12.sp),
                            cursorBrush = SolidColor(Ink),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Text(
                            "取消",
                            color = Muted,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .clickable { adding = false }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                        Spacer(Modifier.widthIn(min = 4.dp))
                        Text(
                            "存进候选箱",
                            color = Ink,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clickable {
                                    store.add(
                                        draft,
                                        draftTags.split(",", "，").map { it.trim() },
                                        nowMillis(),
                                    )
                                    draft = ""
                                    draftTags = ""
                                    adding = false
                                    tab = MemoryTab.Inbox
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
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
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .border(1.dp, Color(0xFFEDEDED), RoundedCornerShape(18.dp))
            .padding(14.dp),
    ) {
        Text(memory.text, color = Ink, fontSize = 13.sp)
        if (memory.tags.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                memory.tags.forEach { tag ->
                    Text(
                        "#$tag",
                        color = Muted,
                        fontSize = 10.5.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFF5F5F5))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            if (memory.archived) {
                Text(
                    "回到候选箱",
                    color = Muted,
                    fontSize = 11.sp,
                    modifier = Modifier.clickable { onRestore() },
                )
            } else {
                Text(
                    "归档",
                    color = Ink,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.clickable { onArchive() },
                )
            }
            Text("删除", color = Muted, fontSize = 11.sp, modifier = Modifier.clickable { onDelete() })
        }
    }
}

/** 安卓/iOS 都能用的当前时间（毫秒）。 */
expect fun nowMillis(): Long
