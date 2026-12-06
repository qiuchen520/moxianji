package dev.ink.moxianji.domain

/**
 * 键值存储里「一行多字段」的转义。原先每个 Store 各写一份，且把 | 换成全角 ／ 导致
 * 存盘后正文变形；统一到这里：\ 换行 | 都用反斜杠转义。
 *
 * shortcut: 老数据里已经被写成 ／ 的竖线不还原（分不清用户真的打的全角斜杠）。
 */
object KvCodec {

    /** \ -> \\，换行 -> \n，| -> \p（p 取 pipe）。 */
    fun esc(text: String): String = text
        .replace("\\", "\\\\")
        .replace("\n", "\\n")
        .replace("|", "\\p")

    fun unesc(text: String): String {
        val out = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '\\' && i + 1 < text.length) {
                when (text[i + 1]) {
                    'n' -> out.append('\n')
                    'p' -> out.append('|')
                    '\\' -> out.append('\\')
                    else -> out.append(text[i + 1])
                }
                i += 2
            } else {
                out.append(c)
                i += 1
            }
        }
        return out.toString()
    }

    /** 一行一个元素：元素内的换行与竖线都会被转义。 */
    fun joinLines(items: List<String>): String = items.joinToString("\n") { esc(it) }

    fun splitLines(raw: String?): List<String> =
        raw?.lineSequence()?.filter { it.isNotBlank() }?.map { unesc(it) }?.toList() ?: emptyList()
}
