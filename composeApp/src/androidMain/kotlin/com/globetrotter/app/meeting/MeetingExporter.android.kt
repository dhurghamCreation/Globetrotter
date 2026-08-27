package com.globetrotter.app.meeting

import android.content.ContentValues
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.globetrotter.app.platform.appContext
import java.io.File

/**
 * Saves the .ics to the user's public Downloads folder:
 *  - Android 10+ (API 29): MediaStore.Downloads — no permission required and the file
 *    is visible in the Files/Downloads app immediately.
 *  - Older Android: the shared external Downloads directory (needs the legacy
 *    WRITE_EXTERNAL_STORAGE permission, declared in the manifest for API ≤ 28).
 * Returns a human-friendly description on success, or null if writing failed (callers
 * then fall back to copying the .ics to the clipboard).
 */
actual fun saveMeetingIcs(fileName: String, content: String): String? = try {
    if (Build.VERSION.SDK_INT >= 29) {
        val resolver = appContext().contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, "text/calendar")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: return null
        val out = resolver.openOutputStream(uri) ?: return null
        out.use { it.write(content.toByteArray(Charsets.UTF_8)) }
        "Downloads/$fileName"
    } else {
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "Globetrotter",
        )
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, fileName)
        file.writeText(content, Charsets.UTF_8)
        file.absolutePath
    }
} catch (t: Throwable) {
    null
}