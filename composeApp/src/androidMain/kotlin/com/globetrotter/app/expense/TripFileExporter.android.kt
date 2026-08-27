package com.globetrotter.app.expense

import android.content.ContentValues
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.globetrotter.app.platform.appContext
import java.io.File

/** Saves the CSV to the public Downloads folder via MediaStore (Android 10+) or the legacy path. */
actual fun saveTripCsv(fileName: String, content: String): String? = try {
    if (Build.VERSION.SDK_INT >= 29) {
        val resolver = appContext().contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, "text/csv")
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