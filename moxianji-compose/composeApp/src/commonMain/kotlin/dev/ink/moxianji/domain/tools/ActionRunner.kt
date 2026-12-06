package dev.ink.moxianji.domain.tools

import dev.ink.moxianji.GuardStore
import dev.ink.moxianji.McpStore
import dev.ink.moxianji.SkillStore
import dev.ink.moxianji.platformPermissions
import dev.ink.moxianji.postLocalNotification
import dev.ink.moxianji.requestPlatformPermission
import dev.ink.moxianji.resolveApp

/** 模型在回复里写一条 ```` ```tool {"name":"…"} ```` 就等于调用一次本机工具。 */
data class ToolAction(val name: String, val args: Map<String, String>, val raw: String)

object ToolFences {
    private val FENCE = Regex("```(?:tool|action)[ \\t]*\\r?\\n?([\\s\\S]*?)```", RegexOption.IGNORE_CASE)

    /** 把工具围栏从正文里摘掉，返回（清理后的正文，调用列表）。 */
    fun extract(text: String): Pair<String, List<ToolAction>> {
        val actions = mutableListOf<ToolAction>()
        val clean = FENCE.replace(text) { match ->
            val body = match.groupValues[1].trim()
            val args = FlatJson.parseObject(body)
            val name = args["name"].orEmpty().trim()
            if (name.isBlank()) {
                ""
            } else {
                actions.add(ToolAction(name, args - "name", match.value))
                ""
            }
        }
        return clean.trim() to actions
    }
}

/**
 * 本机工具执行器。工具不多、都是同步的，直接 when 分发。
 * 返回一句话结果，会作为「（已调用工具：…）」拼回气泡里给用户看。
 */
object ActionRunner {

    private val PERMISSION_IDS = listOf("notifications", "accessibility", "overlay", "usage", "battery")

    /** 写给模型的工具清单（拼进系统提示）。 */
    fun hint(): String = """
        你还能调用本机工具：在回复里写一个代码块，语言标 tool，里面是一行 JSON：
        ```tool {"name":"工具名","参数":"值"}
        ```
        可用工具：
        - permission_status：查看通知/无障碍/悬浮窗/使用情况/电池白名单哪些没授权
        - permission_request：参数 id（notifications/accessibility/overlay/usage/battery），弹出或跳到授权页
        - guard_add：参数 app（用户说的应用名，如「小红书」），禁止这个应用；需要无障碍权限
        - guard_remove：参数 app，解除禁止
        - guard_status：看现在禁了哪些、违规几次
        - notify：参数 title、text，给用户发一条本地通知
        - list_skills：列出用户装了哪些技能（只给名字和用途）
        - read_skill：参数 name，读取某份技能的完整内容
        - mcp_tools：参数 server，列出某台 MCP 服务器的工具
        - mcp_call：参数 server、tool、args（JSON 对象字符串），调用 MCP 工具
        内置「小红书」MCP（用户本机跑着 xiaohongshu-mcp 时可用）：真实工具名是
        check-login / search / list-feeds / get-feed-detail / publish / post-comment /
        reply-comment / like-feed / favorite-feed / user-profile / login / get-qrcode；
        先用 check-login 确认登录，没登录就调 login 或 get-qrcode 让用户扫码。
        规则：做不到的事先调 permission_status 差什么权限，再调 permission_request 把授权页弹出来，
        然后告诉用户「去点上允许，点完我就能替你办」。调用工具时不要给用户看 JSON 源码。
    """.trimIndent()

    suspend fun run(action: ToolAction, guard: GuardStore, skills: SkillStore, mcp: McpStore): String = when (action.name) {
        "permission_status" -> {
            val list = platformPermissions()
            if (list.isEmpty()) {
                "这台设备上拿不到权限信息（iOS 暂不支持）。"
            } else {
                list.joinToString("\n") { "${it.label}：${if (it.granted) "已授权" else "没授权"}" }
            }
        }

        "permission_request" -> {
            val id = action.args["id"].orEmpty().trim()
            when {
                id !in PERMISSION_IDS -> "没有叫「$id」的权限。可用：${PERMISSION_IDS.joinToString("/")}"
                platformPermissions().firstOrNull { it.id == id }?.granted == true -> "「$id」已经授权过了，不用再申请。"
                else -> {
                    requestPlatformPermission(id)
                    "已经打开「$id」的授权入口，等用户同意；之后可以用 permission_status 复查。"
                }
            }
        }

        "guard_add" -> {
            val query = action.args["app"].orEmpty().trim()
            if (query.isBlank()) {
                "guard_add 要带上 app，比如「小红书」。"
            } else {
                val found = resolveApp(query)
                if (found == null) {
                    "手机里没找到叫「$query」的应用。"
                } else {
                    guard.addRule(found.first, found.second)
                    val accessibility = platformPermissions().firstOrNull { it.id == "accessibility" }?.granted == true
                    if (accessibility) {
                        "已经禁止「${found.second}」：它一出现就会被踢回桌面，违规会记账。"
                    } else {
                        "规则记下了，但还没有无障碍权限，现在还拦不住。调 permission_request 要 accessibility。"
                    }
                }
            }
        }

        "guard_remove" -> {
            val query = action.args["app"].orEmpty().trim()
            val rule = guard.rules().firstOrNull { it.label.contains(query) || it.pkg.contains(query) }
            if (rule == null) "没找到要解除的应用「$query」。" else {
                guard.removeRule(rule.pkg)
                "已经解除对「${rule.label}」的禁止。"
            }
        }

        "guard_status" -> {
            val rules = guard.rules()
            val hits = guard.hits()
            buildString {
                append("现在禁止：")
                append(if (rules.isEmpty()) "无" else rules.joinToString("、") { it.label })
                append("；累计违规 ${hits.size} 次")
                val last = hits.lastOrNull()
                if (last != null) append("，最近一次是「${last.label}」")
            }
        }

        "list_skills" -> {
            val list = skills.all()
            if (list.isEmpty()) "用户还没装技能。" else list.joinToString("\n") {
                "- ${it.name}：${it.description.ifBlank { "（无说明）" }}${if (it.enabled) "" else "（未启用）"}"
            }
        }

        "read_skill" -> {
            val name = action.args["name"].orEmpty().trim()
            val skill = skills.all().firstOrNull { it.name == name || it.name.contains(name) }
            if (skill == null) "没找到技能「$name」，先用 list_skills 看看有哪些。" else "【${skill.name}】\n${skill.body}"
        }

        "mcp_tools" -> {
            val name = action.args["server"].orEmpty().trim()
            val server = mcp.all().firstOrNull { it.name == name } ?: mcp.enabled().firstOrNull()
            if (server == null) "还没配 MCP 服务器。" else runCatching {
                McpClient.listTools(server).joinToString("\n") { "- ${it.first}：${it.second}" }
            }.getOrElse { "连不上 ${server.name}：${it.message}" }
        }

        "mcp_call" -> {
            val name = action.args["server"].orEmpty().trim()
            val tool = action.args["tool"].orEmpty().trim()
            val args = action.args["args"].orEmpty().ifBlank { "{}" }
            val server = mcp.all().firstOrNull { it.name == name } ?: mcp.enabled().firstOrNull()
            when {
                server == null -> "还没配 MCP 服务器。"
                tool.isBlank() -> "mcp_call 要带 tool 参数。"
                else -> runCatching { McpClient.callTool(server, tool, args) }
                    .getOrElse { "调用 ${server.name}/$tool 失败：${it.message}" }
            }
        }

        "notify" -> {
            val title = action.args["title"].orEmpty().ifBlank { "墨线机" }
            val text = action.args["text"].orEmpty().ifBlank { "他找你有事。" }
            postLocalNotification(title, text)
            "通知已经发出去了。"
        }

        else -> "没有叫「${action.name}」的工具。"
    }
}
