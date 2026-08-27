package com.globetrotter.app.alert

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.globetrotter.app.model.City
import com.globetrotter.app.timezone.TimeZoneRepository
import io.github.aakira.napier.Napier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** The current alert list plus the fields being composed for a new one. */
data class AlertsUiState(
    val alerts: List<Alert> = emptyList(),
    val cities: List<City> = emptyList(),
    val selectedCityId: String? = null,
    val selectedHour: Int = 17,
    val repeatDaily: Boolean = true,
    val message: String? = null,
)

/**
 * Manages city-hour reminders: persists each one to the DB and hands it to the platform
 * [LocalAlarmScheduler] at the correct absolute instant. On startup it re-arms every
 * saved alert so reminders survive an app restart / timezone change.
 */
class AlertsViewModel(
    private val alertRepository: AlertRepository,
    private val timeZoneRepository: TimeZoneRepository,
    private val scheduler: LocalAlarmScheduler,
) : ViewModel() {

    private val _cityId = MutableStateFlow<String?>(null)
    private val _hour = MutableStateFlow(17)
    private val _repeat = MutableStateFlow(true)
    private val _message = MutableStateFlow<String?>(null)

    val uiState: StateFlow<AlertsUiState> =
        combine(
            alertRepository.observeAlerts(),
            timeZoneRepository.observeCities(),
            _cityId,
            _hour,
            _repeat,
        ) { alerts, cities, cityId, hour, repeat ->
            AlertsUiState(
                alerts = alerts,
                cities = cities,
                selectedCityId = cityId,
                selectedHour = hour,
                repeatDaily = repeat,
            )
        }.combine(_message) { state, message ->
            state.copy(message = message)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, AlertsUiState())

    init {
        // Re-arm all saved alerts so a restart doesn't lose the reminders.
        viewModelScope.launch {
            runCatching { synchronizeAll() }
        }
    }

    fun setCity(id: String) { _cityId.value = id }
    fun setHour(hour: Int) { _hour.value = hour.coerceIn(0, 23) }
    fun setRepeatDaily(enabled: Boolean) { _repeat.value = enabled }
    fun clearMessage() { _message.value = null }

    fun addAlert() {
        val cityId = _cityId.value ?: return
        val city = uiState.value.cities.firstOrNull { it.id == cityId } ?: return
        val hour = _hour.value
        viewModelScope.launch {
            try {
                val alert = Alert(
                    id = "${Clock.System.now().toEpochMilliseconds()}-${city.id}",
                    cityId = city.id,
                    cityName = city.displayName,
                    zoneId = city.zoneId,
                    targetHour = hour,
                    repeatDaily = _repeat.value,
                    createdAtEpochMillis = Clock.System.now().toEpochMilliseconds(),
                )
                alertRepository.addAlert(alert)
                safeSchedule(alert)
                _message.value = "Alert set: ${city.displayName} at ${hour}:00."
            } catch (t: Throwable) {
                Napier.w("Failed to add alert", t)
                _message.value = "Couldn't save alert: ${t.message ?: "unknown error"}"
            }
        }
    }

    fun removeAlert(id: String) {
        viewModelScope.launch {
            try {
                scheduler.cancel(id)
                alertRepository.removeAlert(id)
            } catch (t: Throwable) {
                Napier.w("Failed to remove alert", t)
                _message.value = "Couldn't remove alert: ${t.message ?: "unknown error"}"
            }
        }
    }

    private suspend fun synchronizeAll() {
        scheduler.cancelAll()
        alertRepository.currentAlerts().forEach { safeSchedule(it) }
    }

    /** Computes the next trigger and hands it to the platform scheduler, never throwing. */
    private suspend fun safeSchedule(alert: Alert) {
        try {
            val zone = TimeZone.of(alert.zoneId)
            val next = AlertMath.nextTrigger(zone, alert.targetHour).toEpochMilliseconds()
            scheduler.schedule(
                AlarmRequest(
                    alertId = alert.id,
                    title = "It's ${alert.targetHour}:00 in ${alert.cityName}",
                    message = "Next reminder fires at ${formatClock(Instant.fromEpochMilliseconds(next), zone)}.",
                    triggerEpochMillis = next,
                    repeatDaily = alert.repeatDaily,
                ),
            )
        } catch (t: Throwable) {
            // An unresolvable timezone or a scheduler hiccup must never crash the app.
            Napier.w("Failed to schedule alert ${alert.id}", t)
        }
    }

    private fun formatClock(instant: Instant, zone: TimeZone): String {
        val dt = instant.toLocalDateTime(zone)
        fun p(n: Int) = n.toString().padStart(2, '0')
        return "${p(dt.hour)}:${p(dt.minute)}"
    }
}