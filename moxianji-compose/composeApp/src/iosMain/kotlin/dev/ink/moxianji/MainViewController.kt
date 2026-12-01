package dev.ink.moxianji

import androidx.compose.ui.window.ComposeUIViewController
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter

fun MainViewController() = ComposeUIViewController {
    val formatter = NSDateFormatter()
    formatter.dateFormat = "HH:mm"
    App(clockText = formatter.stringFromDate(NSDate()), store = DefaultsLayoutStore())
}
