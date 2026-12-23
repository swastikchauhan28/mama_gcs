package com.mamadrones.gcs.presentation.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mamadrones.gcs.domain.model.BatteryEvidence
import com.mamadrones.gcs.domain.model.BatteryFreshness
import com.mamadrones.gcs.domain.model.VehicleState
import com.mamadrones.gcs.domain.model.VehicleConnectionState
import com.mamadrones.gcs.domain.model.MapPositionEvidence
import com.mamadrones.gcs.domain.model.MapPositionStatus
import com.mamadrones.gcs.domain.model.GpsFix
import com.mamadrones.gcs.data.transport.RoverZenohAge
import com.mamadrones.gcs.data.transport.roverZenohAge
import kotlinx.coroutines.delay
import com.mamadrones.gcs.presentation.components.*
import com.mamadrones.gcs.presentation.dashboard.ConsolePanels
import com.mamadrones.gcs.presentation.dashboard.forDisplay
import com.mamadrones.gcs.presentation.dashboard.reading
import com.mamadrones.gcs.presentation.dashboard.severityName
import com.mamadrones.gcs.presentation.map.VehicleMap
import java.util.Locale

/** Map-first operation. Instruments have measured space, leaving attribution unobstructed. */
@Composable
fun DashboardScreen(state: VehicleState, onNavigate: (String) -> Unit, modifier: Modifier = Modifier,
    zenohState: RoverZenohUiState? = null) {
    val zenohNow = rememberZenohDisplayNow(zenohState?.sessionOpen == true)
    Column(modifier.fillMaxSize()) {
        MapWorkspace(state, Modifier.weight(1f).fillMaxWidth(), onNavigate,
            showOperatorTools = true, zenohState = zenohState)
        Text(if (zenohState == null) "Rover telemetry unavailable · Battery unavailable"
            else reportedZenohSummary(zenohState, zenohNow),
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("operate-zenoh-summary"), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun MapWorkspace(
    state: VehicleState,
    modifier: Modifier = Modifier,
    onNavigate: (String) -> Unit = {},
    showOperatorTools: Boolean = false,
    mapStyleUrl: String? = com.mamadrones.gcs.presentation.map.MapStyleConfig.styleUrlOrNull(com.mamadrones.gcs.presentation.map.LocalBasemapStyle.current),
    zenohState: RoverZenohUiState? = null,
) {
    // Keep the unverified Zenoh point out of the legacy vehicle state and its other consumers.
    val live = if (zenohState == null) state.forDisplay() else VehicleState()
    val position = live.position
    val zenohNow = rememberZenohDisplayNow(zenohState?.sessionOpen == true)
    val reportedPosition = reportedZenohPosition(zenohState, zenohNow)
    val clockTick by produceState(android.os.SystemClock.elapsedRealtime()) {
        while (true) { delay(1_000); value = android.os.SystemClock.elapsedRealtime() }
    }
    val positionStatus = remember(clockTick, live) { MapPositionEvidence.status(live, android.os.SystemClock.elapsedRealtime()) }
    BoxWithConstraints(modifier.testTag("operation-map")) {
        val enlargedText = LocalDensity.current.fontScale >= 1.8f
        val largeTextOnPhone = showOperatorTools && maxWidth < 600.dp && enlargedText
        val largeTextWide = showOperatorTools && maxWidth >= 600.dp && enlargedText
        val toolbarWidth = if (largeTextOnPhone) 120.dp else 72.dp
        VehicleMap(live, Modifier.fillMaxSize().testTag("operation-map-viewport"),
            styleUrl = mapStyleUrl, reportedZenohPosition = reportedPosition)
        if (largeTextWide) {
            var actionsOpen by remember { mutableStateOf(false) }
            Box(Modifier.align(Alignment.TopStart).padding(8.dp).testTag("operation-toolbar")) {
                FilledTonalButton(onClick = { actionsOpen = true }, modifier = Modifier.heightIn(min = 48.dp)
                    .testTag("operation-actions")) { Text("Actions") }
                DropdownMenu(expanded = actionsOpen, onDismissRequest = { actionsOpen = false }) {
                    listOf("Plan" to "mission", "Drive" to "control", "Systems" to "more",
                        "Browse planned areas" to "map/browse").forEach { (label, route) ->
                        DropdownMenuItem(text = { Text(label) }, onClick = {
                            actionsOpen = false
                            onNavigate(route)
                        }, modifier = Modifier.testTag("operation-action-$route"))
                    }
                }
            }
        } else if (showOperatorTools) Surface(
            Modifier.align(Alignment.TopStart).padding(8.dp).width(toolbarWidth).testTag("operation-toolbar"),
            shape = MaterialTheme.shapes.small, shadowElevation = 2.dp,
        ) {
            Column(Modifier.heightIn(max = 192.dp).verticalScroll(rememberScrollState())) {
                MapAction("Plan", ConsoleIcon.MISSION) { onNavigate("mission") }
                MapAction("Drive", ConsoleIcon.CONTROL) { onNavigate("control") }
                MapAction(if (largeTextOnPhone) "More" else "Systems", ConsoleIcon.MORE) { onNavigate("more") }
            }
        }
        Surface(
            Modifier.align(Alignment.TopCenter).padding(
                start = if (largeTextWide) 168.dp else if (showOperatorTools) toolbarWidth + 16.dp else 8.dp,
                // Leave the map's right-side zoom controls reachable at enlarged landscape text.
                end = if (largeTextWide) 208.dp else if (largeTextOnPhone) 8.dp else 88.dp,
                top = 8.dp,
            ).testTag("operation-status"),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = MaterialTheme.shapes.small,
        ) {
            Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                val arming = live.armed?.let { if (it) "ARMED" else "DISARMED" } ?: "ARMING UNKNOWN"
                if (zenohState != null) {
                    val report = currentZenohReport(zenohState, zenohNow)
                    Text(if (report == null) "No current Zenoh telemetry"
                        else "Zenoh reported · ${if (report.base.armed) "ARMED" else "DISARMED"}",
                        style = MaterialTheme.typography.labelMedium)
                } else if (live.connectionStatus == VehicleConnectionState.DISCONNECTED) {
                    Text("Rover position unavailable", style = MaterialTheme.typography.labelMedium)
                } else if (largeTextWide) {
                    Text("MODE ${live.mode ?: "UNKNOWN"}", style = MaterialTheme.typography.labelMedium)
                    Text(arming, style = MaterialTheme.typography.labelMedium)
                } else Text("${live.mode ?: "MODE UNKNOWN"} · $arming", style = MaterialTheme.typography.labelMedium)
                Text(if (zenohState != null) {
                    if (reportedPosition == null) "Reported position unavailable"
                    else String.format(Locale.US, "Reported %.7f, %.7f · GPS source age unverified",
                        reportedPosition.latitude, reportedPosition.longitude)
                } else when (positionStatus) {
                    MapPositionStatus.FRESH -> String.format(Locale.US, "%.7f, %.7f", position.latitude, position.longitude)
                    MapPositionStatus.STALE -> "Position stale · no update within 5 s"
                    MapPositionStatus.UNAVAILABLE -> if (live.gps.fix == GpsFix.NO_FIX)
                        "GPS no fix · rover position unavailable" else "Position unavailable"
                }, modifier = Modifier.testTag("operation-position-status"),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (showOperatorTools && !largeTextWide) TextButton(onClick = { onNavigate("map/browse") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("operation-browse-areas")) {
                    Text("Browse planned areas")
                }
            }
        }
        if (zenohState != null) RoverZenohStatusChip(zenohState,
            onClick = { onNavigate("rover-zenoh") },
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp))
    }
}

/** A separate, untrusted receive indicator; never promotes Zenoh reports to vehicle state. */
@Composable
internal fun RoverZenohStatusChip(state: RoverZenohUiState, onClick: () -> Unit,
    modifier: Modifier = Modifier, tag: String = "operate-zenoh-status") {
    var now by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
    LaunchedEffect(state.sessionOpen) {
        while (state.sessionOpen) {
            now = android.os.SystemClock.elapsedRealtime()
            delay(250)
        }
    }
    val label = roverZenohStatusLabel(state, maxOf(now, android.os.SystemClock.elapsedRealtime()))
    ElevatedAssistChip(onClick = onClick, label = { Text(label, maxLines = 1) },
        modifier = modifier.heightIn(min = 48.dp).testTag(tag))
}

/** Receipt age describes an unverified read-only session, never command authority. */
internal fun roverZenohStatusLabel(state: RoverZenohUiState, nowMs: Long): String {
    val age = if (state.sessionOpen) roverZenohAge(nowMs, state.receivedAtMs) else RoverZenohAge.LOST
    return when {
        state.opening -> "Zenoh opening · unverified"
        !state.sessionOpen -> "Zenoh off · unverified"
        age == RoverZenohAge.FRESH -> "Zenoh recent · unverified"
        age == RoverZenohAge.STALE -> "Zenoh stale · unverified"
        age == RoverZenohAge.WAITING -> "Zenoh waiting · unverified"
        else -> "Zenoh silent · unverified"
    }
}

@Composable
private fun MapAction(label: String, icon: ConsoleIcon, onClick: () -> Unit) {
    TextButton(onClick = onClick, shape = MaterialTheme.shapes.small,
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            MamaIcon(icon)
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1,
                softWrap = false, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("map-action-$label"))
        }
    }
}
