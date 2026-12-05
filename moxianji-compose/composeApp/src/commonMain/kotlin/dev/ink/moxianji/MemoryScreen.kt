package dev.ink.moxianji

import dev.ink.moxianji.designsystem.MoxAccent
import dev.ink.moxianji.designsystem.MoxAccentSoft
import dev.ink.moxianji.designsystem.MoxBar
import dev.ink.moxianji.designsystem.MoxBg
import dev.ink.moxianji.designsystem.MoxChip
import dev.ink.moxianji.designsystem.MoxField
import dev.ink.moxianji.designsystem.MoxInk
import dev.ink.moxianji.designsystem.MoxPrimaryButton
import dev.ink.moxianji.designsystem.MoxSub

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

/** 记忆工作台：候选箱 / 记忆库 / 归档。现在挂在聊天与设置里，不再是桌面独立应用。 */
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

    Box(Modifier.fillMaxSize().background(MoxBg)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 10.dp)) {
            MoxBar(
                "记忆",
                "候选箱 · 记忆库 · 归档",
                onBack,
                trailing = { MoxChip("＋ 记一条", selected = true) { adding = true } },
            )
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (option in MemoryTab.entries) {
                    val count = if (option == MemoryTab.Inbox) all.count { !it.archived } else all.count { it.archived }
                    MoxChip("${option.label} $count", selected = option == tab) { tab = option }
                }
            }
            Spacer(Modifier.height(10.dp))
            MoxField("搜索", query, { query = it }, placeholder = "搜记忆或标签")
            if (filtered.isEmpty()) {
                Text(
                    if (all.isEmpty()) "还没有记忆，点右上角「＋ 记一条」开始。" else "这里空着。",
                    fontSize = 13.sp,
                    color = MoxSub,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                LazyColumn(
                    Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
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
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }

        if (adding) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0x5516181B))
                    .clickable { adding = false },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier
                        .padding(20.dp)
                        .widthIn(max = 420.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.White)
                        .clickable { }
                        .padding(18.dp),
                ) {
                    Text("记一条", color = MoxInk, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(10.dp))
                    MoxField("内容", draft, { draft = it }, placeholder = "记一条记忆…")
                    MoxField("标签", draftTags, { draftTags = it }, placeholder = "用逗号分隔，可空")
                    Spacer(Modifier.height(8.dp))
                    MoxPrimaryButton("存进候选箱") {
                        store.add(draft, draftTags.split(",", "，").map { it.trim() }, nowMillis())
                        draft = ""
                        draftTags = ""
                        adding = false
                        tab = MemoryTab.Inbox
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "取消",
                        fontSize = 14.sp,
                        color = MoxSub,
                        modifier = Modifier.fillMaxWidth().clickable { adding = false }.padding(vertical = 10.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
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
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White)
            .padding(16.dp),
    ) {
        Text(memory.text, fontSize = 15.sp, color = MoxInk)
        if (memory.tags.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                memory.tags.forEach { tag ->
                    Text(
                        "#$tag",
                        fontSize = 11.sp,
                        color = MoxAccent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MoxAccentSoft)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (memory.archived) MoxChip("回到候选箱") { onRestore() } else MoxChip("归档") { onArchive() }
            MoxChip("删除") { onDelete() }
        }
    }
}

/** 安卓/iOS 都能用的当前时间（毫秒）。 */
expect fun nowMillis(): Long
