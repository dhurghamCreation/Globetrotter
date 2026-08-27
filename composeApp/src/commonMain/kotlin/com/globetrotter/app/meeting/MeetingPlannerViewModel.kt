package com.globetrotter.app.meeting

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.globetrotter.app.clipboard.copyToClipboard
import com.globetrotter.app.model.City
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

data class BestWindow(
    val start: Instant,
    val end: Instant,
    val durationHours: Double,
)

/** The working-hours overlay and current export status, all derived from pure logic. */
data class MeetingPlannerUiState(
    val availableCities: List<City> = emptyList(),
    val selectedIds: List<String> = emptyList(),
    val startHour: Int = 9,
    val endHour: Int = 17,
    val windows: List<OverlapWindow> = emptyList(),
    val message: String? = null,
    val forecastDays: Int = 7,
    val timelineRows: List<OverlapTimeline.CityRow> = emptyList(),
    val allOverlap: List<Boolean> = List(24) { false },
    val bestWindow: BestWindow? = null,
    val focusHour: Int = 12,
    val exportedPath: String? = null,
    val exportMessage: String? = null,
)

/**
 * Holds the selected cities + working hours and delegates all overlap math to the
 * pure [MeetingPlanner] object. Pure UI concerns (chips, layout) stay in the screen;
 * no calculation lives there.
 */
class MeetingPlannerViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(
        MeetingPlannerUiState(
            availableCities = curatedCities(),
            selectedIds = listOf("nyc", "london", "berlin"),
        )
    )
    val uiState: StateFlow<MeetingPlannerUiState> = _uiState.asStateFlow()

    init {
        recompute()
    }

    /** Tap a city chip: selects it if under the cap, otherwise deselects it. */
    fun toggleCity(id: String) {
        val s = _uiState.value
        val selected = if (id in s.selectedIds) {
            s.selectedIds - id
        } else if (s.selectedIds.size >= MAX_CITIES) {
            s.selectedIds // cap reached — ignore the tap
        } else {
            s.selectedIds + id
        }
        _uiState.value = s.copy(selectedIds = selected, exportMessage = null)
        recompute()
    }

    fun setStartHour(value: Int) {
        _uiState.value = _uiState.value.copy(startHour = value.coerceIn(0, 23))
        recompute()
    }

    fun setEndHour(value: Int) {
        _uiState.value = _uiState.value.copy(endHour = value.coerceIn(0, 24))
        recompute()
    }

    fun setForecastDays(value: Int) {
        _uiState.value = _uiState.value.copy(forecastDays = value.coerceIn(1, 14))
        recompute()
    }

    /** Current slider notch (UTC hour) — the overlay highlights that point. */
    fun setFocusHour(value: Int) {
        _uiState.value = _uiState.value.copy(focusHour = value.coerceIn(0, 23))
    }

    /** Builds an .ics for the best window and writes it to a findable location. */
    fun exportIcs() {
        val best = _uiState.value.bestWindow ?: return
        viewModelScope.launch {
            val ics = MeetingExporter.buildIcs(
                summary = "Team call",
                description = bestSummaryText(),
                start = best.start,
                end = best.end,
            )
            val fileName = buildFileName()
            val path = saveMeetingIcs(fileName, ics)
            val message = if (path != null) {
                "Saved meeting to: $path"
            } else {
                // No writeable location (blocked permissions, unusual platform) — the user
                // still leaves with the calendar data by putting it on the clipboard.
                val copied = copyToClipboard(ics)
                if (copied) {
                    "Couldn't write a file here, so the .ics was copied to your clipboard — paste it into a text editor to save it."
                } else {
                    "Couldn't write a file. Use \"Copy summary\" for the meeting details instead."
                }
            }
            _uiState.value = _uiState.value.copy(exportMessage = message)
        }
    }

    /** Copies the best-window summary to the system clipboard (so users can paste it anywhere). */
    fun copySummary() {
        val best = _uiState.value.bestWindow ?: return
        copyTextWithFeedback(
            text = bestSummaryText(),
            successMessage = "Meeting summary copied to your clipboard — paste it anywhere.",
        )
    }

    /**
     * One-click meeting exporter: copies a neatly formatted Markdown block for the best
     * window (header, compact slot line, UTC range + duration, and a per-city table).
     */
    fun copyBestWindowMarkdown() {
        val s = _uiState.value
        val best = s.bestWindow ?: return
        val text = MeetingExporter.buildMarkdown(
            title = "Team sync",
            start = best.start,
            end = best.end,
            cities = s.selectedCities(),
        )
        copyTextWithFeedback(
            text = text,
            successMessage = "Meeting Markdown copied to your clipboard — paste it anywhere.",
        )
    }

    /**
     * One-click meeting exporter (plain text): copies the compact slot line, e.g.
     * "Team sync slots: New York 9 AM | London 2 PM | Tokyo 10 PM".
     */
    fun copyBestWindowSlotLine() {
        val s = _uiState.value
        val best = s.bestWindow ?: return
        val text = MeetingExporter.buildSlotLine(
            title = "Team sync",
            start = best.start,
            cities = s.selectedCities(),
        )
        copyTextWithFeedback(
            text = text,
            successMessage = "Meeting slot copied to your clipboard — paste it anywhere.",
        )
    }

    private fun copyTextWithFeedback(text: String, successMessage: String) {
        val copied = copyToClipboard(text)
        _uiState.value = _uiState.value.copy(
            exportMessage = if (copied) {
                successMessage
            } else {
                "Your platform blocked the clipboard, so here's the text:\n\n$text"
            },
        )
    }

    /** A timestamped .ics file name, e.g. Globetrotter-Meeting-20240825-1530.ics. */
    private fun buildFileName(): String {
        val dt = Clock.System.now().toLocalDateTime(TimeZone.UTC)
        fun p(n: Int) = n.toString().padStart(2, '0')
        return "Globetrotter-Meeting-${dt.year}${p(dt.monthNumber)}${p(dt.dayOfMonth)}-${p(dt.hour)}${p(dt.minute)}.ics"
    }

    /** The "Best Time to Call" summary text (also shown by [copySummary]). */
    fun bestSummaryText(): String {
        val s = _uiState.value
        val best = s.bestWindow ?: return ""
        return MeetingExporter.buildSummary(
            title = "Let's meet",
            start = best.start,
            end = best.end,
            cities = s.selectedCities(),
        )
    }

    private fun recompute() {
        val s = _uiState.value
        val selected = s.availableCities.filter { it.id in s.selectedIds }

        val message = when {
            selected.size < 2 -> "Select at least 2 cities to find meeting windows."
            s.endHour <= s.startHour -> "End time must be later than start time."
            else -> null
        }

        val windows = if (message == null && selected.isNotEmpty()) {
            val hours = selected.associate { city ->
                city.id to WorkingHours(startHour = s.startHour, endHour = s.endHour)
            }
            MeetingPlanner.computeOverlaps(
                cities = selected,
                hoursByCity = hours,
                forecastDays = s.forecastDays,
                requiredCount = selected.size,
                from = Clock.System.now(),
            )
        } else {
            emptyList()
        }

        val (rows, overlap) = OverlapTimeline.coverage(
            cities = selected,
            hoursByCity = selected.associate { city ->
                city.id to WorkingHours(startHour = s.startHour, endHour = s.endHour)
            },
            from = Clock.System.now(),
        )
        val best = windows.maxByOrNull { it.duration.inWholeMinutes }?.let { win ->
            BestWindow(
                start = win.start,
                end = win.end,
                durationHours = win.duration.inWholeMinutes / 60.0,
            )
        }

        _uiState.value = s.copy(
            windows = windows,
            message = message ?: if (windows.isEmpty()) {
                "No window where all ${selected.size} cities overlap in the next ${s.forecastDays} days."
            } else {
                null
            },
            timelineRows = rows,
            allOverlap = overlap,
            bestWindow = best,
        )
    }

    private fun MeetingPlannerUiState.selectedCities(): List<City> =
        availableCities.filter { it.id in selectedIds }

    companion object {
        const val MAX_CITIES = 3

        /** A diverse, manageable subset for the picker chips. */
        private fun curatedCities(): List<City> {
            val wanted = setOf(
                "nyc", "los-angeles", "chicago", "toronto", "saopaulo",
                "london", "paris", "berlin", "amsterdam", "dublin",
                "mumbai", "singapore", "tokyo", "sydney", "dubai", "hong-kong",
            )
            return City.ALL_CITIES.filter { it.id in wanted }
        }
    }
}