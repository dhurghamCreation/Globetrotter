package com.globetrotter.app.timezone

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.globetrotter.app.db.GlobetrotterDatabase
import com.globetrotter.app.model.City
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Persists the user's chosen cities so the grid is instant on next launch
 * (SQLDelight gives us this for free across Android/Desktop/Wasm).
 */
class TimeZoneRepository(private val db: GlobetrotterDatabase) {

    /** Reactive stream of saved cities; re-emits automatically after any insert/delete. */
    fun observeCities(): Flow<List<City>> =
        db.globetrotterQueries.selectAllCities()
            .asFlow()
            .mapToList(Dispatchers.Default)
            .map { rows -> rows.map { City(id = it.id, displayName = it.displayName, zoneId = it.zoneId) } }

    suspend fun seedDefaultsIfEmpty() = withContext(Dispatchers.Default) {
        val existing = db.globetrotterQueries.selectAllCities().executeAsList().associateBy { it.id }

        // Always top-up missing defaults (not just on a fresh DB) so an existing
        // install picks up newly added starter cities on next launch.
        if (existing.isEmpty()) {
            City.DEFAULTS.forEachIndexed { index, city ->
                db.globetrotterQueries.insertCity(city.id, city.displayName, city.zoneId, index.toLong())
            }
        } else {
            var nextOrder = (existing.values.maxOfOrNull { it.sortOrder } ?: 0L) + 1L
            City.DEFAULTS.forEach { city ->
                if (existing[city.id] == null) {
                    db.globetrotterQueries.insertCity(city.id, city.displayName, city.zoneId, nextOrder++)
                }
            }
        }
    }

    suspend fun addCity(city: City, sortOrder: Int) = withContext(Dispatchers.Default) {
        db.globetrotterQueries.insertCity(city.id, city.displayName, city.zoneId, sortOrder.toLong())
    }

    suspend fun removeCity(cityId: String) = withContext(Dispatchers.Default) {
        db.globetrotterQueries.deleteCity(cityId)
    }
}
