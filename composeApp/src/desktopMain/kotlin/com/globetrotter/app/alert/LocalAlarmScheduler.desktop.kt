package com.globetrotter.app.alert

import java.awt.Color
import java.awt.Image
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.image.BufferedImage
import java.util.Timer
import java.util.TimerTask

/**
 * Delivers city-hour reminders as OS notifications while the app runs. A hidden system-tray
 * icon exposes the [TrayIcon.displayMessage] channel; a [java.util.Timer] fires each alert
 * at its absolute instant and re-arms daily alerts onto the next day.
 */
actual class LocalAlarmScheduler {

    private val notifier = DesktopNotifier

    actual fun schedule(request: AlarmRequest) {
        cancel(request.alertId)
        val taskId = request.alertId
        val timer = Timer("globetrotter-alert-$taskId", true)
        val delay = (request.triggerEpochMillis - System.currentTimeMillis()).coerceAtLeast(0L)
        timer.schedule(
            object : TimerTask() {
                override fun run() {
                    notifier.show(
                        title = request.title,
                        message = request.message,
                    )
                    if (request.repeatDaily) {
                        timer.schedule(this, DAY_MILLIS)
                    }
                }
            },
            delay,
        )
        timers[taskId] = timer
    }

    actual fun cancel(alertId: String) {
        timers.remove(alertId)?.cancel()
    }

    actual fun cancelAll() {
        timers.keys.toList().forEach { timers.remove(it)?.cancel() }
    }

    private companion object {
        val timers = java.util.concurrent.ConcurrentHashMap<String, Timer>()
    }
}

/**
 * Singleton that owns one hidden [TrayIcon]. Created on first use (so a headless JVM or a
 * platform without a tray doesn't crash — we just no-op).
 */
internal object DesktopNotifier {
    private var tray: TrayIcon? = null

    private fun ensure(): TrayIcon? {
        tray?.let { return it }
        if (!SystemTray.isSupported()) return null
        return try {
            val icon = ImageCarrier.makeIcon()
            val t = TrayIcon(icon, "Globetrotter")
            t.isImageAutoSize = true
            SystemTray.getSystemTray().add(t)
            tray = t
            t
        } catch (t: Throwable) {
            null
        }
    }

    fun show(title: String, message: String) {
        ensure()?.displayMessage(title, message, TrayIcon.MessageType.INFO)
    }
}

private object ImageCarrier {
    fun makeIcon(): Image {
        val image = BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB)
        val g = image.createGraphics()
        g.color = Color(0xFF3D4FB8.toInt())
        g.fillRoundRect(0, 0, 16, 16, 4, 4)
        g.dispose()
        return javax.swing.ImageIcon(image).image
    }
}

private val DAY_MILLIS: Long = 24L * 60L * 60L * 1000L