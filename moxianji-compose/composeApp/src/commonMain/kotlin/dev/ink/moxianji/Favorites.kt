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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ink.moxianji.designsystem.MoxBar
import dev.ink.moxianji.designsystem.MoxBg
import dev.ink.moxianji.designsystem.MoxChip
import dev.ink.moxianji.designsystem.MoxGroup
import dev.ink.moxianji.designsystem.MoxInk
import dev.ink.moxianji.designsystem.MoxSub

/** 一条收藏。存文本快照而不是消息下标，删消息后也不会错位。 */
data class FavoriteItem(
    val convKey: String,
    val title: String,
    val role: String,
    val speaker: String,
    val text: String,
    val ts: Long,
)

/**
 * 收藏仓库（键值存储，纯 Kotlin，方便测）。
 * 一行一条：convKey|title|role|speaker|ts|text，正文里的 \ 和 | 转义。
 */
class FavoritesStore(private val store: LayoutStore) {
    /** 每次改动 +1，Compose 那边读它来重组。 */
    var version by mutableIntStateOf(0)
        private set

    private fun esc(text: String): String = text
        .replace("\\", "\\\\")
        .replace("\n", "\\n")
        .replace("|", "\\p")

    private fun unesc(text: String): String {
        val out = StringBuilder()
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '\\' && i + 1 < text.length) {
                when (text[i + 1]) {
                    'n' -> out.append('\n')
                    'p' -> out.append('|')
                    '\\' -> out.append('\\')
                    else -> out.append(text[i + 1])
                }
                i += 2
            } else {
                out.append(c)
                i += 1
            }
        }
        return out.toString()
    }

    fun all(): List<FavoriteItem> {
        val raw = store.get(KEY) ?: return emptyList()
        return raw.lineSequence().filter { it.isNotBlank() }.mapNotNull { line ->
            val f = line.split("|", limit = 6)
            if (f.size < 6) return@mapNotNull null
            FavoriteItem(
                convKey = unesc(f[0]),
                title = unesc(f[1]),
                role = unesc(f[2]),
                speaker = unesc(f[3]),
                ts = f[4].toLongOrNull() ?: 0L,
                text = unesc(f[5]),
            )
        }.sortedByDescending { it.ts }.toList()
    }

    fun isFavorite(convKey: String, ts: Long): Boolean = all().any { it.convKey == convKey && it.ts == ts }

    /** 收藏/取消收藏，返回收藏后的状态。 */
    fun toggle(item: FavoriteItem): Boolean {
        val list = all().toMutableList()
        val existing = list.indexOfFirst { it.convKey == item.convKey && it.ts == item.ts }
        val added: Boolean
        if (existing >= 0) {
            list.removeAt(existing)
            added = false
        } else {
            list.add(0, item)
            added = true
        }
        save(list)
        return added
    }

    fun remove(item: FavoriteItem) {
        save(all().filterNot { it.convKey == item.convKey && it.ts == item.ts })
    }

    private fun save(list: List<FavoriteItem>) {
        store.put(
            KEY,
            list.joinToString("\n") {
                "${esc(it.convKey)}|${esc(it.title)}|${esc(it.role)}|${esc(it.speaker)}|${it.ts}|${esc(it.text)}"
            },
        )
        version += 1
    }

    private companion object {
        const val KEY = "fav.v1"
    }
}

/** 收藏页：点一条回到它所在的会话。 */
@Composable
fun FavoritesScreen(store: FavoritesStore, onBack: () -> Unit, onOpen: (FavoriteItem) -> Unit) {
    // 读 version：删掉一条后列表要重组
    val version = store.version
    val favorites = store.all()
    var confirmId by remember { mutableStateOf<FavoriteItem?>(null) }
    Column(Modifier.fillMaxSize().background(MoxBg)) {
        MoxBar("收藏", "${favorites.size} 条", onBack)
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (favorites.isEmpty()) {
                item {
                    Text(
                        "还没有收藏。在聊天里长按一条消息，选「收藏」。",
                        fontSize = 13.sp,
                        color = MoxSub,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
                    )
                }
            }
            items(favorites, key = { "${it.convKey}|${it.ts}" }) { item ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .clickable { onOpen(item) }
                        .padding(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            item.title.ifBlank { "会话" },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MoxInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(fmtClock(item.ts), fontSize = 11.sp, color = MoxSub)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        item.text,
                        fontSize = 14.sp,
                        color = MoxInk,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(8.dp))
                    MoxChip(if (confirmId == item) "再点一次删除" else "删除") {
                        if (confirmId == item) {
                            store.remove(item)
                            confirmId = null
                        } else {
                            confirmId = item
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
