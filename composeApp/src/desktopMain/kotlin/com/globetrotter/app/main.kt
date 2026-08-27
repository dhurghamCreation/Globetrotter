package com.globetrotter.app

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import com.globetrotter.app.db.DatabaseDriverFactory
import com.globetrotter.app.di.AppContainer

fun main() {
    // Built once for the process lifetime — Desktop has no activity recreation to worry about.
    val container = AppContainer(DatabaseDriverFactory())

    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "Globetrotter — Timezone & Currency Hub",
            state = WindowState(size = DpSize(900.dp, 700.dp)),
        ) {
            App(container)
        }
    }
}
