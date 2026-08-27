package com.globetrotter.app.clipboard

/**
 * Web (Wasm) clipboard via the async `navigator.clipboard` API. Kotlin/Wasm only allows
 * `js()` as the single-expression body of package-level functions, so the JS is isolated
 * in the two helpers below. The browser API returns a Promise, so the write is
 * fire-and-forget (best effort). Requires a secure context (https or localhost);
 * otherwise it returns false and callers fall back to showing the text inline.
 */

/** True if the browser exposes a usable async clipboard API. */
internal fun clipboardIsSupported(): Boolean = js(
    """typeof navigator !== 'undefined' && !!navigator.clipboard && typeof navigator.clipboard.writeText === 'function'"""
)

/** Fires navigator.clipboard.writeText(text); the returned Promise is intentionally ignored. */
internal fun clipboardWrite(text: String): Unit = js("""navigator.clipboard.writeText(text)""")

actual fun copyToClipboard(text: String): Boolean = try {
    if (clipboardIsSupported()) {
        clipboardWrite(text)
        true
    } else {
        false
    }
} catch (t: Throwable) {
    false
}