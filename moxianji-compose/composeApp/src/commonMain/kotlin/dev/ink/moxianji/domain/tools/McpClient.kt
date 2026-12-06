package dev.ink.moxianji.domain.tools

import dev.ink.moxianji.McpServer
import dev.ink.moxianji.postJson

/**
 * 极简 MCP 客户端：POST JSON-RPC 2.0 到服务器地址。
 * shortcut: 只支持「请求-响应式」HTTP 传输（不维持 SSE 会话、不做 OAuth）；
 * 服务器要求 session 头或纯 SSE 时调不通，等真遇到再补。
 */
object McpClient {

    private fun headersOf(server: McpServer): Map<String, String> = buildMap {
        put("Content-Type", "application/json")
        put("Accept", "application/json, text/event-stream")
        server.headers.lineSequence().forEach { line ->
            val idx = line.indexOf(':')
            if (idx > 0) put(line.substring(0, idx).trim(), line.substring(idx + 1).trim())
        }
    }

    private suspend fun rpc(server: McpServer, body: String): String =
        postJson(server.url, headersOf(server), body)

    private fun rpcBody(id: Int, method: String, params: String): String =
        """{"jsonrpc":"2.0","id":$id,"method":"$method","params":$params}"""

    /** 握手：initialize + notifications/initialized（失败不致命，很多服务器不需要）。 */
    suspend fun initialize(server: McpServer): String {
        val init = rpc(
            server,
            rpcBody(
                1, "initialize",
                """{"protocolVersion":"2024-11-05","capabilities":{},"clientInfo":{"name":"moxianji","version":"0.70"}}""",
            ),
        )
        runCatching {
            rpc(server, """{"jsonrpc":"2.0","method":"notifications/initialized"}""")
        }
        return init
    }

    /** tools/list 结果里抠出「名字：说明」。 */
    suspend fun listTools(server: McpServer): List<Pair<String, String>> {
        initialize(server)
        val raw = rpc(server, rpcBody(2, "tools/list", "{}"))
        val names = Regex("\"name\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").findAll(raw)
            .map { it.groupValues[1] }.toList()
        val descs = Regex("\"description\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").findAll(raw)
            .map { it.groupValues[1] }.toList()
        return names.mapIndexed { i, name -> name to descs.getOrElse(i) { "" } }
    }

    /** tools/call：arguments 是模型给的扁平 JSON 对象原文。 */
    suspend fun callTool(server: McpServer, tool: String, argumentsJson: String): String {
        initialize(server)
        val args = argumentsJson.trim().ifBlank { "{}" }
        val raw = rpc(
            server,
            rpcBody(3, "tools/call", """{"name":"$tool","arguments":$args}"""),
        )
        return raw.take(4000)
    }
}
