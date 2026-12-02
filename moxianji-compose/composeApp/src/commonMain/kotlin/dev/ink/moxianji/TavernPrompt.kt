package dev.ink.moxianji

/** 酒馆式提示词装配：预设 → 角色卡 → 世界书（关键词触发）→ 历史 → 后置指令。 */
object TavernPrompt {

    private fun macro(text: String, char: String, user: String): String =
        text.replace("{{char}}", char)
            .replace("{{user}}", user)
            .replace("<BOT>", char)
            .replace("<USER>", user)

    /** 世界书：常驻条目 + 最近对话命中关键词的条目，按 order 从小到大拼接。 */
    fun loreText(book: Lorebook?, recentText: String, char: String, user: String): String {
        if (book == null) return ""
        val hit = book.entries
            .filter { it.enabled }
            .filter { entry ->
                entry.constant || entry.keys.any { key ->
                    key.isNotBlank() && recentText.contains(key, ignoreCase = true)
                }
            }
            .sortedWith(compareBy({ it.order }, { it.id }))
        if (hit.isEmpty()) return ""
        return hit.joinToString("\n") { "- ${macro(it.content, char, user)}" }
    }

    /** 组装 system 提示。 */
    fun systemPrompt(
        character: CharacterCard,
        preset: Preset?,
        lorebook: Lorebook?,
        recentText: String,
        userName: String,
    ): String {
        val char = character.name
        val user = userName.ifBlank { "我" }
        val parts = mutableListOf<String>()

        fun add(text: String) {
            if (text.isNotBlank()) parts.add(macro(text, char, user))
        }

        add(preset?.systemPrompt ?: "")
        add(character.systemPrompt)
        if (character.tags.isNotEmpty()) add("标签：${character.tags.joinToString("、")}")
        if (character.description.isNotBlank()) add("角色设定：\n${character.description}")
        if (character.personality.isNotBlank()) add("性格：\n${character.personality}")
        if (character.scenario.isNotBlank()) add("场景：\n${character.scenario}")
        if (character.mesExample.isNotBlank()) add("对话示例：\n${character.mesExample}")
        val lore = loreText(lorebook, recentText, char, user)
        if (lore.isNotBlank()) add("相关设定（世界书）：\n$lore")
        add(character.postHistory)
        return parts.joinToString("\n\n")
    }

    /** 应用正则替换（酒馆的 regex 脚本）。 */
    fun applyRegex(text: String, rules: List<RegexRule>): String {
        var result = text
        for (rule in rules) {
            if (!rule.enabled || rule.find.isBlank()) continue
            result = try {
                Regex(rule.find).replace(result, rule.replace)
            } catch (_: Exception) {
                result
            }
        }
        return result
    }
}
