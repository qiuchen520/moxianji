package dev.ink.moxianji

import platform.Foundation.NSUserDefaults

/** iOS 上存首页布局和设置。 */
class DefaultsLayoutStore : LayoutStore {
    private val defaults = NSUserDefaults.standardUserDefaults

    override fun get(key: String): String? = defaults.stringForKey(key)

    override fun put(key: String, value: String) {
        defaults.setObject(value, forKey = key)
    }

    override fun keys(): Set<String> =
        defaults.dictionaryRepresentation().keys.mapNotNull { it as? String }.toSet()
}
