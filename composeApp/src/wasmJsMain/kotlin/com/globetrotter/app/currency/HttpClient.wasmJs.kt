package com.globetrotter.app.currency

import io.ktor.client.HttpClient
import io.ktor.client.engine.js.Js

actual fun createHttpClient(): HttpClient = HttpClient(Js) {
    applyGlobetrotterDefaults()
}
