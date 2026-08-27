package com.globetrotter.app.timezone

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.globetrotter.app.model.City
import io.github.aakira.napier.Napier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

data class TimeZoneUiState(
    val snapshots: List<CityTimeSnapshot> = emptyList(),
    val cards: List<CityCardInfo> = emptyList(),
    val isLoading: Boolean = true,
    val runtimeError: String? = null,
    /** Minute-of-day (0..1439) right now in the reference city — the slider's "now" notch. */
    val liveMinutesOfDay: Int = 0,
    /** Minute-of-day the user has scrubbed to, or null when showing live time. */
    val scrubMinutesOfDay: Int? = null,
)

/** A city row enriched with local intelligence: work status, weather, date + DST alert. */
data class CityCardInfo(
    val snapshot: CityTimeSnapshot,
    val workStatus: WorkStatus,
    val weather: WeatherPreview,
    val localDateLabel: String,
    val dstTransition: DstTransition?,
)

/**
 * All the "hard" cross-platform logic lives here, in commonMain: this class runs
 * unmodified on Android, Desktop, and Wasm/web. Platform UI only renders [uiState].
 */
class TimeZoneViewModel(
    private val repository: TimeZoneRepository,
) : ViewModel() {

    private val tick = MutableStateFlow(Clock.System.now())
    private val scrub = MutableStateFlow<Int?>(null)

    val uiState: StateFlow<TimeZoneUiState> =
        combine(repository.observeCities(), tick, scrub) { cities, now, scrubMinutes ->
            try {
                if (cities.isEmpty()) {
                    TimeZoneUiState(isLoading = false)
                } else {
                    val reference = cities.firstOrNull { it.id == "home" } ?: cities.first()
                    val referenceZone = runCatching { reference.timeZone }.getOrElse { TimeZone.UTC }

                    val liveLocal = now.toLocalDateTime(referenceZone)
                    val liveMinutes = liveLocal.hour * 60 + liveLocal.minute

                    // Scrubber overrides the instant used for every city at once, so
                    // dragging to "15:00 New York" recomputes all rows for that moment.
                    val effectiveNow = scrubMinutes?.let {
                        buildPreviewInstant(it, now, referenceZone)
                    } ?: now

                    val snapshots = TimeMath.buildGrid(cities, reference, effectiveNow)
                    val cards = snapshots.map { snap ->
                        val schedule = Intelligence.scheduleFor(snap.city)
                        CityCardInfo(
                            snapshot = snap,
                            workStatus = Intelligence.workStatus(snap.localDateTime, schedule),
                            weather = Intelligence.weatherPreview(snap.city, snap.localDateTime.date),
                            localDateLabel = Intelligence.formatLocalDate(snap.localDateTime.date),
                            // DST alert is always about real "now", regardless of the scrubber.
                            dstTransition = Intelligence.upcomingDstTransition(snap.city, now),
                        )
                    }
                    TimeZoneUiState(
                        snapshots = snapshots,
                        cards = cards,
                        isLoading = false,
                        liveMinutesOfDay = liveMinutes,
                        scrubMinutesOfDay = scrubMinutes,
                        runtimeError = if (snapshots.size < cities.size) {
                            "One or more cities couldn't be resolved — showing the rest."
                        } else {
                            null
                        },
                    )
                }
            } catch (t: Throwable) {
                // Never let a data/timezone quirk kill the observer — degrade to a
                // readable message while keeping the app alive.
                Napier.w("Timezone grid refresh failed", t)
                TimeZoneUiState(
                    snapshots = emptyList(),
                    isLoading = false,
                    runtimeError = "Couldn't refresh cities: ${t.message ?: "unknown error"}",
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TimeZoneUiState())

    init {
        viewModelScope.launch { repository.seedDefaultsIfEmpty() }
        // Tick once a minute — plenty for a clock display without wasting battery/CPU.
        viewModelScope.launch(Dispatchers.Default) {
            while (true) {
                delay(60_000)
                tick.value = Clock.System.now()
            }
        }
    }

    /** Scrubs the grid to [minutesOfDay] past midnight in the reference city (or null for live). */
    fun setScrub(minutesOfDay: Int?) {
        scrub.value = minutesOfDay
    }

    fun clearScrub() = setScrub(null)

    fun addCity(city: City) {
        viewModelScope.launch {
            val currentCount = uiState.value.snapshots.size
            repository.addCity(city, currentCount)
        }
    }

    fun removeCity(cityId: String) {
        viewModelScope.launch { repository.removeCity(cityId) }
    }

    /** Turns today's [minutesOfDay] (in [zone]) into a wall-clock instant. */
    private fun buildPreviewInstant(minutes: Int, realNow: Instant, zone: TimeZone): Instant {
        val today = realNow.toLocalDateTime(zone).date
        val hour = (minutes / 60).coerceIn(0, 23)
        val minute = (minutes % 60).coerceIn(0, 59)
        val target = LocalDateTime(today.year, today.month, today.dayOfMonth, hour, minute)
        return target.toInstant(zone)
    }
}
