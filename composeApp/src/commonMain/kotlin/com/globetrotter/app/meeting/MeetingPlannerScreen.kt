package com.globetrotter.app.meeting

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.globetrotter.app.model.City
import com.globetrotter.app.ui.hoverableScale
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.roundToInt

@Composable
fun MeetingPlannerScreen(viewModel: MeetingPlannerViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text(
            "Meeting Planner",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Pick up to ${MeetingPlannerViewModel.MAX_CITIES} cities to instantly see when everyone's working hours overlap.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(16.dp))
        Text(
            "Choose cities",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(8.dp))
        CityChips(state, onToggle = viewModel::toggleCity)

        Spacer(Modifier.height(24.dp))
        Text(
            "Working hours",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            "The local window you want everyone to be within.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                HourRow(
                    label = "Start of day",
                    value = state.startHour,
                    onChange = viewModel::setStartHour,
                    range = 0..23,
                )
                Divider()
                HourRow(
                    label = "End of day",
                    value = state.endHour,
                    onChange = viewModel::setEndHour,
                    range = 1..24,
                )
            }
        }

        Spacer(Modifier.height(24.dp))
        Text(
            "Forecast window",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            "How far ahead to search for overlapping slots.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            ForecastRow(
                days = state.forecastDays,
                onChange = viewModel::setForecastDays,
            )
        }

        state.message?.let { msg ->
            Spacer(Modifier.height(16.dp))
            Text(
                msg,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (state.timelineRows.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            Text(
            "Working-hours overlay (UTC hours)",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
            Spacer(Modifier.height(8.dp))
            TimelineSection(
                rows = state.timelineRows,
                allOverlap = state.allOverlap,
                focusHour = state.focusHour,
                onFocusHour = viewModel::setFocusHour,
            )
        }

        state.bestWindow?.let { best ->
            Spacer(Modifier.height(20.dp))
            BestTimeCard(
                best = best,
                cityCount = state.selectedIds.size,
                onCopyMarkdown = viewModel::copyBestWindowMarkdown,
                onCopySlotLine = viewModel::copyBestWindowSlotLine,
            )
        }

        if (state.bestWindow != null) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = viewModel::copySummary,
                    modifier = Modifier.hoverableScale(),
                ) { Text("Copy summary") }
                OutlinedButton(
                    onClick = viewModel::exportIcs,
                    modifier = Modifier.hoverableScale(),
                ) { Text("Export .ics") }
            }
        }

        state.exportMessage?.let { msg ->
            Spacer(Modifier.height(8.dp))
            Text(
                msg,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (state.windows.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text(
            "Available windows",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
            Spacer(Modifier.height(8.dp))
            state.windows.forEach { window ->
                WindowCard(window)
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CityChips(state: MeetingPlannerUiState, onToggle: (String) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        state.availableCities.forEach { city ->
            FilterChip(
                selected = city.id in state.selectedIds,
                onClick = { onToggle(city.id) },
                label = {
                    Text(
                        city.displayName,
                        color = MaterialTheme.colorScheme.primary,
                    )
                },
            )
        }
    }
}

@Composable
private fun HourRow(
    label: String,
    value: Int,
    onChange: (Int) -> Unit,
    range: IntRange,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { onChange(value - 1) }, enabled = value > range.first) { Text("−") }
            Text(
                timeLabel(value),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            TextButton(onClick = { onChange(value + 1) }, enabled = value < range.last) { Text("+") }
        }
    }
}

@Composable
private fun ForecastRow(days: Int, onChange: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("  Look ahead", style = MaterialTheme.typography.bodyLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { onChange(days - 1) }, enabled = days > 1) { Text("−") }
            Text(
                "$days day${if (days == 1) "" else "s"}",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            TextButton(onClick = { onChange(days + 1) }, enabled = days < 14) { Text("+") }
        }
    }
}

@Composable
private fun WindowCard(window: OverlapWindow) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    formatDuration(window.duration.inWholeMinutes),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    formatDateRange(window.start, window.end),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))
            window.cities.forEach { city ->
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    Text(
                        "${city.displayName}:  ",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        formatLocalRange(window, city),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}

private fun formatDuration(totalMinutes: Long): String {
    val h = totalMinutes / 60
    val m = totalMinutes % 60
    return if (m == 0L) "${h}h" else "${h}h ${m}m"
}

private fun formatDateRange(start: Instant, end: Instant): String {
    val s = start.toLocalDateTime(TimeZone.UTC)
    val e = end.toLocalDateTime(TimeZone.UTC)
    return "${s.dayOfMonth}/${s.monthNumber} ${formatHm(s)}–${formatHm(e)}"
}

private fun formatLocalRange(window: OverlapWindow, city: City): String {
    val zone = runCatching { city.timeZone }.getOrElse { TimeZone.UTC }
    val s = window.start.toLocalDateTime(zone)
    val e = window.end.toLocalDateTime(zone)
    return "${formatHm(s)}–${formatHm(e)}"
}

private fun formatHm(dt: LocalDateTime): String =
    "${dt.hour.toString().padStart(2, '0')}:${dt.minute.toString().padStart(2, '0')}"

/** Renders an hour int as a two-digit wall-clock string, e.g. 9 -> "09:00". */
private fun timeLabel(hour: Int): String = "${hour.toString().padStart(2, '0')}:00"
/** 24-hour green "working" bands per city + an all-overlap row, with a UTC focus-hour slider. */
@Composable
private fun TimelineSection(
    rows: List<OverlapTimeline.CityRow>,
    allOverlap: List<Boolean>,
    focusHour: Int,
    onFocusHour: (Int) -> Unit,
) {
    val workingGreen = Color(0xFF4CAF50)
    val idleGrey = Color(0xFFE2E2E2)

    // Hour labels every 6 hours.
    Row(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        Box(Modifier.width(88.dp))
        listOf(0, 6, 12, 18, 24).forEach { h ->
            Spacer(Modifier.weight(1f))
            Text(
                if (h == 24) "24" else h.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f))
        }
    }

    rows.forEach { row ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                row.city.displayName,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.width(88.dp),
            )
            Row(modifier = Modifier.fillMaxWidth().height(20.dp)) {
                row.working.forEachIndexed { h, working ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .height(20.dp)
                            .background(if (working) workingGreen else idleGrey)
                            .then(
                                if (h == focusHour) Modifier.border(2.dp, Color(0xFF1976D2)) else Modifier
                            ),
                    )
                }
            }
        }
    }

    // All-cities overlap row, highlighted.
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "All overlap",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.width(88.dp),
        )
        Row(modifier = Modifier.fillMaxWidth().height(24.dp)) {
            allOverlap.forEachIndexed { h, working ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .height(24.dp)
                        .background(if (working) Color(0xFF1B7A3D) else idleGrey)
                        .then(
                            if (h == focusHour) Modifier.border(2.dp, Color(0xFF1976D2)) else Modifier
                        ),
                )
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "Focus",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(8.dp))
        Slider(
            value = focusHour.toFloat(),
            onValueChange = { onFocusHour(it.roundToInt()) },
            valueRange = 0f..23f,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            "${focusHour.toString().padStart(2, '0')}:00 UTC",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/** Prominent "Best Time to Call" card derived from the longest overlap window. Tapping the card
 *  copies a formatted Markdown block to the clipboard (one-click meeting exporter). */
@Composable
private fun BestTimeCard(
    best: BestWindow,
    cityCount: Int,
    onCopyMarkdown: () -> Unit,
    onCopySlotLine: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .hoverableScale()
            .clickable(onClick = onCopyMarkdown),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "🌟 Best time to call",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "tap to copy ⇩",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "${utcHm(best.start)} – ${utcHm(best.end)} UTC  ·  ${formatDurationMinutes(best.durationHours)}",
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "All $cityCount cities are within working hours.",
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onCopyMarkdown,
                    modifier = Modifier.hoverableScale(),
                ) { Text("Copy Markdown") }
                OutlinedButton(
                    onClick = onCopySlotLine,
                    modifier = Modifier.hoverableScale(),
                ) { Text("Copy slot") }
            }
        }
    }
}

private fun utcHm(instant: Instant): String {
    val dt = instant.toLocalDateTime(TimeZone.UTC)
    return "${dt.hour.toString().padStart(2, '0')}:${dt.minute.toString().padStart(2, '0')}"
}

/** Formats a fractional hour count (e.g. 3.0, 1.5) as "3h" / "1h 30m". */
private fun formatDurationMinutes(hours: Double): String {
    val totalMinutes = (hours * 60).roundToInt()
    val h = totalMinutes / 60
    val m = totalMinutes % 60
    return if (m == 0) "${h}h" else "${h}h ${m}m"
}
