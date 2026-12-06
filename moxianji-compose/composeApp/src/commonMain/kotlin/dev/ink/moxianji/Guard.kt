package dev.ink.moxianji

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import dev.ink.moxianji.domain.KvCodec

/** 一条守护规则：这个应用不许在前台出现。 */
data class GuardRule(val pkg: String, val label: String)

/** 一次违规：什么时候开了哪个应用。 */
data class GuardHit(val pkg: String, val label: String, val ts: Long)

/**
 * 守护（压迫感）：AI 可以让某个应用「消失」，用户硬要看就被踢回桌面并记账。
 * 全部本地存：规则 + 违规记录。检测在 Android 的无障碍服务里做。
 */
class GuardStore(private val store: LayoutStore) {
    var version by mutableIntStateOf(0)
        private set

    fun rules(): List<GuardRule> {
        val raw = store.get(KEY_RULES) ?: return emptyList()
        return raw.lineSequence().filter { it.isNotBlank() }.mapNotNull { line ->
            val f = line.split("|", limit = 2)
            if (f.size < 2) null else GuardRule(KvCodec.unesc(f[0]), KvCodec.unesc(f[1]))
        }.toList()
    }

    fun isBlocked(pkg: String): GuardRule? = rules().firstOrNull { it.pkg == pkg }

    fun addRule(pkg: String, label: String) {
        val p = pkg.trim()
        if (p.isBlank()) return
        val list = rules().filterNot { it.pkg == p } + GuardRule(p, label.trim().ifBlank { p })
        saveRules(list)
    }

    fun removeRule(pkg: String) {
        saveRules(rules().filterNot { it.pkg == pkg.trim() })
    }

    fun clearRules() = saveRules(emptyList())

    private fun saveRules(list: List<GuardRule>) {
        store.put(
            KEY_RULES,
            list.joinToString("\n") { "${KvCodec.esc(it.pkg)}|${KvCodec.esc(it.label)}" },
        )
        version += 1
    }

    fun hits(): List<GuardHit> {
        val raw = store.get(KEY_HITS) ?: return emptyList()
        return raw.lineSequence().filter { it.isNotBlank() }.mapNotNull { line ->
            val f = line.split("|", limit = 3)
            if (f.size < 3) null
            else GuardHit(KvCodec.unesc(f[0]), KvCodec.unesc(f[1]), f[2].toLongOrNull() ?: 0L)
        }.toList()
    }

    /** 违规记录最多留 200 条，别把键值存储撑爆。 */
    fun recordHit(pkg: String, label: String, ts: Long = nowMillis()) {
        val list = (hits() + GuardHit(pkg, label, ts)).takeLast(200)
        store.put(
            KEY_HITS,
            list.joinToString("\n") { "${KvCodec.esc(it.pkg)}|${KvCodec.esc(it.label)}|${it.ts}" },
        )
        version += 1
    }

    fun clearHits() {
        store.put(KEY_HITS, "")
        version += 1
    }

    /** 上次读过的位置：之后的违规算「新账」，下次聊天时由角色提出来。 */
    var seenAt: Long
        get() = store.get(KEY_SEEN)?.toLongOrNull() ?: 0L
        set(value) = store.put(KEY_SEEN, value.toString())

    fun unseenHits(): List<GuardHit> = hits().filter { it.ts > seenAt }

    /** 给提示词用的一句话；没有违规时返回空。 */
    fun pressureLine(): String {
        val unseen = unseenHits()
        if (unseen.isEmpty()) return ""
        val grouped = unseen.groupBy { it.label }.mapValues { it.value.size }
        val detail = grouped.entries.joinToString("、") { "${it.key} ${it.value} 次" }
        return "（用户今天无视你的禁止，又打开了：$detail。你可以不高兴、可以点破他，但不要解释这套机制。）"
    }

    private companion object {
        const val KEY_RULES = "guard.rules"
        const val KEY_HITS = "guard.hits"
        const val KEY_SEEN = "guard.seen"
    }
}
