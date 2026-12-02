package dev.ink.moxianji

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** 小墨造的 HTML 应用：安卓用 WebView，iOS 先给占位。 */
@Composable
expect fun HtmlViewer(html: String, modifier: Modifier)

/** 真的退出 App（用户连划两次返回时）。 */
expect fun closeApp()

/** 复制文本到系统剪贴板。 */
expect fun copyToClipboard(text: String)

/** 读取剪贴板文本（导入角色卡用）。 */
expect fun clipboardText(): String

/** 本地时间 HH:mm；ts<=0 返回空串。 */
expect fun fmtClock(ts: Long): String

/** 聊天里的日期分隔：「今天」「昨天」「M月d日」；ts<=0 返回空串。 */
expect fun fmtDay(ts: Long): String
