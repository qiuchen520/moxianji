package dev.ink.moxianji.domain.tavern

/**
 * 世界书（World Info）条目与扫描器，按酒馆公开行为重写：
 *  - 主关键词命中才算候选；配了次关键词（secondary）则正文里也必须出现其中之一
 *  - 支持正则关键词（regexKeys）
 *  - constant 条目不用关键词，永远注入
 *  - probability 命中后仍按概率丢弃
 *  - order/depth/role 决定注入顺序与位置
 *  - 递归扫描：命中条目正文可以再触发别的条目（最多 maxRecursion 轮）
 */
data class LoreEntryV2(
    val id: String,
    val keys: List<String>,
    val content: String,
    val secondaryKeys: List<String> = emptyList(),
    val regexKeys: Boolean = false,
    val enabled: Boolean = true,
    val constant: Boolean = false,
    val probability: Float = 1f,
    val order: Int = 100,
    val depth: Int = 0,
    val role: String = "system",
    val inclusionGroup: String = "",
    val groupWeight: Float = 1f,
    /** 当前请求命中后，接下来 N 轮都保持激活（简化版 sticky）。 */
    val sticky: Int = 0,
    /** 进入冷却后 N 轮不再触发（简化版 cooldown）。 */
    val cooldown: Int = 0,
)

data class LoreHit(
    val id: String,
    val keys: List<String>,
    val depth: Int,
    val order: Int,
    val role: String,
    val content: String,
)

object WorldScanner {

    /**
     * @param recentText 最近对话 + 上一轮命中内容
     * @param budgetChars 注入内容的总字符预算（粗略 4 字符 ≈ 1 token 的上限，超出就停）
     */
    fun scan(
        entries: List<LoreEntryV2>,
        recentText: String,
        budgetChars: Int = 6000,
        maxRecursion: Int = 2,
        random: () -> Double = { kotlin.random.Random.nextDouble() },
    ): List<LoreHit> {
        if (entries.isEmpty()) return emptyList()
        val hits = LinkedHashMap<String, LoreHit>()
        val usedGroups = mutableSetOf<String>()
        var corpus = recentText
        var used = 0
        var round = 0
        var active = entries.filter { it.enabled }
        while (active.isNotEmpty() && round <= maxRecursion && used < budgetChars) {
            val matched = active.filter { triggered(it, corpus, random) }
                .sortedWith(compareBy({ it.order }, { it.id }))
            val newOnes = matched.filter { it.id !in hits }
            if (newOnes.isEmpty()) break
            var added = 0
            for (entry in newOnes) {
                if (used + entry.content.length > budgetChars) break
                // 同一 inclusion group 只取第一条
                if (entry.inclusionGroup.isNotBlank() && entry.inclusionGroup in usedGroups) continue
                hits[entry.id] = LoreHit(
                    id = entry.id,
                    keys = matchedKeys(entry, corpus).ifEmpty { listOf("常驻") },
                    depth = entry.depth,
                    order = entry.order,
                    role = entry.role,
                    content = entry.content,
                )
                if (entry.inclusionGroup.isNotBlank()) usedGroups.add(entry.inclusionGroup)
                used += entry.content.length
                corpus = corpus + "\n" + entry.content
                added += 1
            }
            if (added == 0) break
            active = active.filter { it.id !in hits }
            round += 1
        }
        return hits.values.toList()
    }

    private fun triggered(entry: LoreEntryV2, text: String, random: () -> Double): Boolean {
        if (entry.constant) return true
        val primary = matchedKeys(entry, text)
        if (primary.isEmpty()) return false
        if (entry.secondaryKeys.isNotEmpty()) {
            val secondaryHit = entry.secondaryKeys.any { key ->
                key.isNotBlank() && text.contains(key, ignoreCase = true)
            }
            if (!secondaryHit) return false
        }
        return entry.probability >= 1f || random() < entry.probability
    }

    fun matchedKeys(entry: LoreEntryV2, text: String): List<String> =
        entry.keys.filter { key ->
            if (key.isBlank()) return@filter false
            if (entry.regexKeys) {
                try {
                    Regex(key, RegexOption.IGNORE_CASE).containsMatchIn(text)
                } catch (_: Exception) {
                    false
                }
            } else {
                text.contains(key, ignoreCase = true)
            }
        }
}
