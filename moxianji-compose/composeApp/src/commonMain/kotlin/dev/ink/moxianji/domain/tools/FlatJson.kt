package dev.ink.moxianji.domain.tools

/**
 * 工具参数只解析「扁平 JSON 对象」：{"name":"guard_add","app":"com.x.x","label":"小红书"}。
 * 模型偶尔会写数字/布尔/数组，这里统一转成字符串，省得引一个大 JSON 库。
 */
object FlatJson {

    fun parseObject(raw: String): Map<String, String> {
        val out = linkedMapOf<String, String>()
        var i = raw.indexOf('{')
        if (i < 0) return out
        i += 1
        while (i < raw.length) {
            while (i < raw.length && (raw[i].isWhitespace() || raw[i] == ',')) i++
            if (i >= raw.length || raw[i] == '}') break
            if (raw[i] != '"') break
            val key = readString(raw, i) ?: break
            i = key.second
            while (i < raw.length && raw[i].isWhitespace()) i++
            if (i >= raw.length || raw[i] != ':') break
            i += 1
            while (i < raw.length && raw[i].isWhitespace()) i++
            if (i >= raw.length) break
            when (raw[i]) {
                '"' -> {
                    val value = readString(raw, i) ?: break
                    out[key.first] = value.first
                    i = value.second
                }
                '[' -> {
                    val end = raw.indexOf(']', i)
                    if (end < 0) break
                    val body = raw.substring(i + 1, end)
                    val items = Regex("\"((?:\\\\.|[^\"\\\\])*)\"").findAll(body)
                        .map { unescape(it.groupValues[1]) }
                        .toList()
                    out[key.first] = items.joinToString(",")
                    i = end + 1
                }
                else -> {
                    var end = i
                    while (end < raw.length && raw[end] != ',' && raw[end] != '}') end++
                    out[key.first] = raw.substring(i, end).trim()
                    i = end
                }
            }
        }
        return out
    }

    /** 返回 (值, 结束下标)。 */
    private fun readString(raw: String, start: Int): Pair<String, Int>? {
        if (start >= raw.length || raw[start] != '"') return null
        val sb = StringBuilder()
        var i = start + 1
        while (i < raw.length) {
            val c = raw[i]
            if (c == '\\' && i + 1 < raw.length) {
                sb.append(
                    when (raw[i + 1]) {
                        'n' -> '\n'
                        't' -> '\t'
                        'r' -> '\r'
                        else -> raw[i + 1]
                    },
                )
                i += 2
                continue
            }
            if (c == '"') return sb.toString() to i + 1
            sb.append(c)
            i += 1
        }
        return null
    }

    private fun unescape(text: String): String = text
        .replace("\\\"", "\"")
        .replace("\\\\", "\\")
        .replace("\\n", "\n")
}
