package com.globetrotter.app.timezone

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.globetrotter.app.model.City
import com.globetrotter.app.model.DayPhase
import com.globetrotter.app.model.dayPhase
import com.globetrotter.app.ui.DangerIcon
import com.globetrotter.app.ui.DangerTextButton
import com.globetrotter.app.ui.PulseDot
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun TimezoneGridScreen(viewModel: TimeZoneViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsState()

    Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
        Text(
            "Your Cities",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            PulseDot()
            Spacer(Modifier.width(6.dp))
            Text(
                "Live local time, updated every minute",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            "DST & timezone-rule changes are handled automatically by your device's timezone database",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 12.dp))

        state.runtimeError?.let { message ->
            Text(
                message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.padding(top = 8.dp))
        }

        if (state.isLoading) {
            CircularProgressIndicator()
        } else {
            AddCityPicker(
                existingIds = state.snapshots.map { it.city.id }.toSet(),
                onAdd = viewModel::addCity,
            )
            Spacer(Modifier.padding(top = 8.dp))
            Scrubber(
                liveMinutes = state.liveMinutesOfDay,
                scrubMinutes = state.scrubMinutesOfDay,
                onScrub = viewModel::setScrub,
                onClear = viewModel::clearScrub,
            )
            Spacer(Modifier.padding(top = 4.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(state.cards, key = { it.snapshot.city.id }) { card ->
                    CityRow(card, onRemove = { viewModel.removeCity(it) })
                }
            }
        }
    }
}

/** Lets the user add any city from [City.ALL_CITIES] that is not already pinned. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddCityPicker(
    existingIds: Set<String>,
    onAdd: (City) -> Unit,
) {
    val addable = City.ALL_CITIES.filter { it.id !in existingIds }
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = if (addable.isEmpty()) "All cities added 🎉" else "+ Add a city (${addable.size} available)",
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(
                    type = MenuAnchorType.PrimaryNotEditable,
                    enabled = addable.isNotEmpty(),
                ),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            addable.forEach { city ->
                DropdownMenuItem(
                    text = { Text(city.displayName) },
                    onClick = {
                        onAdd(city)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun CityRow(card: CityCardInfo, onRemove: (String) -> Unit) {
    val snapshot = card.snapshot
    val phase = snapshot.localDateTime.dayPhase()
    val bg = phaseColor(phase)
    val content = phaseContentColor(phase)

    Card(
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth().background(bg)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            snapshot.city.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = content,
                        )
                        Spacer(Modifier.width(6.dp))
                        WorkStatusPill(card.workStatus)
                    }
                    Text(
                        card.localDateLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = content.copy(alpha = 0.85f),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Weather + temperature preview.
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            "${card.weather.conditionEmoji} ${card.weather.temperatureC.toInt()}°C",
                            style = MaterialTheme.typography.labelMedium,
                            color = content,
                        )
                        Text(
                            card.weather.conditionLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = content.copy(alpha = 0.85f),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            formatTime(snapshot.localDateTime.hour, snapshot.localDateTime.minute),
                            style = MaterialTheme.typography.headlineSmall,
                            color = content,
                        )
                        Text(
                            formatUtcOffset(snapshot.utcOffsetHours),
                            style = MaterialTheme.typography.labelSmall,
                            color = content.copy(alpha = 0.85f),
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    DangerIcon(
                        onClick = { onRemove(snapshot.city.id) },
                        contentDescription = "Remove ${snapshot.city.displayName}",
                        baseTint = content,
                    ) { tint ->
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Remove ${snapshot.city.displayName}",
                            tint = tint,
                        )
                    }
                }
            }
            // Subtle DST warning banner if a transition is coming for this city.
            card.dstTransition?.let { dst ->
                val txt = if (dst.shiftsForward) "spring forward" else "fall back"
                Row(
                    modifier = Modifier.fillMaxWidth().background(Color(0x33FFE082)).padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "DST $txt in ${dst.inDays}d (+${dst.offsetDeltaHours}h)",
                        style = MaterialTheme.typography.labelMedium,
                        color = content,
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkStatusPill(status: WorkStatus) {
    val dark = isSystemInDarkTheme()
    // Brighter tones in dark mode so the label stays readable; deeper tones in light mode.
    val (label, base) = when (status) {
        WorkStatus.WORKING -> "Working hours" to (if (dark) Color(0xFF81C784) else Color(0xFF2E7D32))
        WorkStatus.NIGHT -> "Night time" to (if (dark) Color(0xFF90CAF9) else Color(0xFF1565C0))
        WorkStatus.WEEKEND -> "Weekend" to (if (dark) Color(0xFFCE93D8) else Color(0xFF7B1FA2))
    }
    // Dark enough surface behind light text in dark mode; light surface behind dark text in light mode.
    val pillBg = if (dark) base.copy(alpha = 0.24f) else base.copy(alpha = 0.16f)
    Box(
        modifier = Modifier
            .background(pillBg, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = base,
        )
    }
}

/** Horizontal time scrubber: dragging re-times every city row to that instant. */
@Composable
private fun Scrubber(
    liveMinutes: Int,
    scrubMinutes: Int?,
    onScrub: (Int?) -> Unit,
    onClear: () -> Unit,
) {
    val shownMinutes = scrubMinutes ?: liveMinutes
    val shownText = formatClock(shownMinutes)
    val stateLabel = if (scrubMinutes != null) "Preview" else "Now"

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "$stateLabel — home shows $shownText",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (scrubMinutes != null) {
            DangerTextButton(onClick = onClear) { tint -> Text("Back to now", color = tint) }
        }
    }
    Slider(
        value = shownMinutes.toFloat(),
        onValueChange = { onScrub(it.roundToInt()) },
        valueRange = 0f..1439f,
    )
}

private fun dayLabel(snapshot: CityTimeSnapshot): String = when {
    snapshot.isYesterday -> "Yesterday"
    snapshot.isTomorrow -> "Tomorrow"
    else -> "Today"
}

private fun formatTime(hour: Int, minute: Int): String {
    val h = hour.toString().padStart(2, '0')
    val m = minute.toString().padStart(2, '0')
    return "$h:$m"
}

/** Formats a minute-of-day (0..1439) as an HH:mm clock string. */
private fun formatClock(minutesOfDay: Int): String {
    val h = (minutesOfDay / 60).coerceIn(0, 23)
    val m = (minutesOfDay % 60).coerceIn(0, 59)
    return formatTime(h, m)
}

private fun formatUtcOffset(hours: Double): String {
    val sign = if (hours >= 0) "+" else "-"
    val abs = abs(hours)
    val wholeHours = abs.toInt()
    val minutes = ((abs - wholeHours) * 60).toInt()
    return "UTC$sign$wholeHours" + if (minutes > 0) ":$minutes" else ""
}

/** Simple day/night visual slider: color shifts from deep navy through gold to dusk. */
private fun phaseColor(phase: DayPhase): Color = when (phase) {
    DayPhase.DEEP_NIGHT -> Color(0xFF0D1B3E)
    DayPhase.DAWN -> Color(0xFF6B5B95)
    DayPhase.MORNING -> Color(0xFFFFD97D)
    DayPhase.AFTERNOON -> Color(0xFFFFC857)
    DayPhase.DUSK -> Color(0xFFE8785A)
    DayPhase.NIGHT -> Color(0xFF1B2A4A)
}

/**
 * Readable text/icon color for the [phase] background, chosen for WCAG contrast:
 * near-white on the deep/night hues, near-black on the bright gold/warm hues.
 */
private fun phaseContentColor(phase: DayPhase): Color = when (phase) {
    DayPhase.DEEP_NIGHT, DayPhase.NIGHT, DayPhase.DAWN -> Color(0xFFF4F4FF)
    DayPhase.MORNING, DayPhase.AFTERNOON, DayPhase.DUSK -> Color(0xFF1B1B1B)
}
