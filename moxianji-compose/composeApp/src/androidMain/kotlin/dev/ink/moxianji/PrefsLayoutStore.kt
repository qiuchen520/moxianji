package dev.ink.moxianji

import android.content.Context

/** 首页布局和设置都存 SharedPreferences。 */
class PrefsLayoutStore(context: Context) : LayoutStore {
    private val prefs = context.getSharedPreferences("moxianji", Context.MODE_PRIVATE)

    override fun get(key: String): String? = prefs.getString(key, null)

    override fun put(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    override fun keys(): Set<String> = prefs.all.keys.toSet()
}
