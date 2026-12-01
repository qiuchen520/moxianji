package dev.ink.moxianji

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** 机枢：模型接口配置。存在平台键值存储里。 */
class AppSettings(private val store: LayoutStore) {
    var apiBase by mutableStateOf(
        store.get("api.base") ?: "https://api.deepseek.com/v1/chat/completions",
    )
    var apiKey by mutableStateOf(store.get("api.key") ?: "")
    var model by mutableStateOf(store.get("api.model") ?: "deepseek-chat")
    var userName by mutableStateOf(store.get("user.name") ?: "我")
    var systemPrompt by mutableStateOf(
        store.get("chat.system") ?: "你是墨线机里的 AI 助手，说话温和、简洁，用中文。",
    )

    val ready: Boolean get() = apiBase.isNotBlank() && apiKey.isNotBlank() && model.isNotBlank()

    fun save() {
        store.put("api.base", apiBase)
        store.put("api.key", apiKey)
        store.put("api.model", model)
        store.put("user.name", userName)
        store.put("chat.system", systemPrompt)
    }
}
