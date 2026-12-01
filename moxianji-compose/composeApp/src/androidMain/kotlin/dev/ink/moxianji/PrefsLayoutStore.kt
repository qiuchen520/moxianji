package dev.ink.moxianji

import android.content.Context

/** 首页布局存在 SharedPreferences 里，重启还在原处。 */
class PrefsLayoutStore(context: Context) : LayoutStore {
    private val prefs = context.getSharedPreferences("moxianji", Context.MODE_PRIVATE)

    override fun load(): String? = prefs.getString("desktop", null)

    override fun save(value: String) {
        prefs.edit().putString("desktop", value).apply()
    }
}
