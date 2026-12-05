package dev.ink.moxianji

/** 官网公告（moxian.cloudzyro.app/notice.json）。读不到就当没有，不打扰用户。 */
data class Notice(
    val latest: String,
    val text: String,
    val updated: String,
)

private fun field(raw: String, key: String): String =
    Regex("\"$key\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").find(raw)?.groupValues?.get(1)
        ?.replace("\\n", "\n")?.replace("\\\"", "\"")
        .orEmpty()

suspend fun fetchNotice(): Notice? = try {
    val raw = httpGet("https://moxian.cloudzyro.app/notice.json", emptyMap())
    Notice(field(raw, "latest"), field(raw, "notice"), field(raw, "updated"))
} catch (_: Exception) {
    null
}
