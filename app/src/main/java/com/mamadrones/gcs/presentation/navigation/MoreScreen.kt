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
    Text("Choose one connection: T12 Bluetooth for serial reception, or secure TCP for Zenoh telemetry. Disconnect the active link before switching.",
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    val connections = listOf(
        SystemsDestination("t12-bluetooth", "T12 Bluetooth", "Paired remote · serial bytes only", when {
            t12State.connected -> "SERIAL OPEN · ROVER UNVERIFIED"
            t12State.connecting -> "OPENING SERIAL LINK"
            zenohState.opening || zenohState.sessionOpen -> "DISCONNECT SECURE TCP FIRST"
            else -> "MANUAL BLUETOOTH CONNECTION"
        }),
        SystemsDestination("rover-zenoh", "Secure TCP · Zenoh", "Authenticated rover telemetry · port 7447", when {
            zenohState.sessionOpen -> "ZENOH OPEN · CHECK SAMPLE AGE"
            zenohState.opening -> "OPENING SECURE TCP"
            t12State.connecting || t12State.connected -> "DISCONNECT T12 FIRST"
            else -> "MANUAL SECURE CONNECTION"
        }),
    )
    val monitor = listOf(
        SystemsDestination("ntrip-caster", "NTRIP corrections", "RTK corrections from a caster, with optional delivery to the rover", "MANUAL CASTER CONNECTION"),
        SystemsDestination("rover-watchdog", "Rover software status", "Manual mTLS port 5766 watchdog check", "CHECK STATUS ONLY"),
    )
    val setup = listOf(
        SystemsDestination("capabilities", "Capabilities & limits", "Available software and remaining validation", "READ-ONLY GUIDE"),
        SystemsDestination("demo", "Guided demo", "Show planning, coverage and offline maps with sample data", "SAMPLE DATA ONLY"),
        SystemsDestination("admin", "Accounts & audit", "Local sign-in, roles, passwords and activity records", "LOCAL ACCESS"),
        SystemsDestination("general", "Application settings", "Display appearance and maps", "LOCAL SETTINGS"),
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
        "This workspace reports available software screens, not proof that equipment is connected, safe, or ready for operation.",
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
