package dev.ink.moxianji

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ink.moxianji.designsystem.MoxBar
import dev.ink.moxianji.designsystem.MoxBg
import dev.ink.moxianji.designsystem.MoxGroup
import dev.ink.moxianji.designsystem.MoxInk
import dev.ink.moxianji.designsystem.MoxSection
import dev.ink.moxianji.designsystem.MoxSub
import dev.ink.moxianji.domain.StoredMessage

/** 一条命中：哪条会话、哪句话、什么时间。 */
data class SearchHit(val convKey: String, val title: String, val text: String, val ts: Long)

/**
 * 全局搜索：角色名/简介 + 每个会话的消息正文。
 * 消息量不大（本地键值存储），直接内存扫，不上索引。
 */
@Composable
fun SearchScreen(
    tavern: TavernStore,
    allMessages: Map<String, List<StoredMessage>>,
    meta: ConvMeta,
    onBack: () -> Unit,
    onOpen: (convKey: String, ts: Long) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val q = query.trim()
    val characters = tavern.characters.toList()
    val groups = tavern.groups.toList()

    val titleOf: (String) -> String = { key ->
        meta.title(key).ifBlank {
            when {
                key.startsWith("g:") -> groups.firstOrNull { "g:${it.id}" == key }?.name.orEmpty()
                key.startsWith("f:") -> characters.firstOrNull { it.id == key.split(":").getOrNull(1) }?.name.orEmpty() + " 分支"
                else -> characters.firstOrNull { it.id == key }?.name.orEmpty()
            }
        }
    }

    val matchedCharacters = remember(q, characters) {
        if (q.isBlank()) emptyList() else characters.filter {
            it.name.contains(q, ignoreCase = true) || it.description.contains(q, ignoreCase = true)
        }
    }
    val messageHits = remember(q, allMessages) {
        if (q.isBlank()) return@remember emptyList<SearchHit>()
        val hits = mutableListOf<SearchHit>()
        for ((key, list) in allMessages) {
            for (msg in list) {
                if (msg.text.contains(q, ignoreCase = true)) {
                    hits.add(SearchHit(key, titleOf(key), msg.text, msg.ts))
                    break // 一个会话先只报最近一条，免得刷屏
                }
            }
            if (hits.size >= 40) break
        }
        hits.sortedByDescending { it.ts }
    }

    Column(Modifier.fillMaxSize().background(MoxBg)) {
        MoxBar("搜索", if (q.isBlank()) "角色 · 每个会话的消息" else "找到 ${matchedCharacters.size} 个角色 / ${messageHits.size} 个会话", onBack)
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color.White)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Search, contentDescription = null, tint = MoxSub, modifier = Modifier.width(18.dp))
            Spacer(Modifier.width(10.dp))
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                textStyle = TextStyle(fontSize = 15.sp, color = MoxInk),
                cursorBrush = SolidColor(Color(0xFF2F6BFF)),
                decorationBox = { inner ->
                    if (query.isEmpty()) Text("输入关键词", fontSize = 15.sp, color = MoxSub)
                    inner()
                },
            )
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (q.isBlank()) {
                item { Text("输入名字或一句话，翻遍所有角色和聊天记录。", fontSize = 13.sp, color = MoxSub) }
            }
            if (matchedCharacters.isNotEmpty()) {
                item { MoxSection("角色（${matchedCharacters.size}）") }
                item {
                    MoxGroup {
                        matchedCharacters.forEachIndexed { index, card ->
                            Row(
                                Modifier.fillMaxWidth()
                                    .clickable { onOpen(card.id, 0L) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                dev.ink.moxianji.designsystem.MoxAvatar(
                                    imagePath = card.avatarImage,
                                    fallback = card.name,
                                    color = Color(0xFF2F6BFF),
                                    size = 38.dp,
                                )
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(card.name, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = MoxInk)
                                    Text(
                                        card.description.ifBlank { card.personality },
                                        fontSize = 12.sp,
                                        color = MoxSub,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (messageHits.isNotEmpty()) {
                item { MoxSection("消息（${messageHits.size}）") }
                item {
                    MoxGroup {
                        messageHits.forEach { hit ->
                            Column(
                                Modifier.fillMaxWidth()
                                    .clickable { onOpen(hit.convKey, hit.ts) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        hit.title.ifBlank { "会话" },
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MoxInk,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (hit.ts > 0) Text(fmtClock(hit.ts), fontSize = 11.sp, color = MoxSub)
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    hit.text.replace('\n', ' '),
                                    fontSize = 14.sp,
                                    color = MoxSub,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
