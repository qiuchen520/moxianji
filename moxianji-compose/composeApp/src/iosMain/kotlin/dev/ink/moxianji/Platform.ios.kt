package dev.ink.moxianji

import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter

actual fun platformTime(): String {
    val formatter = NSDateFormatter()
    formatter.dateFormat = "HH:mm"
    return formatter.stringFromDate(NSDate())
}
