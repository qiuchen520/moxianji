package dev.ink.moxianji.domain.tools

import dev.ink.moxianji.HttpResult
import dev.ink.moxianji.McpServer
import dev.ink.moxianji.httpRequest

/**
 * MCP 客户端：JSON-RPC 2.0 over HTTP。
 * - 记住 initialize 返回的 Mcp-Session-Id，后续请求自动带上；
 * - 服务器用 SSE（text/event-stream）回包时，从 data: 帧里取 JSON；
 * - 每条请求带 MCP-Protocol-Version。
 * shortcut: 不做 OAuth（只支持静态 Bearer/自定义头）与 server→client 通知流。
 */
object McpClient {

    private const val PROTOCOL = "2025-03-26"

    private fun headersOf(server: McpServer, session: String?): Map<String, String> = buildMap {
        put("Content-Type", "application/json")
        put("Accept", "application/json, text/event-stream")
        put("MCP-Protocol-Version", PROTOCOL)
        if (!session.isNullOrBlank()) put("Mcp-Session-Id", session)
        server.headers.lineSequence().forEach { line ->
            val idx = line.indexOf(':')
            if (idx > 0) put(line.substring(0, idx).trim(), line.substring(idx + 1).trim())
        }
    }

    /** SSE 帧 → 最后一个 data: 的 JSON 正文。 */
    private fun extractPayload(result: HttpResult): String {
        val body = result.body
        val isSse = result.headers["content-type"]?.contains("text/event-stream") == true ||
            body.trimStart().startsWith("event:") || body.trimStart().startsWith("data:")
        if (!isSse) return body
        val dataLines = body.lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("data:") }
            .map { it.removePrefix("data:").trim() }
            .filter { it.isNotEmpty() && it != "[DONE]" }
            .toList()
        return dataLines.lastOrNull() ?: body
    }

    private suspend fun send(server: McpServer, session: String?, body: String): Pair<String?, String> {
        val result = httpRequest("POST", server.url, headersOf(server, session), body)
        val newSession = result.headers["mcp-session-id"] ?: session
        if (result.code !in 200..299) {
            error("HTTP ${result.code}：${extractPayload(result).take(300)}")
        }
        return newSession to extractPayload(result)
    }

    private fun rpcBody(id: Int, method: String, params: String): String =
        """{"jsonrpc":"2.0","id":$id,"method":"$method","params":$params}"""

    /** 握手：initialize（拿 session）→ notifications/initialized。 */
    suspend fun initialize(server: McpServer): String? {
        val (session, init) = send(
            server,
            null,
            rpcBody(
                1, "initialize",
                """{"protocolVersion":"$PROTOCOL","capabilities":{},"clientInfo":{"name":"moxianji","version":"0.71"}}""",
            ),
        )
        runCatching {
            send(server, session, """{"jsonrpc":"2.0","method":"notifications/initialized"}""")
        }
        return session
    }

    /** tools/list：返回（工具名, 说明）。 */
    suspend fun listTools(server: McpServer): List<Pair<String, String>> {
        val session = initialize(server)
        val (_, raw) = send(server, session, rpcBody(2, "tools/list", "{}"))
        val names = Regex("\"name\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").findAll(raw)
            .map { it.groupValues[1] }.toList()
        val descs = Regex("\"description\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").findAll(raw)
            .map { it.groupValues[1] }.toList()
        return names.mapIndexed { i, name -> name to descs.getOrElse(i) { "" } }
    }

    /** tools/call：arguments 是模型给的扁平 JSON 对象原文。 */
    suspend fun callTool(server: McpServer, tool: String, argumentsJson: String): String {
        val session = initialize(server)
        val args = argumentsJson.trim().ifBlank { "{}" }
        val (_, raw) = send(
            server,
            session,
            rpcBody(3, "tools/call", """{"name":"$tool","arguments":$args}"""),
        )
        return raw.take(4000)
    }
}
