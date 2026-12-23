package com.mamadrones.gcs.presentation.navigation

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.mamadrones.gcs.presentation.components.ScreenBody
import com.mamadrones.gcs.presentation.components.ScreenHeader
import com.mamadrones.gcs.presentation.components.PanelSpec
import com.mamadrones.gcs.presentation.components.SubsystemCard
import com.mamadrones.gcs.presentation.screens.RoverZenohUiState
import com.mamadrones.gcs.presentation.screens.zenohObservation
import com.mamadrones.gcs.presentation.screens.T12BluetoothUiState
import android.os.SystemClock

private data class SystemsDestination(
    val route: String,
    val title: String,
    val detail: String,
    val status: String,
)

@Composable
fun MoreScreen(zenohState: RoverZenohUiState, onNavigate: (String) -> Unit, modifier: Modifier = Modifier,
    t12State: T12BluetoothUiState = T12BluetoothUiState()) = ScreenBody(modifier) {
    val observationPanel = zenohObservation(zenohState, SystemClock.elapsedRealtime(), components = false)
    val reportedRows = observationPanel.rows.toMap()
    ScreenHeader("Rover summary", "Connection methods and local tools")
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
            SubsystemCard(PanelSpec("Rover connection", when {
                t12State.connected -> "T12 SERIAL OPEN · ROVER UNVERIFIED"
                t12State.connecting -> "OPENING T12 SERIAL"
                zenohState.sessionOpen -> "SECURE TCP OPEN · CHECK TELEMETRY"
                zenohState.opening -> "OPENING SECURE TCP"
                else -> "NO ROVER RECEIVE LINK"
            },
                listOf("T12 serial" to if (t12State.connected) "OPEN · ROVER UNVERIFIED" else "OFF",
                    "Telemetry" to observationPanel.status,
                    "Mode (reported)" to (reportedRows["Mode (reported)"] ?: "UNAVAILABLE"),
                    "Battery" to "UNAVAILABLE",
                    "GPS / RTK (reported)" to (reportedRows["RTK (reported)"] ?: "UNAVAILABLE"),
                    "App control" to "LOCKED · MONITORING ONLY"),
                "A session or report does not prove rover identity or motor safety. The map point is an unverified report; battery remains unavailable."))
            SystemsGroup("MONITOR", monitor, columns, onNavigate)
            SystemsGroup("CONFIGURATION", setup, columns, onNavigate)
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
