package dev.ink.moxianji

import dev.ink.moxianji.domain.KvCodec
import androidx.compose.runtime.mutableStateListOf

/** 一条记忆。候选箱 = 还没归档的；记忆库 = 已归档。 */
data class Memory(
    val id: String,
    val text: String,
    val tags: List<String>,
    val createdAt: Long,
    val archived: Boolean,
)

/** 本地记忆库（原生实现，不联网、不跳外部）。 */
class MemoryStore(private val store: LayoutStore) {
    val items = mutableStateListOf<Memory>()
    private var seq = 1

    init {
        load()
    }

    private fun load() {
        val raw = store.get("memory.items") ?: return
        for (line in raw.lineSequence()) {
            if (line.isBlank()) continue
            val f = line.split("|")
            if (f.size < 5) continue
            val ts = f[1].toLongOrNull() ?: 0L
            items.add(
                Memory(
                    id = f[0],
                    text = KvCodec.unesc(f[4]),
                    tags = f[3].split(",").filter { it.isNotBlank() },
                    createdAt = ts,
                    archived = f[2] == "1",
                ),
            )
        }
        seq = items.size + 1
    }

    private fun persist() {
        store.put(
            "memory.items",
            items.joinToString("\n") {
                listOf(
                    it.id,
                    it.createdAt.toString(),
                    if (it.archived) "1" else "0",
                    it.tags.joinToString(","),
                    KvCodec.esc(it.text),
                ).joinToString("|")
            },
        )
    }

    fun add(text: String, tags: List<String>, now: Long) {
        if (text.isBlank()) return
        items.add(0, Memory("m${seq++}", text.trim(), tags.filter { it.isNotBlank() }, now, archived = false))
        persist()
    }

    fun archive(id: String) {
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return
        items[index] = items[index].copy(archived = true)
        persist()
    }

    fun restore(id: String) {
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return
        items[index] = items[index].copy(archived = false)
        persist()
    }

    fun remove(id: String) {
        items.removeAll { it.id == id }
        persist()
    }
}
