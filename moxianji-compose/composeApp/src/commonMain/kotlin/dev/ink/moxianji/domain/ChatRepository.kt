package dev.ink.moxianji.domain

import dev.ink.moxianji.LayoutStore
import dev.ink.moxianji.nowMillis
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * 一条消息。variants > 1 表示这条回复被重新生成过多次，可以左右翻版本（酒馆的 sweep）。
 * text 永远等于 variants[variantIndex]。
 */
data class StoredMessage(
    val role: String,
    val text: String,
    val variants: List<String> = listOf(text),
    val variantIndex: Int = 0,
    /** 群聊里是谁说的（空=私聊）。 */
    val speaker: String = "",
    /** 发出去的时间（毫秒）；0 = 老存档没有时间。 */
    val ts: Long = 0,
    /** 图片消息：应用私有目录里的文件路径（空 = 纯文字）。 */
    val imagePath: String = "",
    /** 深度思考内容（模型的 reasoning），空 = 没有。 */
    val reasoning: String = "",
)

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
            val f = line.split("|", limit = 7)
            when {
                f.size >= 3 -> {
                    val variants = unesc(f[2]).split('\u0004').filter { it.isNotEmpty() }
                    val index = (f[1].toIntOrNull() ?: 0).coerceIn(0, maxOf(0, variants.size - 1))
                    if (variants.isEmpty()) null
                    else StoredMessage(
                        f[0], variants[index], variants, index,
                        speaker = if (f.size >= 4) unesc(f[3]) else "",
                        ts = if (f.size >= 5) f[4].toLongOrNull() ?: 0L else 0L,
                        imagePath = if (f.size >= 6) unesc(f[5]) else "",
                        reasoning = if (f.size >= 7) unesc(f[6]) else "",
                    )
                }

                f.size == 2 -> StoredMessage(f[0], unesc(f[1]))
                else -> null
            }
        }.toList()
    }

    override fun save(conversationId: String, messages: List<StoredMessage>) {
        store.put(
            key(conversationId),
            messages.joinToString("\n") {
                val variants = if (it.variants.isEmpty()) listOf(it.text) else it.variants
                val idx = it.variantIndex.coerceIn(0, variants.lastIndex)
                // shortcut: 版本之间用 \u0004 分隔，正文里出现这个字符的概率极低
                "${it.role}|$idx|${esc(variants.joinToString("\u0004"))}|${esc(it.speaker)}|${it.ts}|${esc(it.imagePath)}|${esc(it.reasoning)}"
            },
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
        // 没带时间的（用户消息、助手占位）在这里补上，UI 就能显示时间
        list(conversationId).add(if (message.ts > 0) message else message.copy(ts = nowMillis()))
        flush(conversationId)
    }

    /** 流式过程中的增量更新；persistNow=false 时只更新内存状态，靠调用方节流落盘。 */
    fun updateLast(conversationId: String, text: String, persistNow: Boolean = true) {
        val items = list(conversationId)
        if (items.isEmpty()) return
        items[items.lastIndex] = items.last().copy(text = text)
        if (persistNow) flush(conversationId) else publish()
    }

    /** 追加一条带多版本的消息（重新生成时把旧版本一起带上）。 */
    fun appendWithVariants(
        conversationId: String,
        role: String,
        variants: List<String>,
        index: Int,
        speaker: String = "",
    ) {
        val items = list(conversationId)
        val list = variants.ifEmpty { listOf("") }
        val safeIndex = index.coerceIn(0, list.lastIndex)
        items.add(
            StoredMessage(
                role = role,
                text = list[safeIndex],
                variants = list,
                variantIndex = safeIndex,
                speaker = speaker,
                ts = nowMillis(),
            ),
        )
        flush(conversationId)
    }

    /** 重新生成一条助手消息：保留旧版本，追加新版本并切到最新。 */
    fun addVariant(conversationId: String, index: Int, text: String) {
        val items = list(conversationId)
        if (index !in items.indices) return
        val current = items[index]
        val variants = (if (current.variants.isEmpty()) listOf(current.text) else current.variants) + text
        items[index] = current.copy(
            text = text,
            variants = variants,
            variantIndex = variants.lastIndex,
        )
        flush(conversationId)
    }

    /** 左右切换消息版本。 */
    fun selectVariant(conversationId: String, index: Int, variantIndex: Int) {
        val items = list(conversationId)
        if (index !in items.indices) return
        val current = items[index]
        if (current.variants.isEmpty()) return
        val target = variantIndex.coerceIn(0, current.variants.lastIndex)
        items[index] = current.copy(text = current.variants[target], variantIndex = target)
        flush(conversationId)
    }

    /** 改一条已经发出去的消息（正文 + 当前版本一起改）。 */
    fun editAt(conversationId: String, index: Int, text: String) {
        val list = list(conversationId)
        if (index !in list.indices) return
        val old = list[index]
        val variants = old.variants.toMutableList()
        if (variants.isEmpty()) variants.add(text) else variants[old.variantIndex] = text
        list[index] = old.copy(text = text, variants = variants)
        publish()
        flush(conversationId)
    }

    /** 流式思考过程的增量更新。 */
    fun updateLastReasoning(conversationId: String, reasoning: String) {
        val list = list(conversationId)
        if (list.isEmpty()) return
        list[list.lastIndex] = list.last().copy(reasoning = reasoning)
        publish()
    }

    fun removeAt(conversationId: String, index: Int) {
        val items = list(conversationId)
        if (index !in items.indices) return
        items.removeAt(index)
        flush(conversationId)
    }

    /** 多选批量删除：从后往前删，下标不会串。 */
    fun removeAll(conversationId: String, indices: Collection<Int>) {
        val items = list(conversationId)
        indices.sortedDescending().forEach { if (it in items.indices) items.removeAt(it) }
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
