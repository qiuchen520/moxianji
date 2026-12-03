package dev.ink.moxianji.domain.tavern

/**
 * 提示词宏（按酒馆公开格式重写，纯 Kotlin，不依赖任何 JS 实现）。
 *
 * 支持的写法（大小写不敏感）：
 *  - {{char}} / {{user}} / {{description}} / {{personality}} / {{scenario}} / {{mes_example}}
 *  - {{persona}} / {{charPrompt}} / {{charInstruction}}
 *  - {{lastMessage}} / {{last_user_message}}
 *  - {{time}} / {{date}} / {{weekday}}（由调用方传字符串，本层不碰平台时间）
 *  - {{random:a,b,c}} / {{pick::a::b}}（用注入的随机源，方便测试）
 *  - {{getvar::名字}} / {{setvar::名字::值}} / {{addvar::名字::增量}} / {{incvar::名字}}
 *
 * 未知宏原样保留（酒馆也是这个行为，方便用户发现自己写错）。
 */
object Macros {

    fun expand(
        text: String,
        char: String,
        user: String,
        extras: Map<String, String> = emptyMap(),
        variables: MutableMap<String, String> = mutableMapOf(),
        time: String = "",
        date: String = "",
        weekday: String = "",
        random: () -> Double = { kotlin.random.Random.nextDouble() },
    ): String {
        // 先处理带参数的宏，避免里面的逗号被外层替换吃掉
        var result = text
        result = expandRandom(result, random)
        result = expandVariables(result, variables)
        result = expandSimple(result, char, user, extras, time, date, weekday)
        return result
    }

    private fun expandSimple(
        text: String,
        char: String,
        user: String,
        extras: Map<String, String>,
        time: String,
        date: String,
        weekday: String,
    ): String {
        val map = buildMap {
            put("char", char)
            put("user", user)
            put("time", time)
            put("date", date)
            put("weekday", weekday)
            extras.forEach { (k, v) -> put(k.lowercase(), v) }
        }
        return Regex("\\{\\{\\s*([A-Za-z_][A-Za-z0-9_]*)\\s*}}").replace(text) { m ->
            map[m.groupValues[1].lowercase()] ?: m.value
        }
    }

    private fun expandRandom(text: String, random: () -> Double): String {
        var out = text
        // {{random:a,b,c}} 和 {{random::a::b}}
        val randomComma = Regex("\\{\\{\\s*random\\s*:([^{}]+)}}", RegexOption.IGNORE_CASE)
        while (true) {
            val match = randomComma.find(out) ?: break
            val options = match.groupValues[1].split(',', '|').map { it.trim() }.filter { it.isNotEmpty() }
            out = out.replaceRange(match.range, options.pick(random))
        }
        val pick = Regex("\\{\\{\\s*pick\\s*::([^{}]+)}}", RegexOption.IGNORE_CASE)
        while (true) {
            val match = pick.find(out) ?: break
            val options = match.groupValues[1].split("::").map { it.trim() }.filter { it.isNotEmpty() }
            out = out.replaceRange(match.range, options.pick(random))
        }
        return out
    }

    private fun List<String>.pick(random: () -> Double): String {
        if (isEmpty()) return ""
        val index = (random() * size).toInt().coerceIn(0, lastIndex)
        return this[index]
    }

    private fun expandVariables(text: String, variables: MutableMap<String, String>): String {
        var out = text
        val setvar = Regex("\\{\\{\\s*setvar\\s*::\\s*([^:{}]+?)\\s*::\\s*([^{}]*)}}", RegexOption.IGNORE_CASE)
        out = setvar.replace(out) { m ->
            variables[m.groupValues[1].trim()] = m.groupValues[2].trim()
            ""
        }
        val addvar = Regex("\\{\\{\\s*addvar\\s*::\\s*([^:{}]+?)\\s*::\\s*([^{}]*)}}", RegexOption.IGNORE_CASE)
        out = addvar.replace(out) { m ->
            val name = m.groupValues[1].trim()
            val delta = m.groupValues[2].trim().toIntOrNull() ?: 0
            val old = variables[name]?.toIntOrNull() ?: 0
            variables[name] = (old + delta).toString()
            ""
        }
        val incvar = Regex("\\{\\{\\s*incvar\\s*::\\s*([^:{}]+?)\\s*}}", RegexOption.IGNORE_CASE)
        out = incvar.replace(out) { m ->
            val name = m.groupValues[1].trim()
            variables[name] = ((variables[name]?.toIntOrNull() ?: 0) + 1).toString()
            ""
        }
        val getvar = Regex("\\{\\{\\s*getvar\\s*::\\s*([^:{}]+?)\\s*}}", RegexOption.IGNORE_CASE)
        out = getvar.replace(out) { m -> variables[m.groupValues[1].trim()] ?: "" }
        return out
    }
}
