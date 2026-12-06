package dev.ink.moxianji

/** 平台键值存储：Android 用 SharedPreferences，iOS 用 NSUserDefaults。 */
interface LayoutStore {
    fun get(key: String): String?
    fun put(key: String, value: String)

    /** 所有已存的键：备份/换机迁移要用。 */
    fun keys(): Set<String>
}

/** 内存版：给测试和没接存储的平台用。 */
object MemoryLayoutStore : LayoutStore {
    private val values = mutableMapOf<String, String>()
    override fun get(key: String): String? = values[key]
    override fun put(key: String, value: String) {
        values[key] = value
    }

    override fun keys(): Set<String> = values.keys.toSet()
}
