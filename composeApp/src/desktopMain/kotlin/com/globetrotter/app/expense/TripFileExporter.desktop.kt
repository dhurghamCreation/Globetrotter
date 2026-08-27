package com.globetrotter.app.expense

import java.io.File

/** Saves the CSV to the user's Downloads folder (or their home dir if Downloads is missing). */
actual fun saveTripCsv(fileName: String, content: String): String? = try {
    val home = File(System.getProperty("user.home"))
    val dir = File(home, "Downloads").takeIf { it.isDirectory } ?: home
    dir.mkdirs()
    val file = File(dir, fileName)
    file.writeText(content, Charsets.UTF_8)
    file.absolutePath
} catch (t: Throwable) {
    null
}