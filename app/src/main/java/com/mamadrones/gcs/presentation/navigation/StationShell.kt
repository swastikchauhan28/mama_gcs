package com.mamadrones.gcs.presentation.navigation

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mamadrones.gcs.domain.model.VehicleConnectionState
import com.mamadrones.gcs.domain.model.VehicleState
import com.mamadrones.gcs.presentation.dashboard.forDisplay
import com.mamadrones.gcs.presentation.components.ConsoleIcon
import com.mamadrones.gcs.presentation.components.MamaIcon

private data class WorkspacePage(val route: String, val title: String)
private val vehiclePages = listOf(
    WorkspacePage("more", "Summary"), WorkspacePage("capabilities", "Capabilities"),
    WorkspacePage("demo", "Guided demo"),
    WorkspacePage("control", "Drive & safety"),
    WorkspacePage("health", "Health"), WorkspacePage("motors", "Drive motors"),
    WorkspacePage("parameter-review", "Parameter file"),
    WorkspacePage("autopilot-info", "Autopilot info"),
    WorkspacePage("spray", "Spray system"), WorkspacePage("hydraulic", "Hydraulics"),
)
private val analyzePages = listOf(WorkspacePage("telemetry", "Instruments"), WorkspacePage("diagnostics", "Link & messages"),
    WorkspacePage("message-inspector", "Message inspector"), WorkspacePage("rc-pwm", "RC & PWM"),
    WorkspacePage("rover-json", "Rover JSON"), WorkspacePage("rover-watchdog", "Rover software"))
private val settingsPages = listOf(
    WorkspacePage("general", "General"), WorkspacePage("settings", "UDP link"), WorkspacePage("tcp", "TCP / Wi-Fi"),
    WorkspacePage("classic-bluetooth", "Bluetooth / HC-05"),
    WorkspacePage("vesc-discovery", "Bluetooth / BLE"), WorkspacePage("map-settings", "Maps"),
    WorkspacePage("admin", "Accounts & audit"),
)

private val connectionPages = listOf(
    WorkspacePage("classic-bluetooth", "Bluetooth / HC-05"),
    WorkspacePage("tcp", "TCP / Wi-Fi"),
    WorkspacePage("settings", "UDP link"),
    WorkspacePage("vesc-discovery", "Bluetooth / BLE"),
)

@Composable
private fun ConnectionShortcut(status: VehicleConnectionState, onNavigate: (String) -> Unit) {
    var linksOpen by remember { mutableStateOf(false) }
    val statusColor = when (status) {
        VehicleConnectionState.CONNECTED -> MaterialTheme.colorScheme.secondary
        VehicleConnectionState.CONNECTING, VehicleConnectionState.DEGRADED -> MaterialTheme.colorScheme.tertiary
        VehicleConnectionState.ERROR -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box {
        AssistChip(onClick = { linksOpen = true }, modifier = Modifier.heightIn(min = 48.dp).testTag("connection-shortcut"),
            colors = AssistChipDefaults.assistChipColors(labelColor = statusColor), label = {
            Text(when (status) {
                VehicleConnectionState.CONNECTED -> "● MAVLink connected"
                VehicleConnectionState.CONNECTING -> "MAVLink connecting…"
                VehicleConnectionState.DEGRADED -> "MAVLink link lost"
                VehicleConnectionState.ERROR -> "MAVLink link error"
                else -> "MAVLink disconnected"
            }, style = MaterialTheme.typography.labelMedium)
        })
        DropdownMenu(expanded = linksOpen, onDismissRequest = { linksOpen = false }) {
            Text("CHOOSE LINK SETUP", Modifier.padding(16.dp), style = MaterialTheme.typography.labelSmall)
            connectionPages.forEach { page ->
                DropdownMenuItem(text = { Text(page.title) }, onClick = {
                    linksOpen = false
                    onNavigate(page.route)
                }, modifier = Modifier.testTag("connection-link-${page.route}"))
            }
        }
    }
}

@Composable
private fun VehicleSelector(vehicle: VehicleState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(onClick = onClick, modifier = modifier.heightIn(min = 48.dp).testTag("vehicle-selector"),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)) {
        Text(vehicle.displayName ?: vehicle.systemId?.let { "Rover · SYS $it" } ?: "Rover details",
            style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A map-first shell. Configuration categories never permanently consume the operating map. */
@Composable
fun StationShell(
    vehicle: VehicleState,
    route: String,
    onNavigate: (String) -> Unit,
    onVehicleDetails: () -> Unit,
    content: @Composable () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val selectedTabRequester = remember { BringIntoViewRequester() }
    val live = vehicle.forDisplay()
    val pages = when {
        vehiclePages.any { it.route == route } -> vehiclePages
        analyzePages.any { it.route == route } -> analyzePages
        settingsPages.any { it.route == route } -> settingsPages
        else -> emptyList()
    }
    val workspace = when (pages) {
        vehiclePages -> "Rover configuration"
        analyzePages -> "Analyze telemetry"
        settingsPages -> "Application settings"
        else -> if (route == "mission") "Plan route" else "Operate"
    }
    // MaterialTheme alone does not paint a background or provide a content color.
    // Own both here so transparent pages cannot expose the Android window theme.
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground) {
    BoxWithConstraints(Modifier.fillMaxSize().displayCutoutPadding().imePadding()) {
        val wide = maxWidth >= 720.dp
        val enlargedWideHeader = wide && LocalDensity.current.fontScale >= 1.8f
        Column(Modifier.fillMaxSize()) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box {
                            FilledTonalButton(onClick = { menuOpen = true }, modifier = Modifier.heightIn(min = 48.dp).testTag("station-menu"),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)) {
                                MamaIcon(ConsoleIcon.DASHBOARD)
                                if (wide && !enlargedWideHeader) Text("  MAMA GCS", style = MaterialTheme.typography.labelLarge)
                                else Text(" Menu", style = MaterialTheme.typography.labelMedium)
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                Text("ROVER GROUND STATION", Modifier.padding(16.dp), style = MaterialTheme.typography.labelSmall)
                                if (enlargedWideHeader) DropdownMenuItem(
                                    text = { Text(vehicle.displayName ?: vehicle.systemId?.let { "Rover · SYS $it" } ?: "Rover details") },
                                    onClick = { menuOpen = false; onVehicleDetails() },
                                    modifier = Modifier.testTag("vehicle-selector"),
                                )
                                listOf(
                                    WorkspacePage("dashboard", "Operate rover"), WorkspacePage("mission", "Plan route"),
                                    WorkspacePage("more", "Rover configuration"), WorkspacePage("diagnostics", "Analyze tools"),
                                    WorkspacePage("general", "Application settings"), WorkspacePage("admin", "Accounts & audit"),
                                ).forEach { page ->
                                    DropdownMenuItem(text = { Text(page.title) }, onClick = {
                                        menuOpen = false; onNavigate(page.route)
                                    }, modifier = Modifier.testTag("menu-${page.route}"))
                                }
                            }
                        }
                        if (wide && !enlargedWideHeader) VehicleSelector(vehicle, onVehicleDetails)
                        Text(workspace, Modifier.weight(1f).padding(horizontal = 4.dp).testTag("workspace-title"),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = if (wide && !enlargedWideHeader) 1 else Int.MAX_VALUE,
                            overflow = TextOverflow.Ellipsis)
                        if (wide) ConnectionShortcut(live.connectionStatus, onNavigate)
                    }
                    if (!wide) Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.End) {
                        ConnectionShortcut(live.connectionStatus, onNavigate)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
            if (pages.isNotEmpty() || route == "mission") {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { onNavigate("dashboard") }, modifier = Modifier.heightIn(min = 48.dp).testTag("exit-workspace")) { Text("‹ Operate") }
                        if (!wide && pages.isNotEmpty()) {
                            // Move only when navigation selects another page; manual tab scrolling stays under the user's control.
                            LaunchedEffect(route) { selectedTabRequester.bringIntoView() }
                            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()).testTag("category-strip")) {
                                pages.forEach { page ->
                                    FilterChip(selected = route == page.route, onClick = { onNavigate(page.route) },
                                        label = { Text(page.title) }, modifier = Modifier.padding(end = 6.dp).heightIn(min = 48.dp)
                                            .then(if (route == page.route) Modifier.bringIntoViewRequester(selectedTabRequester) else Modifier)
                                            .testTag("category-${page.route}"))
                                }
                            }
                        } else Text(if (route == "mission") "Local plan · Not uploaded to rover" else pages.firstOrNull { it.route == route }?.title.orEmpty(),
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Row(Modifier.weight(1f).fillMaxWidth()) {
                if (wide && pages.isNotEmpty()) Surface(Modifier.width(184.dp).fillMaxHeight()) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        pages.forEach { page ->
                            NavigationDrawerItem(selected = route == page.route, onClick = { onNavigate(page.route) },
                                label = { Text(page.title, style = MaterialTheme.typography.bodyMedium) },
                                shape = MaterialTheme.shapes.small, modifier = Modifier.testTag("category-${page.route}"))
                        }
                    }
                }
                Box(Modifier.weight(1f).fillMaxHeight()) { content() }
            }
            // Persistent, truthful safety status, not a simulated emergency-stop control.
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Monitor only · App stop unavailable · Verify physical stop before operation",
                        Modifier.weight(1f).testTag("station-safety-status"), style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = { onNavigate("control") }, modifier = Modifier.heightIn(min = 48.dp).testTag("safety-shortcut")) {
                        Text("Safety ›")
                    }
                }
                }
            }
        }
    }
    }
}
