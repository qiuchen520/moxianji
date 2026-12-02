package dev.ink.moxianji.domain

/** 把一段 AI 回复切成几条短消息，模拟真人一条条发的效果。 */
object TextSlicing {

    fun splitBubbles(text: String, maxBubbles: Int = 3): List<String> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return emptyList()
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
}
