package dev.ink.moxianji

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import dev.ink.moxianji.domain.StoredMessage

/** 一条分支会话：从某个角色的某条消息分出来的新会话。 */
data class ForkRef(val cardId: String, val n: Int) {
    val key: String get() = "f:$cardId:$n"
}

/**
 * 会话元信息：自动标题 + 分支登记表（键值存储，纯 Kotlin）。
 * 标题存在 meta.title.<会话key>，分支存在 meta.forks（一行一条 cardId|n）。
 */
class ConvMeta(private val store: LayoutStore) {
    var version by mutableIntStateOf(0)
        private set

    fun title(key: String): String = store.get("meta.title.$key").orEmpty()

    fun setTitle(key: String, title: String) {
        store.put("meta.title.$key", title.replace('\n', ' ').trim())
        version += 1
    }

    /** 自动起标题失败过一次就别每次发消息都再请求一遍。 */
    fun titleTried(key: String): Boolean = store.get("meta.titleFail.$key") == "1"

    fun markTitleTried(key: String, failed: Boolean) {
        store.put("meta.titleFail.$key", if (failed) "1" else "")
        version += 1
    }

    fun forks(): List<ForkRef> {
        val raw = store.get(KEY_FORKS) ?: return emptyList()
        return raw.lineSequence().mapNotNull { line ->
            val f = line.split("|")
            if (f.size != 2 || f[0].isBlank()) return@mapNotNull null
            val n = f[1].toIntOrNull() ?: return@mapNotNull null
            ForkRef(f[0], n)
        }.toList()
    }

    /** 给某个角色开一个新分支，返回它的会话 key。 */
    fun newFork(cardId: String): ForkRef {
        val next = (forks().filter { it.cardId == cardId }.maxOfOrNull { it.n } ?: 0) + 1
        val ref = ForkRef(cardId, next)
        store.put(KEY_FORKS, (forks() + ref).joinToString("\n") { "${it.cardId}|${it.n}" })
        version += 1
        return ref
    }

    fun removeFork(ref: ForkRef) {
        store.put(KEY_FORKS, forks().filterNot { it.cardId == ref.cardId && it.n == ref.n }.joinToString("\n") { "${it.cardId}|${it.n}" })
        store.put("meta.title.${ref.key}", "")
        version += 1
    }

    private companion object {
        const val KEY_FORKS = "meta.forks"
    }
}

/** 自动标题：把前几条对话压成 ≤10 个字的短标题。 */
object TitleGen {
    /** 照 RikkaHub 的 TitleSummary 提示词改写（去掉了 emoji 和多余规则）。 */
    fun prompt(transcript: String): String = """
        把下面这段用户和角色的对话概括成一个短标题。
        1. 语言跟对话一致（中文就写中文）
        2. 不要标点、不要引号、不要特殊符号
        3. 直接输出标题本身，不要解释
        4. 不超过 10 个字

        <content>
        $transcript
        </content>
    """.trimIndent()

    /** 模型偶尔不听话，这里统一裁到 10 字并去掉标点。 */
    fun clean(raw: String): String = raw
        .lineSequence()
        .map { it.trim() }
        .firstOrNull { it.isNotBlank() }
        .orEmpty()
        .replace(Regex("[\\p{Punct}，。！？、；：“”‘’…—·\\[\\]【】（）<>《》「」〔〕\"'`]"), "")
        .trim()
        .take(10)

    /** 调一次模型拿标题；失败返回空字符串，不打扰用户。 */
    suspend fun generate(settings: AppSettings, messages: List<StoredMessage>, userName: String): String {
        val transcript = messages
            .filter { it.text.isNotBlank() }
            .takeLast(6)
            .joinToString("\n") { msg ->
                val who = when {
                    msg.role == "user" -> userName.ifBlank { "我" }
                    msg.speaker.isNotBlank() -> msg.speaker
                    else -> "角色"
                }
                "$who：${msg.text.take(120)}"
            }
        if (transcript.isBlank()) return ""
        return try {
            val raw = postJson(
                normalizeApiUrl(settings.apiBase),
                mapOf(
                    "Authorization" to "Bearer ${settings.apiKey}",
                    "Content-Type" to "application/json",
                ),
                chatRequestBodyRaw(
                    model = settings.model,
                    messages = listOf(
                        ChatTurn("system", "你是给对话起标题的工具，只输出标题。"),
                        ChatTurn("user", prompt(transcript)),
                    ),
                    maxTokens = 32,
                ),
            )
            clean(extractReply(raw))
        } catch (e: Exception) {
            ""
        }
    }
}
