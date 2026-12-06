package dev.ink.moxianji

import dev.ink.moxianji.domain.KvCodec

/**
 * 全量备份：把键值存储整个打包成一段文本，换机/重装前复制走，到新机器粘贴回来。
 * 一行一条 `key|值`（值里的换行/竖线用 KvCodec 转义），第一行是格式标记。
 */
object Backup {

    const val MAGIC = "MOX-BACKUP-1"

    fun export(store: LayoutStore): String = buildString {
        appendLine(MAGIC)
        store.keys().sorted().forEach { key ->
            val value = store.get(key) ?: return@forEach
            append(key).append('|').append(KvCodec.esc(value)).append('\n')
        }
    }

    /** 返回（恢复条数, 错误说明）。格式不对时一条都不写，避免把现有资料洗掉。 */
    fun restore(store: LayoutStore, text: String): Pair<Int, String?> {
        val lines = text.trim().lines()
        if (lines.firstOrNull()?.trim() != MAGIC) {
            return 0 to "这不是墨线机的备份文件（第一行应为 $MAGIC）"
        }
        val entries = lines.drop(1).filter { it.isNotBlank() }.mapNotNull { line ->
            val idx = line.indexOf('|')
            if (idx <= 0) null else line.substring(0, idx) to KvCodec.unesc(line.substring(idx + 1))
        }
        if (entries.isEmpty()) return 0 to "备份里没有内容"
        entries.forEach { (key, value) -> store.put(key, value) }
        return entries.size to null
    }
}
