package dev.ink.moxianji

import platform.Foundation.NSUserDefaults

/** iOS 上没接后端存储时，用 NSUserDefaults 存首页布局。 */
class DefaultsLayoutStore : LayoutStore {
    private val defaults = NSUserDefaults.standardUserDefaults

    override fun load(): String? = defaults.stringForKey("desktop")

    override fun save(value: String) {
        defaults.setObject(value, forKey = "desktop")
    }
}
