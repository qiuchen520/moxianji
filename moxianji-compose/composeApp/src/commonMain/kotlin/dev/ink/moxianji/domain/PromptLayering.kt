package dev.ink.moxianji.domain

import dev.ink.moxianji.CharacterCard
import dev.ink.moxianji.ChatTurn
import dev.ink.moxianji.Lorebook
import dev.ink.moxianji.Preset
import dev.ink.moxianji.RegexRule

/**
 * 纯 Kotlin（无 Compose 依赖）的提示词分层装配，按酒馆规则：
 *  - depth 0：紧跟在历史最后一条之后
 *  - depth N>0：插在历史倒数第 N 条之前
 *  - 同一 depth 内按 order 升序
 * 这里只产出给 /chat/completions 的 messages，UI 不参与。
 */
data class LayeredMessage(
    val depth: Int,   // 0 = 末尾；越大越靠前
    val order: Int,   // 同 depth 内排序
    val role: String,
    val content: String,
    /** 世界书命中提示用：这条来自哪（关键词 / 常驻）。 */
    val label: String = "",
)

object PromptLayering {

    fun macro(text: String, char: String, user: String): String = text
        .replace("{{char}}", char)
        .replace("{{user}}", user)
        .replace("<BOT>", char)
        .replace("<USER>", user)

    /** 世界书：常驻 + 命中关键词；order 决定先后，depth 决定插在哪。 */
    fun loreEntries(
        book: Lorebook?,
        recentText: String,
        char: String,
        user: String,
    ): List<LayeredMessage> {
        if (book == null) return emptyList()
        return book.entries
            .asSequence()
            .filter { it.enabled }
            .filter { entry ->
                val triggered = entry.constant || entry.keys.any { key ->
                    key.isNotBlank() && recentText.contains(key, ignoreCase = true)
                }
                triggered && (entry.probability >= 1f || kotlin.random.Random.nextFloat() < entry.probability)
            }
            .sortedWith(compareBy({ it.depth }, { it.order }))
            .map { entry ->
                LayeredMessage(
                    depth = entry.depth.coerceAtLeast(0),
                    order = entry.order,
                    role = "system",
                    content = macro(entry.content, char, user),
                    label = entry.keys.joinToString("/").ifBlank { "常驻" },
                )
            }
            .toList()
    }

    /** 角色卡 + 预设 → 基础 system 层（depth 很大，永远排最前）。 */
    fun baseBlocks(
        character: CharacterCard,
        preset: Preset?,
        userName: String,
    ): List<LayeredMessage> {
        val char = character.name
        val user = userName.ifBlank { "我" }
        val blocks = mutableListOf<String>()
        fun add(text: String) {
            if (text.isNotBlank()) blocks.add(macro(text, char, user))
        }

        add(preset?.systemPrompt ?: "")
        add(character.systemPrompt)
        if (character.tags.isNotEmpty()) add("标签：${character.tags.joinToString("、")}")
        if (character.description.isNotBlank()) add("角色设定：\n${character.description}")
        if (character.personality.isNotBlank()) add("性格：\n${character.personality}")
        if (character.scenario.isNotBlank()) add("场景：\n${character.scenario}")
        if (character.mesExample.isNotBlank()) add("对话示例：\n${character.mesExample}")
        if (character.memory.isNotBlank()) add("长期记忆（之前发生过的事）：\n${character.memory}")
        val result = mutableListOf<LayeredMessage>()
        preset?.prompts?.filter { it.enabled }?.forEach { block ->
            result.add(
                LayeredMessage(
                    depth = block.depth.coerceAtLeast(0),
                    order = block.order,
                    role = block.role.ifBlank { "system" },
                    content = macro(block.content, char, user),
                ),
            )
        }
        if (blocks.isNotEmpty()) {
            result.add(LayeredMessage(999, 0, "system", blocks.joinToString("\n\n")))
        }
        // 后置指令：depth 0 = 紧贴最后一条
        if (character.postHistory.isNotBlank()) {
            result.add(LayeredMessage(0, 1000, "system", macro(character.postHistory, char, user)))
        }
        return result
    }

    /**
     * 组装最终 messages：
     * 1) 所有 depth>0 的层按 (depth 降序, order 升序) 前置到历史最前；
     * 2) 历史保持原顺序；
     * 3) depth==0 的层追加到最后。
     */
    fun build(
        systemLayers: List<LayeredMessage>,
        lore: List<LayeredMessage>,
        history: List<ChatTurn>,
    ): List<ChatTurn> {
        val all = (systemLayers + lore).filter { it.content.isNotBlank() }
        val head = all.filter { it.depth > 0 }
            .sortedWith(compareByDescending<LayeredMessage> { it.depth }.thenBy { it.order })
        val tail = all.filter { it.depth <= 0 }
            .sortedBy { it.order }
        val out = mutableListOf<ChatTurn>()
        head.forEach { out.add(ChatTurn(it.role, it.content)) }
        out.addAll(history)
        tail.forEach { out.add(ChatTurn(it.role, it.content)) }
        return out
    }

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
