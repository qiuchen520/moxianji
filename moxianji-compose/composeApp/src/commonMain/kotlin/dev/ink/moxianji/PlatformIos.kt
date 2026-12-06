
// iOS 只保证编译：朗读先空实现。
actual fun speakText(text: String) = Unit

actual fun stopSpeaking() = Unit

actual fun ttsAvailable(): Boolean = false
