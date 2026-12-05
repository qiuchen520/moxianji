package dev.ink.moxianji

/** 发一个 POST JSON，返回响应正文。各平台自己实现。 */
expect suspend fun postJson(url: String, headers: Map<String, String>, body: String): String

/** 发一个 GET，返回响应正文。 */
expect suspend fun httpGet(url: String, headers: Map<String, String>): String

/**
 * 流式请求：每收到一段增量就回调 onDelta（累积后的完整文本），返回最终文本。
 * 落盘由调用方（ChatRepository）按节流频率处理。
 */
expect suspend fun streamChat(
    url: String,
    headers: Map<String, String>,
    body: String,
    onDelta: suspend (String) -> Unit,
    onReasoning: suspend (String) -> Unit,
): String

/** 用户可能只填 api.deepseek.com 或 https://xxx/v1，这里补齐成完整接口地址。 */
fun normalizeApiUrl(raw: String): String {
    var url = raw.trim()
    if (url.isEmpty()) return url
    if (!url.startsWith("http://") && !url.startsWith("https://")) url = "https://$url"
    url = url.trimEnd('/')
    if (!url.contains("/chat/completions")) url = "$url/chat/completions"
    return url
}

/** 从 /v1 接口地址推出 /models 地址。 */
fun modelsUrlFor(apiBase: String): String {
    val base = normalizeApiUrl(apiBase)
    return base.substringBefore("/chat/completions").trimEnd('/') + "/models"
}

/** /models 返回里抠出模型 id。 */
fun extractModels(json: String): List<String> =
    Regex("\"id\"\\s*:\\s*\"([^\"]+)\"").findAll(json).map { it.groupValues[1] }.toList()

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

/** 直接把 messages 数组写进去（分层装配的 results 用这个）。 */
fun chatRequestBodyRaw(
    model: String,
    messages: List<ChatTurn>,
    temperature: Float? = null,
    maxTokens: Int? = null,
    topP: Float? = null,
    frequencyPenalty: Float? = null,
    presencePenalty: Float? = null,
    stream: Boolean = false,
    deepThink: Boolean = false,
    webSearch: Boolean = false,
): String = buildString {
    append("{\"model\":\"")
    append(escape(model))
    append("\",\"stream\":")
    append(if (stream) "true" else "false")
    // 深度思考：OpenAI 兼容的 reasoning_effort；不支持的服务商一般会忽略
    if (deepThink) append(",\"reasoning_effort\":\"high\"")
    // 联网搜索：部分国内服务商（DashScope/百炼等）认这个字段
    if (webSearch) append(",\"enable_search\":true")
    if (temperature != null) append(",\"temperature\":$temperature")
    if (topP != null) append(",\"top_p\":$topP")
    if (maxTokens != null) append(",\"max_tokens\":$maxTokens")
    if (frequencyPenalty != null && frequencyPenalty != 0f) {
        append(",\"frequency_penalty\":$frequencyPenalty")
    }
    if (presencePenalty != null && presencePenalty != 0f) {
        append(",\"presence_penalty\":$presencePenalty")
    }
    append(",\"messages\":[")
    messages.forEachIndexed { index, turn ->
        if (index > 0) append(",")
        append("{\"role\":\"").append(escape(turn.role)).append("\",\"content\":\"")
            .append(escape(turn.content)).append("\"}")
    }
    append("]}")
}

/** OpenAI 兼容的 /chat/completions 请求体（带预设的采样参数）。 *//** OpenAI 兼容的 /chat/completions 请求体（带预设的采样参数）。 */
fun chatRequestBody(
    model: String,
    system: String,
    turns: List<ChatTurn>,
    temperature: Float? = null,
    maxTokens: Int? = null,
    topP: Float? = null,
    frequencyPenalty: Float? = null,
    presencePenalty: Float? = null,
    stream: Boolean = false,
    deepThink: Boolean = false,
    webSearch: Boolean = false,
): String = buildString {
    append("{\"model\":\"")
    append(escape(model))
    append("\",\"stream\":")
    append(if (stream) "true" else "false")
    // 深度思考：OpenAI 兼容的 reasoning_effort；不支持的服务商一般会忽略
    if (deepThink) append(",\"reasoning_effort\":\"high\"")
    // 联网搜索：部分国内服务商（DashScope/百炼等）认这个字段
    if (webSearch) append(",\"enable_search\":true")
    if (temperature != null) append(",\"temperature\":$temperature")
    if (topP != null) append(",\"top_p\":$topP")
    if (maxTokens != null) append(",\"max_tokens\":$maxTokens")
    if (frequencyPenalty != null && frequencyPenalty != 0f) {
        append(",\"frequency_penalty\":$frequencyPenalty")
    }
    if (presencePenalty != null && presencePenalty != 0f) {
        append(",\"presence_penalty\":$presencePenalty")
    }
    append(",\"messages\":[")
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

/** 深度思考增量：兼容 reasoning_content（DeepSeek）与 reasoning（OpenAI 系）。 */
fun extractReasoning(json: String): String {
    for (key in listOf("reasoning_content", "reasoning")) {
        val keyAt = json.lastIndexOf("\"$key\"")
        if (keyAt < 0) continue
        val colon = json.indexOf(':', keyAt)
        if (colon < 0) continue
        var i = json.indexOf('"', colon) + 1
        if (i <= 0) continue
        val out = StringBuilder()
        while (i < json.length) {
            val c = json[i]
            when {
                c == '\\' && i + 1 < json.length -> {
                    when (val n = json[i + 1]) {
                        'n' -> out.append('\n')
                        't' -> out.append('\t')
                        'r' -> out.append('\r')
                        '"' -> out.append('"')
                        '\\' -> out.append('\\')
                        'u' -> {
                            if (i + 5 < json.length) {
                                runCatching { out.append(json.substring(i + 2, i + 6).toInt(16).toChar()) }
                                i += 4
                            }
                        }
                        else -> out.append(n)
                    }
                    i += 2
                }
                c == '"' -> return out.toString()
                else -> {
                    out.append(c)
                    i += 1
                }
            }
        }
    }
    return ""
}
