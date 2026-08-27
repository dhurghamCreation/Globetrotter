package com.globetrotter.app.clipboard

import android.content.ClipboardManager
import android.content.Context
import com.globetrotter.app.platform.appContext

/** Android clipboard via the system ClipboardManager (no permission needed to *set* text). */
actual fun copyToClipboard(text: String): Boolean = try {
    val clipboard = appContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("globetrotter", text))
    true
} catch (t: Throwable) {
    false
}