package com.globetrotter.app.expense

import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/** Triggers a browser download of the CSV via a temporary <a download> data: URI. */
internal fun triggerCsvDownload(href: String, fileName: String): Unit = js(
    """{ const b = document.createElement('a'); b.href = href; b.download = fileName; document.body.appendChild(b); b.click(); document.body.removeChild(b); }"""
)

@OptIn(ExperimentalEncodingApi::class)
actual fun saveTripCsv(fileName: String, content: String): String? = try {
    val base64 = Base64.encode(content.encodeToByteArray())
    triggerCsvDownload("data:text/csv;base64,$base64", fileName)
    fileName
} catch (t: Throwable) {
    null
}