package com.mamadrones.gcs.presentation.navigation

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.mamadrones.gcs.presentation.components.ScreenBody
import com.mamadrones.gcs.presentation.components.ScreenHeader
import com.mamadrones.gcs.presentation.screens.RoverZenohUiState
import com.mamadrones.gcs.presentation.components.AdaptiveGrid
import com.mamadrones.gcs.presentation.components.StatusCard
import com.mamadrones.gcs.presentation.screens.RoverStatus
import com.mamadrones.gcs.presentation.screens.currentZenohReport
import com.mamadrones.gcs.presentation.screens.rememberZenohDisplayNow
import com.mamadrones.gcs.presentation.screens.T12BluetoothUiState

private data class SystemsDestination(
    val route: String,
    val title: String,
    val detail: String,
    val status: String,
)

@Composable
fun MoreScreen(zenohState: RoverZenohUiState, onNavigate: (String) -> Unit, modifier: Modifier = Modifier,
    t12State: T12BluetoothUiState = T12BluetoothUiState()) = ScreenBody(modifier) {
    val now = rememberZenohDisplayNow(zenohState.sessionOpen)
    val report = currentZenohReport(zenohState, now)
    ScreenHeader("Rover summary", if (report == null) "No live report. Connect the rover below." else "As reported by the rover")
    if (report != null) AdaptiveGrid(listOf(RoverStatus.link(zenohState, now), RoverStatus.mode(report), RoverStatus.arming(report),
        RoverStatus.faults(report)) + RoverStatus.components(report), minCell = 210, maxColumns = 3) { item, modifier ->
        StatusCard(item, modifier)
    }
    Text("Use one connection at a time. Rover Wi-Fi shows live rover data. Disconnect it before you open T12 Bluetooth.",
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    val connections = listOf(
        SystemsDestination("t12-bluetooth", "T12 Bluetooth", "Checks that the paired remote sends data. Shows no rover readings.", when {
            t12State.connected -> "Open · rover not verified"
            t12State.connecting -> "Opening"
            zenohState.opening || zenohState.sessionOpen -> "Disconnect rover Wi-Fi first"
            else -> "Tap to connect"
        }),
        SystemsDestination("rover-zenoh", "Rover Wi-Fi (Zenoh)", "Live rover data over a secure connection", when {
            zenohState.sessionOpen -> "Open · see Rover link for data age"
            zenohState.opening -> "Opening"
            t12State.connecting || t12State.connected -> "Disconnect T12 first"
            else -> "Tap to connect"
        }),
    )
    val monitor = listOf(
        SystemsDestination("ntrip-caster", "NTRIP corrections", "Improves GPS accuracy. Can pass corrections to the rover.", "Tap to connect"),
        SystemsDestination("rover-watchdog", "Rover software status", "Checks whether the software on the rover is running", "Check only"),
    )
    val setup = listOf(
        SystemsDestination("capabilities", "Capabilities & limits", "What the app can do and what is not tested yet", "Guide"),
        SystemsDestination("demo", "Guided demo", "Show planning, coverage and offline maps with sample data", "Sample data only"),
        SystemsDestination("admin", "Accounts & audit", "Local sign-in, roles, passwords and activity records", "On this phone"),
        SystemsDestination("general", "Application settings", "Display appearance and maps", "On this phone"),
    )
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 620.dp) 2 else 1
        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            SystemsGroup("CONNECT", connections, columns, onNavigate)
            SystemsGroup("ROVER TOOLS", monitor, columns, onNavigate)
            SystemsGroup("THIS APP", setup, columns, onNavigate)
        }
    }
    Text(
        "A page listed here does not mean that the equipment is connected, safe or ready to use.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SystemsGroup(
    title: String,
    destinations: List<SystemsDestination>,
    columns: Int,
    onNavigate: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        destinations.chunked(columns).forEach { rowItems ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowItems.forEach { destination ->
                    ElevatedCard(
                        onClick = { onNavigate(destination.route) },
                        modifier = Modifier.weight(1f).heightIn(min = 104.dp).testTag("systems-${destination.route}"),
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(destination.title, style = MaterialTheme.typography.titleSmall)
                            Text(destination.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(destination.status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                repeat(columns - rowItems.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
