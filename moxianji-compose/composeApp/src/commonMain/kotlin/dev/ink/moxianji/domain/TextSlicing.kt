package dev.ink.moxianji.domain

/** 一条要落进聊天记录的气泡：谁说的、内容、是不是旁白。 */
data class Slice(val speaker: String, val text: String, val narration: Boolean = false)

/** 把一段 AI 回复切成几条短消息，模拟真人一条条发的效果。 */
object TextSlicing {

    /** RP 里模型常用这几个当「下一条消息」的分隔线（空行是更常见的写法）。 */
    private val HARD_BREAK = Regex("\\n[ \\t]*(?:-{3,}|\\*{3,}|_{3,}|—{3,}|~{3,})[ \\t]*\\n")
    private val BLANK_LINE = Regex("\\n[ \\t]*\\n+")

    /**
     * 切气泡。优先按模型自己写的分隔（空行 / ---）切；没写才按句子凑。
     * 这样「他发三条」就是三条独立气泡，而不是把一段话平均剪成三份。
     */
    fun splitBubbles(text: String, maxBubbles: Int = 3): List<String> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return emptyList()

        val explicit = trimmed
            .split(HARD_BREAK)
            .flatMap { it.split(BLANK_LINE) }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (explicit.size >= 2) {
            if (explicit.size <= maxBubbles) return explicit
            return explicit.take(maxBubbles - 1) +
                explicit.drop(maxBubbles - 1).joinToString("\n\n")
        }

        if (trimmed.length <= 36) return listOf(trimmed)
        val sentences = trimmed
            .split(Regex("(?<=[。！？!?…；;\\n])"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (sentences.size <= 1) return listOf(trimmed)
        val target = minOf(maxBubbles, sentences.size)
        val per = (sentences.size + target - 1) / target
        return sentences.chunked(per).map { it.joinToString("") }.filter { it.isNotBlank() }
    }

    /**
     * 群聊用：按行拆出「小明：…」「*他笑了笑*」这样的多段；
     * 私聊（没有明确说话人）时交给 [splitBubbles]，按空行/分隔线切。
     */
    fun sliceReply(
        text: String,
        members: List<String> = emptyList(),
        maxBubbles: Int = 3,
        fallbackSpeaker: String = "",
    ): List<Slice> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return emptyList()
        val lines = trimmed.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
        val hasNamedLine = lines.any { speakerPrefix(it, members) != null }

        if (!hasNamedLine) {
            return splitBubbles(trimmed, maxBubbles).map { part ->
                val narration = narrationBody(part)
                if (narration != null) Slice("", narration, true) else Slice(fallbackSpeaker, part)
            }
        }

        val blocks = mutableListOf<Slice>()
        fun push(speaker: String, body: String) {
            val bodyTrimmed = body.trim()
            if (bodyTrimmed.isEmpty()) return
            val narrationText = narrationBody(bodyTrimmed)
            if (narrationText != null) blocks.add(Slice("", narrationText, true))
            else blocks.add(Slice(speaker, bodyTrimmed))
        }

        for (line in lines) {
            val namedLine = speakerPrefix(line, members)
            if (namedLine != null) {
                push(namedLine.first, namedLine.second)
            } else if (narrationBody(line) != null || blocks.isEmpty()) {
                push(fallbackSpeaker, line)
            } else {
                val last = blocks[blocks.lastIndex]
                blocks[blocks.lastIndex] = last.copy(text = last.text + "\n" + line)
            }
        }
        return blocks
    }

    /** 整段被 *…* 或 （…）包起来 → 旁白。返回去掉符号的正文。 */
    private fun narrationBody(text: String): String? {
        val t = text.trim()
        if (t.length < 3) return null
        val pairs = listOf('*' to '*', '（' to '）', '(' to ')', '【' to '】')
        for ((open, close) in pairs) {
            if (t.first() == open && t.last() == close) {
                val inner = t.substring(1, t.length - 1).trim()
                if (inner.isNotEmpty()) return inner
            }
        }
        return null
    }

    /** 「名字：内容」里的名字；名字必须像名字（不超过 12 字、不含标点）。 */
    private fun speakerPrefix(line: String, members: List<String>): Pair<String, String>? {
        val t = line.trimStart()
        if (t.isEmpty() || t[0] == '*' || t[0] == '（' || t[0] == '(') return null
        val idx = t.indexOfFirst { it == '：' || it == ':' }
        if (idx <= 0 || idx > 12) return null
        val name = t.substring(0, idx).trim().removeSurrounding("*").removeSurrounding("\"")
        if (name.isEmpty()) return null
        if (name.any { it in "（）()【】[]*「」\"'，,。.!！?？ " }) return null
        val known = members.isEmpty() || members.any { it == name || it.startsWith(name) }
        if (!known) return null
        return name to t.substring(idx + 1)
    }
}
