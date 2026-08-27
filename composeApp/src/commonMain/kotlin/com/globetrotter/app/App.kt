package com.globetrotter.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.globetrotter.app.alert.AlertsScreen
import com.globetrotter.app.currency.CurrencyConverterScreen
import com.globetrotter.app.di.AppContainer
import com.globetrotter.app.expense.ExpenseSplitterScreen
import com.globetrotter.app.meeting.MeetingPlannerScreen
import com.globetrotter.app.model.DayPhase
import com.globetrotter.app.model.dayPhase
import com.globetrotter.app.timezone.TimezoneGridScreen
import com.globetrotter.app.ui.GlowLayer
import kotlinx.coroutines.delay
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

private enum class Tab(val label: String) {
    TIMEZONES("Timezones"),
    CURRENCY("Currency"),
    MEETING("Plan"),
    EXPENSES("Split"),
    ALERTS("Alerts"),
}

/**
 * Single Composable shared by Android, Desktop, and Web. Platform `main`/`MainActivity`
 * entry points below just call this — everything visual and behavioral lives here.
 *
 * The entire [MaterialTheme] colour scheme is derived from the Home city's current
 * day/night phase (deep night, dawn, morning, afternoon, dusk, night) and re-evaluated
 * every minute, so the accent/background palette gently shifts throughout the day.
 * "Home" is always the device's own timezone, so we derive the phase straight from the
 * system clock + system zone — no extra database reads required.
 */
@Composable
fun App(container: AppContainer) {
    var currentTab by remember { mutableStateOf(Tab.TIMEZONES) }
    var phase by remember { mutableStateOf(currentHomePhase()) }

    // Re-derive the phase once a minute; the colour scheme reacts automatically.
    LaunchedEffect(Unit) {
        while (true) {
            phase = currentHomePhase()
            delay(60_000)
        }
    }

    MaterialTheme(colorScheme = phaseColorScheme(phase)) {
        Box(Modifier.fillMaxSize()) {
            // Animated, softly-drifting colour blobs behind everything (matches day/night theme).
            GlowLayer(
                background = MaterialTheme.colorScheme.background,
                colorA = MaterialTheme.colorScheme.primary,
                colorB = MaterialTheme.colorScheme.secondary,
            )
            Scaffold(
                containerColor = Color.Transparent,
                bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentTab == Tab.TIMEZONES,
                        onClick = { currentTab = Tab.TIMEZONES },
                        icon = { Icon(Icons.Default.Schedule, contentDescription = "Timezones") },
                        label = { Text(Tab.TIMEZONES.label) },
                    )
                    NavigationBarItem(
                        selected = currentTab == Tab.CURRENCY,
                        onClick = { currentTab = Tab.CURRENCY },
                        icon = { Icon(Icons.Default.CurrencyExchange, contentDescription = "Currency") },
                        label = { Text(Tab.CURRENCY.label) },
                    )
                    NavigationBarItem(
                        selected = currentTab == Tab.MEETING,
                        onClick = { currentTab = Tab.MEETING },
                        icon = { Icon(Icons.Default.DateRange, contentDescription = "Meeting planner") },
                        label = { Text(Tab.MEETING.label) },
                    )
                    NavigationBarItem(
                        selected = currentTab == Tab.EXPENSES,
                        onClick = { currentTab = Tab.EXPENSES },
                        icon = { Icon(Icons.Default.AttachMoney, contentDescription = "Split expenses") },
                        label = { Text(Tab.EXPENSES.label) },
                    )
                    NavigationBarItem(
                        selected = currentTab == Tab.ALERTS,
                        onClick = { currentTab = Tab.ALERTS },
                        icon = { Icon(Icons.Default.Notifications, contentDescription = "City alerts") },
                        label = { Text(Tab.ALERTS.label) },
                    )
                }
            }
        ) { padding ->
            // Cross-fade + gentle slide between tabs so switching screens feels alive.
            AnimatedContent(
                targetState = currentTab,
                transitionSpec = {
                    (fadeIn(tween(260)) + slideInHorizontally(initialOffsetX = { it / 12 }))
                        .togetherWith(fadeOut(tween(160)))
                },
                label = "tabContent",
            ) { tab ->
                when (tab) {
                    Tab.TIMEZONES -> TimezoneGridScreen(
                        viewModel = remember { container.timeZoneViewModel() },
                        modifier = Modifier.padding(padding),
                    )
                    Tab.CURRENCY -> CurrencyConverterScreen(
                        viewModel = remember { container.currencyViewModel() },
                        modifier = Modifier.padding(padding),
                    )
                    Tab.MEETING -> MeetingPlannerScreen(
                        viewModel = remember { container.meetingPlannerViewModel() },
                        modifier = Modifier.padding(padding),
                    )
                    Tab.EXPENSES -> ExpenseSplitterScreen(
                        viewModel = remember { container.expenseViewModel() },
                        modifier = Modifier.padding(padding),
                    )
                    Tab.ALERTS -> AlertsScreen(
                        viewModel = remember { container.alertsViewModel() },
                        modifier = Modifier.padding(padding),
                    )
                }
            }
        }
            }
    }
}

/** The current day/night phase in the Home (system default) timezone. */
private fun currentHomePhase(): DayPhase =
    Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).dayPhase()

/**
 * Maps a Home-city phase to a full [ColorScheme] so the whole app's accents/background
 * transition with daytime. Dark, low-key palettes at night; warm/bright by day.
 */
private fun phaseColorScheme(phase: DayPhase): ColorScheme = when (phase) {
    DayPhase.DEEP_NIGHT -> darkColorScheme(
        primary = Color(0xFF9FBAFF),
        onPrimary = Color(0xFF0A1024),
        secondary = Color(0xFF7C9BFF),
        background = Color(0xFF0A1024),
        onBackground = Color(0xFFE8ECFF),
        surface = Color(0xFF121A33),
        onSurface = Color(0xFFE8ECFF),
        surfaceVariant = Color(0xFF1B2442),
        onSurfaceVariant = Color(0xFFC6CCE8),
    )
    DayPhase.NIGHT -> darkColorScheme(
        primary = Color(0xFFB0B7E8),
        onPrimary = Color(0xFF141A33),
        secondary = Color(0xFF8A93C9),
        background = Color(0xFF161D3A),
        onBackground = Color(0xFFEDEFFF),
        surface = Color(0xFF20294A),
        onSurface = Color(0xFFEDEFFF),
        surfaceVariant = Color(0xFF2A3454),
        onSurfaceVariant = Color(0xFFCED3EA),
    )
    DayPhase.DAWN -> darkColorScheme(
        primary = Color(0xFFB39DFF),
        onPrimary = Color(0xFF241B44),
        secondary = Color(0xFF8C7BD0),
        background = Color(0xFF26204E),
        onBackground = Color(0xFFF1EEFF),
        surface = Color(0xFF322A5E),
        onSurface = Color(0xFFF1EEFF),
        surfaceVariant = Color(0xFF3C3368),
        onSurfaceVariant = Color(0xFFD5CFF0),
    )
    DayPhase.MORNING -> lightColorScheme(
        primary = Color(0xFF3D4FB8),
        onPrimary = Color(0xFFFFFFFF),
        secondary = Color(0xFF5F6BCB),
        background = Color(0xFFFBF9FF),
        onBackground = Color(0xFF1B1B1F),
        surface = Color(0xFFFDFCFF),
        onSurface = Color(0xFF1B1B1F),
        surfaceVariant = Color(0xFFE4E2F5),
        onSurfaceVariant = Color(0xFF46464F),
    )
    DayPhase.AFTERNOON -> lightColorScheme(
        primary = Color(0xFF8A5100),
        onPrimary = Color(0xFFFFFFFF),
        secondary = Color(0xFFB27500),
        background = Color(0xFFFFF6E3),
        onBackground = Color(0xFF241C0C),
        surface = Color(0xFFFFFAEF),
        onSurface = Color(0xFF241C0C),
        surfaceVariant = Color(0xFFF0E4C8),
        onSurfaceVariant = Color(0xFF514734),
    )
    DayPhase.DUSK -> darkColorScheme(
        primary = Color(0xFFFFB28A),
        onPrimary = Color(0xFF3B1F16),
        secondary = Color(0xFFE8926A),
        background = Color(0xFF3E2126),
        onBackground = Color(0xFFFFECE4),
        surface = Color(0xFF4A2A30),
        onSurface = Color(0xFFFFECE4),
        surfaceVariant = Color(0xFF553440),
        onSurfaceVariant = Color(0xFFE2C6BE),
    )
}
