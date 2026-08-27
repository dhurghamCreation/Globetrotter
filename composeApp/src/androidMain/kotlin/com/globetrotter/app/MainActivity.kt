package com.globetrotter.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.globetrotter.app.db.DatabaseDriverFactory
import com.globetrotter.app.di.AppContainer
import com.globetrotter.app.platform.initAppContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Keep a process-wide app context so platform exports/clipboard can reach
        // system services (Downloads/MediaStore, ClipboardManager) from common code.
        initAppContext(applicationContext)
        val container = AppContainer(DatabaseDriverFactory(applicationContext))
        setContent {
            App(container)
        }
    }
}
