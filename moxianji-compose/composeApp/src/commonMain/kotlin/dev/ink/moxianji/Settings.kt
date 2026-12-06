package dev.ink.moxianji

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** 内核设置：模型接口 + 主题。存在平台键值存储里。 */
class AppSettings(private val store: LayoutStore) {
    // API
    var apiBase by mutableStateOf(
        store.get("api.base") ?: "https://api.deepseek.com/v1/chat/completions",
    )
    var apiKey by mutableStateOf(store.get("api.key") ?: "")
    var model by mutableStateOf(store.get("api.model") ?: "deepseek-chat")
    var userName by mutableStateOf(store.get("user.name") ?: "我")
    /** 上次从接口拉到的模型列表（逗号分隔），聊天里切模型直接用。 */
    var models by mutableStateOf(store.get("api.models") ?: "")
    var systemPrompt by mutableStateOf(
        store.get("chat.system") ?: "你是墨线机里的 AI 助手，说话温和、简洁，用中文。",
    )

    // 主题
    var background by mutableStateOf(store.get("theme.bg") ?: "white")
    var iconStyle by mutableStateOf(store.get("theme.icons") ?: "line")
    var fontScale by mutableStateOf(store.get("theme.font")?.toFloatOrNull() ?: 1f)
    /** 桌面/全局背景图（上传的图片路径，空 = 用主题底色）。 */
    var wallpaperImage by mutableStateOf(store.get("theme.wallpaper") ?: "")
    /** 应用图标圆角（dp）。 */
    var iconCorner by mutableStateOf(store.get("theme.iconCorner")?.toIntOrNull() ?: 17)
    /** 聊天气泡圆角（dp）。 */
    var bubbleRadius by mutableStateOf(store.get("theme.bubbleRadius")?.toIntOrNull() ?: 18)

    // 后台保活（安卓前台服务；开机自启由系统广播拉起）
    var keepAlive by mutableStateOf(store.get("keep.alive") == "1")

    // 扮演（RP）：线下见面 / 线上聊天 + 场景设定 + 连发模式
    var rpScene by mutableStateOf(store.get("rp.scene") ?: "offline")
    var rpSetting by mutableStateOf(store.get("rp.setting") ?: "")
    var rpMulti by mutableStateOf(store.get("rp.multi") == "1")

    // 聊天开关
    var deepThink by mutableStateOf(store.get("chat.think") == "1")
    var webSearch by mutableStateOf(store.get("chat.search") == "1")
    var bubbleCount by mutableStateOf(store.get("chat.bubbles")?.toIntOrNull() ?: 3)
    var bubbleDelay by mutableStateOf(store.get("chat.delay")?.toIntOrNull() ?: 420)
    /** 会话没起过名字时，首轮回复后让模型起个 ≤10 字标题。 */
    var autoTitle by mutableStateOf(store.get("chat.autotitle") != "0")

    val ready: Boolean get() = apiBase.isNotBlank() && apiKey.isNotBlank() && model.isNotBlank()

    fun saveApi() {
        store.put("api.base", apiBase)
        store.put("api.key", apiKey)
        store.put("api.model", model)
        store.put("api.models", models)
        store.put("user.name", userName)
        store.put("chat.system", systemPrompt)
    }

    fun saveRp() {
        store.put("rp.scene", rpScene)
        store.put("rp.setting", rpSetting)
        store.put("rp.multi", if (rpMulti) "1" else "0")
    }

    fun saveKeepAlive() {
        store.put("keep.alive", if (keepAlive) "1" else "0")
    }

    fun saveChatFlags() {
        store.put("chat.think", if (deepThink) "1" else "0")
        store.put("chat.search", if (webSearch) "1" else "0")
        store.put("chat.bubbles", bubbleCount.toString())
        store.put("chat.delay", bubbleDelay.toString())
        store.put("chat.autotitle", if (autoTitle) "1" else "0")
    }

    fun saveTheme() {
        store.put("theme.bg", background)
        store.put("theme.icons", iconStyle)
        store.put("theme.font", fontScale.toString())
        store.put("theme.wallpaper", wallpaperImage)
        store.put("theme.iconCorner", iconCorner.toString())
        store.put("theme.bubbleRadius", bubbleRadius.toString())
    }
}
