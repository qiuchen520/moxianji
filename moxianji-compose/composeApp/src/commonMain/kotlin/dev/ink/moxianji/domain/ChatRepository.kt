package dev.ink.moxianji.domain

import dev.ink.moxianji.LayoutStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class StoredMessage(val role: String, val text: String)

/** 持久化接口：先走键值存储，之后换成 SQLDelight 实现即可，UI/领域层不用改。 */
interface ChatPersistence {
    fun load(conversationId: String): List<StoredMessage>
    fun save(conversationId: String, messages: List<StoredMessage>)
}

class KeyValueChatPersistence(private val store: LayoutStore) : ChatPersistence {
    private fun key(id: String) = "chat.v2.$id"

    private fun esc(text: String): String = text
        .replace("\\", "\\\\")
        .replace("\n", "\\n")
        .replace("|", "／")

    private fun unesc(text: String): String {
        val out = StringBuilder()
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '\\' && i + 1 < text.length) {
                when (text[i + 1]) {
                    'n' -> out.append('\n')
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

    override fun load(conversationId: String): List<StoredMessage> {
        val raw = store.get(key(conversationId)) ?: return emptyList()
        return raw.lineSequence().filter { it.isNotBlank() }.mapNotNull { line ->
            val f = line.split("|", limit = 2)
            if (f.size < 2) null else StoredMessage(f[0], unesc(f[1]))
        }.toList()
    }

    override fun save(conversationId: String, messages: List<StoredMessage>) {
        store.put(
            key(conversationId),
            messages.joinToString("\n") { "${it.role}|${esc(it.text)}" },
        )
    }
}

/**
 * 会话仓储（纯 Kotlin + Flow，不依赖 Compose）：
 * 流式输出过程中按节流频率落盘，重启后能原样恢复。
 */
class ChatRepository(private val persistence: ChatPersistence) {
    private val cache = mutableMapOf<String, MutableList<StoredMessage>>()
    private val _state = MutableStateFlow<Map<String, List<StoredMessage>>>(emptyMap())
    val state: StateFlow<Map<String, List<StoredMessage>>> = _state

    fun messages(conversationId: String): List<StoredMessage> {
        cache[conversationId]?.let { return it.toList() }
        val loaded = persistence.load(conversationId).toMutableList()
        cache[conversationId] = loaded
        publish()
        return loaded.toList()
    }

    private fun list(conversationId: String): MutableList<StoredMessage> =
        cache.getOrPut(conversationId) {
            persistence.load(conversationId).toMutableList()
        }

    fun append(conversationId: String, message: StoredMessage) {
        list(conversationId).add(message)
        flush(conversationId)
    }

    /** 流式过程中的增量更新；persistNow=false 时只更新内存状态，靠调用方节流落盘。 */
    fun updateLast(conversationId: String, text: String, persistNow: Boolean = true) {
        val items = list(conversationId)
        if (items.isEmpty()) return
        items[items.lastIndex] = items.last().copy(text = text)
        if (persistNow) flush(conversationId) else publish()
    }

    fun removeAt(conversationId: String, index: Int) {
        val items = list(conversationId)
        if (index !in items.indices) return
        items.removeAt(index)
        flush(conversationId)
    }

    fun removeLast(conversationId: String) {
        val items = list(conversationId)
        if (items.isNotEmpty()) items.removeAt(items.lastIndex)
        flush(conversationId)
    }

    fun replace(conversationId: String, messages: List<StoredMessage>) {
        cache[conversationId] = messages.toMutableList()
        flush(conversationId)
    }

    fun clear(conversationId: String) {
        cache[conversationId] = mutableListOf()
        flush(conversationId)
    }

    fun flush(conversationId: String) {
        persistence.save(conversationId, list(conversationId).toList())
        publish()
    }

    private fun publish() {
        _state.value = cache.mapValues { it.value.toList() }
    }
}
