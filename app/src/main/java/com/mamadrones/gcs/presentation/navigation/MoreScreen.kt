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

private data class SystemsDestination(
    val route: String,
    val title: String,
    val detail: String,
    val status: String,
)

@Composable
fun MoreScreen(zenohState: RoverZenohUiState, onNavigate: (String) -> Unit, modifier: Modifier = Modifier) = ScreenBody(modifier) {
    ScreenHeader("Rover summary", "Zenoh receive status and local tools")
    SubsystemCard(PanelSpec("Rover connection", if (zenohState.sessionOpen) "ZENOH SESSION OPEN" else "NO ZENOH SESSION",
        listOf("Telemetry" to if (zenohState.report != null) "REPORT PRESENT · UNVERIFIED" else "UNAVAILABLE",
            "Mode" to "UNAVAILABLE", "Battery" to "UNAVAILABLE", "GPS / RTK" to "UNAVAILABLE",
            "App control" to "LOCKED · MONITORING ONLY"),
        "A session alone does not prove rover identity or live motor safety. Map, health and RTK integration are pending."))
    val monitor = listOf(
        SystemsDestination("rover-zenoh", "Rover Zenoh telemetry", "Read-only, unverified port 7447 reports", "MANUAL LOCAL CONNECTION"),
        SystemsDestination("rover-json", "TCP telemetry diagnostics", "Read-only, unverified port 5765 JSON feed", "MANUAL LOCAL CONNECTION"),
        SystemsDestination("ntrip-caster", "NTRIP corrections", "Caster reception and RTCM diagnostics; rover delivery unavailable", "MANUAL CASTER CONNECTION"),
        SystemsDestination("rover-watchdog", "Rover software status", "Manual, unverified port 5766 watchdog check", "CHECK STATUS ONLY"),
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
