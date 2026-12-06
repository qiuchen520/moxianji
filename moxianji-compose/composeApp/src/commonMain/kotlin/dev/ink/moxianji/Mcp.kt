package dev.ink.moxianji

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import dev.ink.moxianji.domain.KvCodec

/**
 * 内置预设：小红书 MCP（开源 xiaohongshu-mcp 的 Go 服务器，默认本机 18060 端口）。
 * 工具：check-login / search / list-feeds / get-feed-detail / publish / post-comment /
 *      reply-comment / like-feed / favorite-feed / user-profile / login / get-qrcode
 */
val BuiltinXhsServer = McpServer(
    name = "小红书",
    url = "http://127.0.0.1:18060/mcp",
    headers = "",
    enabled = true,
)

/** 一台 MCP 服务器：名称 / JSON-RPC 地址 / 额外请求头（每行 Key: Value）/ 是否启用。 */
data class McpServer(val name: String, val url: String, val headers: String, val enabled: Boolean = true)

/** MCP 配置（键值存储：一行 name|url|headers|enabled）。 */
class McpStore(private val store: LayoutStore) {
    var version by mutableIntStateOf(0); private set

    fun all(): List<McpServer> {
        val raw = store.get(KEY) ?: return emptyList()
        return raw.lineSequence().filter { it.isNotBlank() }.mapNotNull { line ->
            val f = line.split("|", limit = 4)
            if (f.size < 4) null else McpServer(KvCodec.unesc(f[0]), KvCodec.unesc(f[1]), KvCodec.unesc(f[2]), f[3] == "1")
        }.toList()
    }

    fun enabled(): List<McpServer> = all().filter { it.enabled && it.url.isNotBlank() }

    fun upsert(server: McpServer) = save(all().filterNot { it.name == server.name } + server)

    fun remove(name: String) = save(all().filterNot { it.name == name })

    fun toggle(name: String) = save(all().map { if (it.name == name) it.copy(enabled = !it.enabled) else it })

    private fun save(list: List<McpServer>) {
        store.put(KEY, list.joinToString("\n") {
            "${KvCodec.esc(it.name)}|${KvCodec.esc(it.url)}|${KvCodec.esc(it.headers)}|${if (it.enabled) "1" else "0"}"
        })
        version += 1
    }

    private companion object { const val KEY = "mcp.v1" }
}
