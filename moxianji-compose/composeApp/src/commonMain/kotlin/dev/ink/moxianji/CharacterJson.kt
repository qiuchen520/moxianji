package dev.ink.moxianji

/**
 * 角色卡 JSON 读写：导出对齐 SillyTavern Character Card V2（spec=chara_card_v2），
 * 导入也能吃 `{ "data": {...} }` 或扁平的老格式。纯 Kotlin 字符串处理，不涉及任何 Web。
 */
object CharacterJson {

    private fun esc(text: String): String = buildString {
        for (ch in text) {
            when (ch) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
    }

    private fun unesc(text: String): String {
        val out = StringBuilder()
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '\\' && i + 1 < text.length) {
                when (val n = text[i + 1]) {
                    'n' -> out.append('\n')
                    'r' -> out.append('\r')
                    't' -> out.append('\t')
                    '"' -> out.append('"')
                    '\\' -> out.append('\\')
                    'u' -> {
                        val hex = text.substring(i + 2, minOf(i + 6, text.length))
                        out.append(hex.toIntOrNull(16)?.toChar() ?: ' ')
                        i += 4
                    }
                    else -> out.append(n)
                }
                i += 2
            } else {
                out.append(c)
                i += 1
            }
        }
        return out.toString()
    }

    private fun field(json: String, key: String): String? {
        val pattern = Regex("\"$key\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"")
        return pattern.find(json)?.groupValues?.get(1)?.let { unesc(it) }
    }

    private fun arrayField(json: String, key: String): List<String> {
        val pattern = Regex("\"$key\"\\s*:\\s*\\[((?:\\\\.|[^\\]\\\\])*)]")
        val body = pattern.find(json)?.groupValues?.get(1) ?: return emptyList()
        return Regex("\"((?:\\\\.|[^\"\\\\])*)\"").findAll(body)
            .map { unesc(it.groupValues[1]) }
            .toList()
    }

    fun export(card: CharacterCard): String = buildString {
        append("{\n")
        append("  \"spec\": \"chara_card_v2\",\n")
        append("  \"spec_version\": \"2.0\",\n")
        append("  \"data\": {\n")
        fun stringField(key: String, value: String, comma: Boolean = true) {
            append("    \"").append(key).append("\": \"").append(esc(value)).append("\"")
            if (comma) append(",")
            append("\n")
        }
        stringField("name", card.name)
        stringField("description", card.description)
        stringField("personality", card.personality)
        stringField("scenario", card.scenario)
        stringField("first_mes", card.firstMes)
        stringField("mes_example", card.mesExample)
        stringField("system_prompt", card.systemPrompt)
        stringField("post_history_instructions", card.postHistory)
        stringField("creator_notes", "墨线机导出")
        append("    \"alternate_greetings\": [")
        append(card.alternateGreetings.joinToString(", ") { "\"" + esc(it) + "\"" })
        append("],\n")
        append("    \"tags\": [")
        append(card.tags.joinToString(", ") { "\"" + esc(it) + "\"" })
        append("],\n")
        stringField("creator", "moxianji")
        stringField("character_version", "1.0", comma = false)
        append("  }\n")
        append("}")
    }

    fun import(raw: String, fallbackId: String): CharacterCard? {
        val text = raw.trim()
        if (!text.startsWith("{") || text.length < 20) return null
        val name = field(text, "name") ?: return null
        return CharacterCard(
            id = fallbackId,
            name = name,
            avatar = field(text, "avatar_emoji") ?: "🌙",
            description = field(text, "description") ?: "",
            personality = field(text, "personality") ?: "",
            scenario = field(text, "scenario") ?: "",
            firstMes = field(text, "first_mes") ?: "",
            mesExample = field(text, "mes_example") ?: "",
            systemPrompt = field(text, "system_prompt") ?: "",
            postHistory = field(text, "post_history_instructions") ?: "",
            alternateGreetings = arrayField(text, "alternate_greetings"),
            tags = arrayField(text, "tags"),
            model = field(text, "model") ?: "",
            lorebookId = "",
            presetId = "default",
        )
    }
}
