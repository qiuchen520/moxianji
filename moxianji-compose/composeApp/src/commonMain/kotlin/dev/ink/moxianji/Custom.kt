package dev.ink.moxianji

import androidx.compose.runtime.mutableStateListOf

/** 小墨造出来的组件。 */
data class CustomWidget(
    val id: String,
    val name: String,
    val kind: String, // note / quote
    val text: String,
)

/** 小墨造出来的 HTML 应用。 */
data class HtmlApp(val id: String, val name: String, val html: String)

/** 小墨造出来的东西存在这里（本地键值存储）。 */
class CustomStore(private val store: LayoutStore) {
    val widgets = mutableStateListOf<CustomWidget>()
    val apps = mutableStateListOf<HtmlApp>()

    init {
        load()
        customLookup = { appId ->
            when {
                appId.startsWith("custom.") -> widgets.firstOrNull { "custom.${it.id}" == appId }
                    ?.let { AppInfo(appId, it.name, iconForWidget(it.kind), Ink, isWidget = true) }

                appId.startsWith("html.") -> apps.firstOrNull { "html.${it.id}" == appId }
                    ?.let { AppInfo(appId, it.name, iconForApp(), Ink) }

                else -> null
            }
        }
    }

    private fun escape(text: String): String =
        text.replace("\\", "\\\\").replace("\n", "\\n").replace("|", "／")

    private fun unescape(text: String): String {
        val out = StringBuilder()
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '\\' && i + 1 < text.length) {
                when (text[i + 1]) {
                    'n' -> out.append('\n')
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

    private fun load() {
        store.get("custom.widgets")?.lineSequence()?.filter { it.isNotBlank() }?.forEach { line ->
            val f = line.split("|")
            if (f.size >= 4) widgets.add(CustomWidget(f[0], unescape(f[1]), f[2], unescape(f.drop(3).joinToString("|"))))
        }
        store.get("custom.apps")?.lineSequence()?.filter { it.isNotBlank() }?.forEach { line ->
            val f = line.split("|", limit = 3)
            if (f.size == 3) apps.add(HtmlApp(f[0], unescape(f[1]), unescape(f[2])))
        }
    }

    private fun persist() {
        store.put(
            "custom.widgets",
            widgets.joinToString("\n") {
                listOf(it.id, escape(it.name), it.kind, escape(it.text)).joinToString("|")
            },
        )
        store.put(
            "custom.apps",
            apps.joinToString("\n") {
                listOf(it.id, escape(it.name), escape(it.html)).joinToString("|")
            },
        )
    }

    fun addWidget(name: String, kind: String, text: String): CustomWidget {
        val widget = CustomWidget("w${widgets.size + 1}_${name.hashCode().toString().takeLast(4)}", name, kind, text)
        widgets.add(widget)
        persist()
        return widget
    }

    fun addApp(name: String, html: String): HtmlApp {
        val app = HtmlApp("a${apps.size + 1}_${name.hashCode().toString().takeLast(4)}", name, html)
        apps.add(app)
        persist()
        return app
    }

    fun removeApp(id: String) {
        apps.removeAll { it.id == id }
        persist()
    }

    fun removeWidget(id: String) {
        widgets.removeAll { it.id == id }
        persist()
    }
}

/** appInfo 的动态查找（小墨造出来的组件/应用）。 */
var customLookup: ((String) -> AppInfo?)? = null

/** 从模型的回复里抠出小墨造的东西。 */
data class Created(
    /** 去掉代码块后的正文（聊天里只显示这个）。 */
    val text: String = "",
    val widgets: List<CustomWidget> = emptyList(),
    val apps: List<HtmlApp> = emptyList(),
)

fun createFromReply(reply: String, store: CustomStore): Created {
    var text = reply
    val widgets = mutableListOf<CustomWidget>()
    val apps = mutableListOf<HtmlApp>()

    // ```widget { "name": "...", "kind": "note|quote", "text": "..." } ```
    val widgetRegex = Regex("```widget([\\s\\S]*?)```")
    widgetRegex.findAll(text).forEach { match ->
        val body = match.groupValues[1].trim()
        val name = field(body, "name") ?: "小墨组件"
        val kind = field(body, "kind") ?: "note"
        val content = field(body, "text") ?: body
        widgets.add(store.addWidget(name, kind, content))
    }
    text = widgetRegex.replace(text, "")

    // ```html ... ```
    val htmlRegex = Regex("```html([\\s\\S]*?)```")
    htmlRegex.findAll(text).forEach { match ->
        val body = match.groupValues[1].trim()
        val name = field(body.substringBefore("<body"), "name") ?: "小墨应用"
        apps.add(store.addApp(name, body))
    }
    text = htmlRegex.replace(text, "小墨已经把「${
        (widgets.map { it.name } + apps.map { it.name }).joinToString("、").ifBlank { "东西" }
    }」加到桌面了。")

    return Created(text.trim(), widgets, apps)
}

/** 极简 JSON 取字段（够用就行）。 */
private fun field(json: String, key: String): String? {
    val pattern = Regex("\"$key\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"")
    val value = pattern.find(json)?.groupValues?.get(1) ?: return null
    return value.replace("\\n", "\n").replace("\\\"", "\"").replace("\\\\", "\\")
}
