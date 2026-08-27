package com.globetrotter.app.alert

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import com.globetrotter.app.ui.DangerIcon
import com.globetrotter.app.ui.DangerTextButton
import com.globetrotter.app.ui.PulseDot
import com.globetrotter.app.ui.hoverableScale
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import com.globetrotter.app.model.City

/** UI for creating and managing city-hour reminders. */
@Composable
fun AlertsScreen(viewModel: AlertsViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text(
            "City Alerts",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Get a notification when a pinned city's local clock hits a chosen hour — e.g. \"Remind me when it's 5 PM in Tokyo\".",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(20.dp))
        Text(
            "New alert",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )

        Spacer(Modifier.height(8.dp))
        CityDropdown(
            selectedId = state.selectedCityId,
            cities = state.cities,
            onSelected = viewModel::setCity,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            PulseDot()
            Spacer(Modifier.width(8.dp))
            Text(
                "When it's ${state.selectedHour}:00 local",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = state.selectedHour.toFloat(),
            onValueChange = { viewModel.setHour(it.toInt().coerceIn(0, 23)) },
            valueRange = 0f..23f,
            steps = 22,
        )

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Repeat daily",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier.width(48.dp).height(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Switch(
                    checked = state.repeatDaily,
                    onCheckedChange = viewModel::setRepeatDaily,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = viewModel::addAlert,
            enabled = state.selectedCityId != null,
            modifier = Modifier.fillMaxWidth().hoverableScale(),
        ) { Text("Set alert") }
        Spacer(Modifier.height(8.dp))

        AnimatedVisibility(
            visible = state.message != null,
            enter = fadeIn(tween(300)),
        ) {
            state.message?.let { message ->
                Spacer(Modifier.height(10.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    ),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                    ) {
                        Text(
                            message,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        DangerTextButton(onClick = viewModel::clearMessage) { tint ->
                                Text("Dismiss", color = tint)
                            }
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        Text(
            "Your alerts",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Saved reminders appear here after you tap \"Set alert\".",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))

        if (state.alerts.isEmpty()) {
            Text(
                "No alerts yet. Pick a city and an hour above to get started.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.alerts.forEach { alert ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${alert.cityName} at ${alert.targetHour}:00",
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                Text(
                                    if (alert.repeatDaily) "Daily · every ${alert.targetHour}:00 local" else "Once",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            DangerIcon(
                                    onClick = { viewModel.removeAlert(alert.id) },
                                    contentDescription = "Remove alert",
                                ) { tint ->
                                    Icon(Icons.Default.Delete, contentDescription = "Remove alert", tint = tint)
                                }
                        }
                    }
                }
            }
        }
    }
}

/** Exposed dropdown to pick the pinned city for a new alert. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CityDropdown(
    selectedId: String?,
    cities: List<City>,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedName = cities.firstOrNull { it.id == selectedId }?.displayName ?: "Select a city"

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier,
    ) {
        OutlinedTextField(
            value = selectedName,
            onValueChange = {},
            readOnly = true,
            label = { Text("City") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(
                    type = MenuAnchorType.PrimaryNotEditable,
                    enabled = true,
                ),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            cities.forEach { city ->
                DropdownMenuItem(
                    text = { Text(city.displayName) },
                    onClick = {
                        onSelected(city.id)
                        expanded = false
                    },
                )
            }
        }
    }
}