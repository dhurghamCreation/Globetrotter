package com.globetrotter.app.platform

import android.content.Context

/**
 * Global holder for the Android application [Context]. Set once in [MainActivity]
 * before Compose starts, so non-UI `expect/actual` code (clipboard, file export)
 * can reach system services without threading a Context through commonMain.
 */
private var appContextRef: Context? = null

/** Records the application context — call from Application/Activity.onCreate. */
fun initAppContext(context: Context) {
    appContextRef = context.applicationContext
}

/** Returns the application context, or throws if [initAppContext] wasn't called. */
fun appContext(): Context =
    checkNotNull(appContextRef) { "App context not initialized — call initAppContext() in MainActivity" }