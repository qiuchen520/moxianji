package dev.ink.moxianji

import android.accessibilityservice.AccessibilityService
import android.util.Log
import android.view.accessibility.AccessibilityEvent

/**
 * 守护：被 AI 禁止的应用一出现在前台，就按 Home 键把它顶掉，并记一笔账。
 * 只监听「前台应用切换」这一种事件，不读屏幕内容、不模拟点击。
 */
class GuardAccessibilityService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val e = event ?: return
        if (e.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = e.packageName?.toString() ?: return
        if (pkg == packageName) return
        runCatching {
            val store = PrefsLayoutStore(this)
            val guard = GuardStore(store)
            val rule = guard.isBlocked(pkg) ?: return
            // 自己的启动器/系统桌面不能拦，否则回不去桌面会卡死
            if (pkg.contains("launcher") || pkg == "com.android.systemui") return
            performGlobalAction(GLOBAL_ACTION_HOME)
            guard.recordHit(rule.pkg, rule.label)
            postLocalNotification("别看了", "你答应过不打开${rule.label}。")
        }.onFailure { Log.w("Guard", "拦 $pkg 失败", it) }
    }

    override fun onInterrupt() = Unit
}
