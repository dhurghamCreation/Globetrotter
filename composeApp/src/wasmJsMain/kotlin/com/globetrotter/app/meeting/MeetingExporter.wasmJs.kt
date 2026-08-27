package com.globetrotter.app.meeting

import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Web build: no filesystem is available, so trigger a real browser download via a
 * temporary <a download> element pointing at the .ics as a data: URI. Kotlin/Wasm only
 * allows `js()` as the single-expression body of a package-level function, so the DOM
 * work lives in [triggerBrowserDownload].
 */

/** Creates a temporary anchor, clicks it (a browser download), and removes it. */
internal fun triggerBrowserDownload(href: String, fileName: String): Unit = js(
    """{ const b = document.createElement('a'); b.href = href; b.download = fileName; document.body.appendChild(b); b.click(); document.body.removeChild(b); }"""
)

@OptIn(ExperimentalEncodingApi::class)
actual fun saveMeetingIcs(fileName: String, content: String): String? = try {
    val base64 = Base64.encode(content.encodeToByteArray())
    triggerBrowserDownload("data:text/calendar;base64,$base64", fileName)
    fileName
} catch (t: Throwable) {
    null
}