package com.globetrotter.app.meeting

import java.io.File

/**
 * Writes the .ics content to the user's Downloads folder (falling back to the home
 * directory if it doesn't exist) — a professional, findable location instead of a
 * hidden app subfolder.
 */
actual fun saveMeetingIcs(fileName: String, content: String): String? = try {
    val home = File(System.getProperty("user.home"))
    val dir = File(home, "Downloads").takeIf { it.isDirectory } ?: home
    dir.mkdirs()
    val file = File(dir, fileName)
    file.writeText(content, Charsets.UTF_8)
    file.absolutePath
} catch (t: Throwable) {
    null
}