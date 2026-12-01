package dev.ink.moxianji

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

actual fun platformTime(): String =
    SimpleDateFormat("HH:mm", Locale.CHINA).format(Date())
