package dev.ink.moxianji

import dev.ink.moxianji.domain.StoredMessage

/** 会话导出：Markdown（带日期分隔和说话人）与纯文本两种。 */
object ConversationExport {

    private fun stamp(ts: Long): String = if (ts <= 0) "" else fmtClock(ts)

    fun markdown(title: String, userName: String, messages: List<StoredMessage>): String = buildString {
        append("# ").append(title.ifBlank { "会话" }).append("\n\n")
        var lastDay = ""
        messages.forEach { msg ->
            val day = if (msg.ts > 0) fmtDay(msg.ts) else ""
            if (day.isNotBlank() && day != lastDay) {
                append("\n## ").append(day).append("\n\n")
                lastDay = day
            }
            val who = when {
                msg.role == "user" -> userName.ifBlank { "我" }
                msg.role == "narrator" -> "旁白"
                msg.speaker.isNotBlank() -> msg.speaker
                else -> "角色"
            }
            val time = stamp(msg.ts)
            append("**").append(who).append("**")
            if (time.isNotBlank()) append(" · ").append(time)
            append("\n\n")
            if (msg.imagePath.isNotBlank()) append("[图片]\n\n")
            if (msg.text.isNotBlank()) append(msg.text.trim()).append("\n\n")
        }
        append("\n---\n导出时间 ").append(fmtClock(nowMillis())).append("\n")
    }

    fun plain(userName: String, messages: List<StoredMessage>): String = messages
        .filter { it.text.isNotBlank() || it.imagePath.isNotBlank() }
        .joinToString("\n") { msg ->
            val who = when {
                msg.role == "user" -> userName.ifBlank { "我" }
                msg.role == "narrator" -> "旁白"
                msg.speaker.isNotBlank() -> msg.speaker
                else -> "角色"
            }
            val body = if (msg.text.isBlank()) "[图片]" else msg.text
            "$who：$body"
        }
}
