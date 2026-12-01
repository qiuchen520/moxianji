package dev.ink.moxianji

/** 发一个 POST JSON，返回响应正文。各平台自己实现。 */
expect suspend fun postJson(url: String, headers: Map<String, String>, body: String): String

data class ChatTurn(val role: String, val content: String)

private fun escape(text: String): String = buildString {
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

/** OpenAI 兼容的 /chat/completions 请求体。 */
fun chatRequestBody(model: String, system: String, turns: List<ChatTurn>): String = buildString {
    append("{\"model\":\"")
    append(escape(model))
    append("\",\"stream\":false,\"messages\":[")
    if (system.isNotBlank()) {
        append("{\"role\":\"system\",\"content\":\"").append(escape(system)).append("\"},")
    }
    turns.forEachIndexed { index, turn ->
        if (index > 0) append(",")
        append("{\"role\":\"").append(escape(turn.role)).append("\",\"content\":\"")
            .append(escape(turn.content)).append("\"}")
    }
    append("]}")
}

/**
 * 从响应里抠出第一条回复的 content。
 * shortcut: 手写最小解析，只认 OpenAI 格式的 choices[0].message.content；要支持更多字段就换 kotlinx.serialization。
 */
fun extractReply(json: String): String {
    val key = "\"content\""
    var from = 0
    // 跳过 reasoning_content 之类的同名字段之前的部分，取最后一个 content 更稳
    var found = -1
    while (true) {
        val index = json.indexOf(key, from)
        if (index < 0) break
        found = index
        from = index + key.length
    }
    if (found < 0) return json.trim().take(500)
    var i = json.indexOf(':', found + key.length)
    if (i < 0) return ""
    i += 1
    while (i < json.length && json[i].isWhitespace()) i++
    if (i >= json.length || json[i] != '"') return ""
    i += 1
    val out = StringBuilder()
    while (i < json.length) {
        val ch = json[i]
        if (ch == '\\' && i + 1 < json.length) {
            when (val next = json[i + 1]) {
                'n' -> out.append('\n')
                'r' -> out.append('\r')
                't' -> out.append('\t')
                'u' -> {
                    val hex = json.substring(i + 2, minOf(i + 6, json.length))
                    out.append(hex.toIntOrNull(16)?.toChar() ?: ' ')
                    i += 4
                }
                else -> out.append(next)
            }
            i += 2
            continue
        }
        if (ch == '"') break
        out.append(ch)
        i += 1
    }
    return out.toString()
}
