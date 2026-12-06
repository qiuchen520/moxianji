
// ---- 朗读 ----

private var ttsEngine: android.speech.tts.TextToSpeech? = null
private var ttsReady = false
private var pendingSpeech: String? = null

private fun speakNow(text: String) {
    val engine = ttsEngine ?: return
    if (!ttsReady) {
        pendingSpeech = text
        return
    }
    engine.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "mox-${nowMillis()}")
}

actual fun speakText(text: String) {
    val ctx = currentActivity ?: return
    if (text.isBlank()) return
    val engine = ttsEngine
    if (engine == null) {
        pendingSpeech = text
        ttsEngine = android.speech.tts.TextToSpeech(ctx) { status ->
            ttsReady = status == android.speech.tts.TextToSpeech.SUCCESS
            if (ttsReady) {
                ttsEngine?.language = java.util.Locale.CHINA
                pendingSpeech?.let { speakNow(it) }
                pendingSpeech = null
            }
        }
        return
    }
    speakNow(text)
}

actual fun stopSpeaking() {
    runCatching { ttsEngine?.stop() }
    pendingSpeech = null
}

actual fun ttsAvailable(): Boolean = true
