package dev.ink.moxianji

/** 首页布局存哪儿由平台决定：Android 用 SharedPreferences，iOS 用 NSUserDefaults。 */
interface LayoutStore {
    fun load(): String?
    fun save(value: String)
}

/** 空实现：iOS 播放器等还没接存储时用。 */
object MemoryLayoutStore : LayoutStore {
    private var raw: String? = null
    override fun load(): String? = raw
    override fun save(value: String) {
        raw = value
    }
}
