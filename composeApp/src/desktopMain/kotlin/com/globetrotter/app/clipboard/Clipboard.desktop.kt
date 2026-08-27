package com.globetrotter.app.clipboard

import java.awt.Toolkit
import java.awt.datatransfer.StringSelection

/** Desktop (JVM) clipboard via AWT — no AWT window needed, works headless too when available. */
actual fun copyToClipboard(text: String): Boolean = try {
    val selection = StringSelection(text)
    Toolkit.getDefaultToolkit().systemClipboard.setContents(selection, null)
    true
} catch (t: Throwable) {
    false
}