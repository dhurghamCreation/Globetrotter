package com.globetrotter.app.clipboard

/**
 * Copies [text] to the platform's system clipboard so users can paste it anywhere
 * (email, Slack, chat, calendar). Returns true if the platform accepted the copy.
 */
expect fun copyToClipboard(text: String): Boolean