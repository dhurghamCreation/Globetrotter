package com.globetrotter.app.alert

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.globetrotter.app.db.GlobetrotterDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** Persists city-time reminders to SQLDelight so they survive restarts. */
class AlertRepository(private val db: GlobetrotterDatabase) {

    fun observeAlerts(): Flow<List<Alert>> =
        db.globetrotterQueries.selectAllAlerts()
            .asFlow()
            .mapToList(Dispatchers.Default)
            .map { rows ->
                rows.map {
                    Alert(
                        id = it.id,
                        cityId = it.cityId,
                        cityName = it.cityName,
                        zoneId = it.zoneId,
                        targetHour = it.targetHour.toInt(),
                        repeatDaily = it.repeatDaily != 0L,
                        createdAtEpochMillis = it.createdAtEpochMillis,
                    )
                }
            }

    suspend fun addAlert(alert: Alert) = withContext(Dispatchers.Default) {
        db.globetrotterQueries.insertAlert(
            alert.id,
            alert.cityId,
            alert.cityName,
            alert.zoneId,
            alert.targetHour.toLong(),
            if (alert.repeatDaily) 1L else 0L,
            alert.createdAtEpochMillis,
        )
    }

    suspend fun removeAlert(id: String) = withContext(Dispatchers.Default) {
        db.globetrotterQueries.deleteAlert(id)
    }

    /** Reads the current alerts synchronously (no Flow) — handy for re-arming on startup. */
    suspend fun currentAlerts(): List<Alert> = withContext(Dispatchers.Default) {
        db.globetrotterQueries.selectAllAlerts().executeAsList().map {
            Alert(
                id = it.id,
                cityId = it.cityId,
                cityName = it.cityName,
                zoneId = it.zoneId,
                targetHour = it.targetHour.toInt(),
                repeatDaily = it.repeatDaily != 0L,
                createdAtEpochMillis = it.createdAtEpochMillis,
            )
        }
    }
}