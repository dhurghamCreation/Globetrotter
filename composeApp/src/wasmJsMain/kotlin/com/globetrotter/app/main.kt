package com.globetrotter.app

import androidx.compose.ui.window.CanvasBasedWindow
import com.globetrotter.app.db.DatabaseDriverFactory
import com.globetrotter.app.di.AppContainer

fun main() {
    val container = AppContainer(DatabaseDriverFactory())
    CanvasBasedWindow(canvasElementId = "GlobetrotterCanvas") {
        App(container)
    }
}
