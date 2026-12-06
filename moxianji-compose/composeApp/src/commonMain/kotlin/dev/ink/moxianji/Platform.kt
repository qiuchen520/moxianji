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

/** 把文本交给系统分享面板（安卓 ACTION_SEND；iOS 先复制到剪贴板）。 */
expect fun shareText(text: String)

/** 本地时间 HH:mm；ts<=0 返回空串。 */
expect fun fmtClock(ts: Long): String

/** 聊天里的日期分隔：「今天」「昨天」「M月d日」；ts<=0 返回空串。 */
expect fun fmtDay(ts: Long): String

/** 系统图片选择器：返回一个「打开选择器」的动作。iOS 暂不接。 */
@Composable
expect fun rememberImagePicker(onPicked: (ByteArray) -> Unit): () -> Unit

/** 把图片字节存进应用私有目录，返回文件路径；失败返回空串。 */
expect fun saveImageBytes(bytes: ByteArray): String

/** 显示本地图片；iOS 先给灰块占位。 */
@Composable
expect fun LocalImage(path: String, modifier: Modifier)

/** 后台保活：安卓用前台服务常驻，iOS 暂不支持。 */
expect fun keepAliveSupported(): Boolean

/** 开/关后台保活（安卓会起/停前台服务）。 */
expect fun setKeepAliveEnabled(enabled: Boolean)

/** 请系统把本应用放进电池优化白名单（安卓弹系统确认）。 */
expect fun requestBatteryWhitelist()

/** 打开本应用在系统里的设置页（各家 ROM 的自启动开关都在里面）。 */
expect fun openAppSettings()

/** 系统返回键/返回手势：安卓交给 BackHandler，iOS 不处理。 */
@Composable
expect fun SystemBackHandler(enabled: Boolean, onBack: () -> Unit)

/** 系统文件选择器：返回字节 + 文件名（导入酒馆角色卡/世界书用）。iOS 先 No-op。 */
@Composable
expect fun rememberFilePicker(onPicked: (ByteArray, String) -> Unit): () -> Unit

/** 一项「AI 能不能替你做」的权限状态。 */
data class MoxPermission(
    val id: String,
    val label: String,
    val granted: Boolean,
    val how: String,
)

/** 当前设备上相关权限的清单；iOS 返回空表（这轮只做安卓）。 */
expect fun platformPermissions(): List<MoxPermission>

/** 跳到/弹出某个权限的授权入口（id 来自 [platformPermissions]）。 */
expect fun requestPlatformPermission(id: String)

/** 发一条本地通知（守护提醒、AI 主动找用户）。 */
expect fun postLocalNotification(title: String, text: String)

/** 守护（禁应用 + 抓违规）是否可用：安卓无障碍；iOS 无。 */
expect fun guardSupported(): Boolean

/** 按名字找一个已安装应用（「小红书」→ 包名 + 显示名）。iOS 返回 null。 */
expect fun resolveApp(query: String): Pair<String, String>?

/** 朗读一段文字（安卓系统 TTS；iOS 先空实现）。 */
expect fun speakText(text: String)

/** 停止朗读。 */
expect fun stopSpeaking()

/** 这台设备有没有可用的朗读引擎。 */
expect fun ttsAvailable(): Boolean

/** 用系统浏览器打开一个链接（赞赏/官网/卡密核销页）。 */
expect fun openUrl(url: String)
