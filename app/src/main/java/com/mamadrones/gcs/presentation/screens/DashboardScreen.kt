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
import com.mamadrones.gcs.presentation.dashboard.autopilotWarningAge
import com.mamadrones.gcs.presentation.dashboard.forDisplay
import com.mamadrones.gcs.presentation.dashboard.latestAutopilotWarning
import com.mamadrones.gcs.presentation.dashboard.currentAutopilotWarningReportCount
import com.mamadrones.gcs.presentation.dashboard.reading
import com.mamadrones.gcs.presentation.dashboard.severityName
import com.mamadrones.gcs.presentation.map.VehicleMap
import java.util.Locale

@Composable
internal fun rememberBatteryClock(): Long {
    val now by produceState(android.os.SystemClock.elapsedRealtime()) {
        while (true) { delay(1_000L); value = android.os.SystemClock.elapsedRealtime() }
    }
    return now
}

private fun aggregateBatteryText(state: VehicleState, now: Long): String =
    if (BatteryEvidence.freshness(state.battery, state.connected, now) == BatteryFreshness.FRESH)
        state.battery.percentage?.let { "$it %" } ?: "UNKNOWN"
    else "UNKNOWN"

/** Map-first operation. Instruments have measured space, leaving attribution unobstructed. */
@Composable
fun DashboardScreen(state: VehicleState, onNavigate: (String) -> Unit, modifier: Modifier = Modifier,
    zenohState: RoverZenohUiState? = null) {
    val live = state.forDisplay()
    val batteryClock = rememberBatteryClock()
    var showInstruments by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxSize()) {
        MapWorkspace(state, Modifier.weight(1f).fillMaxWidth(), onNavigate,
            showOperatorTools = true, zenohState = zenohState)
        AutopilotWarningBanner(state, onOpenMessages = { onNavigate("diagnostics/warnings") })
        RoverInstrumentBar(state, onShowInstruments = { showInstruments = true })
    }
    if (showInstruments) AlertDialog(
        onDismissRequest = { showInstruments = false },
        title = { Text("Rover instruments") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TelemetryRow("Mode", live.mode ?: "UNKNOWN")
                TelemetryRow("Arming", live.armed?.let { if (it) "ARMED" else "DISARMED" } ?: "UNKNOWN")
                TelemetryRow("Heading", live.headingDegrees.reading("°"))
                TelemetryRow("Battery (system summary)", aggregateBatteryText(state, batteryClock))
                TelemetryRow("GPS fix", live.gps.fix.name.replace('_', ' '))
                TelemetryRow("Direction", live.direction.name)
                TelemetryRow("Satellites", live.gps.satellites?.toString() ?: "UNKNOWN")
                TelemetryRow("HDOP", live.gps.hdop.reading(""))
                listOf("All telemetry" to "telemetry", "Motors" to "motors", "Spray" to "spray",
                    "Hydraulics" to "hydraulic", "Messages" to "diagnostics").forEach { (label, route) ->
                    OutlinedButton(onClick = { showInstruments = false; onNavigate(route) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(label) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { showInstruments = false }) { Text("Close") } },
    )
}

/** A received message is historical evidence, not a current fault or readiness verdict. */
@Composable
internal fun AutopilotWarningBanner(state: VehicleState, onOpenMessages: () -> Unit) {
    val message = latestAutopilotWarning(state) ?: return
    val reportCount = currentAutopilotWarningReportCount(state)
    val now by produceState(System.currentTimeMillis()) {
        while (true) { delay(1_000L); value = System.currentTimeMillis() }
    }
    // A new message can arrive between ticks; read a fresh clock for that state change.
    val displayNow = remember(message, now) { System.currentTimeMillis() }
    val enlargedText = LocalDensity.current.fontScale >= 1.8f
    Surface(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Open warning history", onClick = onOpenMessages)
            .testTag("autopilot-warning-banner"),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            Text("Autopilot reported ${severityName(message.severity)}", style = MaterialTheme.typography.labelMedium)
            Text("$reportCount warning report${if (reportCount == 1) "" else "s"} retained (last 50 messages)",
                style = MaterialTheme.typography.labelSmall)
            Text(message.text, style = MaterialTheme.typography.bodyMedium,
                maxLines = if (enlargedText) 4 else 2, overflow = TextOverflow.Ellipsis)
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Last reported · ${autopilotWarningAge(message, displayNow)}", style = MaterialTheme.typography.labelSmall)
                Text("Messages ›", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

/** Keep the primary heading fully visible without scrolling on narrow displays. */
@Composable
internal fun RoverInstrumentBar(state: VehicleState, onShowInstruments: () -> Unit) {
    val live = state.forDisplay()
    val batteryClock = rememberBatteryClock()
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        BoxWithConstraints(Modifier.fillMaxWidth().testTag("rover-instrument-bar")) {
            if (maxWidth < 600.dp) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { RoverSpeedMonitorPanel(state, compact = true) }
                        MoreInstrumentsButton(onShowInstruments)
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Instrument("Heading", live.headingDegrees.reading("°"),
                            Modifier.weight(1f).testTag("rover-heading-reading"))
                        HeadingInstrument(live.headingDegrees)
                    }
                }
            } else {
                val enlargedWideText = LocalDensity.current.fontScale >= 1.8f
                Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RoverSpeedMonitorPanel(state, compact = true, dense = enlargedWideText)
                        if (enlargedWideText) {
                            // The fixed compass carries heading. GPS remains visible next to speed;
                            // battery and other full readings stay in More instead of clipping.
                            Instrument("GPS / RTK", live.gps.fix.name.replace('_', ' '), Modifier.testTag("rover-gps-reading"))
                        } else {
                            Instrument("Heading", live.headingDegrees.reading("°"), Modifier.testTag("rover-heading-reading"))
                            Instrument("System battery", aggregateBatteryText(state, batteryClock))
                            Instrument("GPS / RTK", live.gps.fix.name.replace('_', ' '))
                            // Direction remains in More; this duplicate clipped behind the fixed dial.
                        }
                    }
                    HeadingInstrument(live.headingDegrees)
                    MoreInstrumentsButton(onShowInstruments)
                }
            }
        }
    }
}

@Composable
private fun MoreInstrumentsButton(onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp).testTag("show-instruments")) {
        Text("More", style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun Instrument(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier.semantics(mergeDescendants = true) {}, color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.small) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"))
        }
    }
}

/** North-fixed heading dial, not a phone compass. Missing telemetry never draws a north-pointing rover. */
@Composable
private fun HeadingInstrument(heading: Double?) {
    val validHeading = heading?.takeIf { it.isFinite() }
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = MaterialTheme.colorScheme.primary
    val enlargedText = LocalDensity.current.fontScale >= 1.8f
    val dialAlignment = if (enlargedText) Alignment.BottomCenter else Alignment.Center
    Box(Modifier.width(64.dp).height(if (enlargedText) 96.dp else 64.dp).testTag("rover-heading").semantics(mergeDescendants = true) {
        contentDescription = validHeading?.let { "Rover heading ${it.reading("degrees")}; north fixed" } ?: "Rover heading unknown"
    }) {
        Canvas(Modifier.size(64.dp).align(dialAlignment).padding(5.dp)) {
            val radius = size.minDimension / 2f
            drawCircle(ink.copy(alpha = 0.45f), radius, style = Stroke(1.dp.toPx()))
            repeat(12) { index ->
                rotate(index * 30f) {
                    drawLine(ink, Offset(center.x, 0f), Offset(center.x, if (index % 3 == 0) 7.dp.toPx() else 3.dp.toPx()), 1.dp.toPx())
                }
            }
            validHeading?.let {
                rotate(it.toFloat()) {
                    val arrow = Path().apply {
                        moveTo(center.x, center.y - radius * 0.6f)
                        lineTo(center.x + radius * 0.3f, center.y + radius * 0.4f)
                        lineTo(center.x, center.y + radius * 0.15f)
                        lineTo(center.x - radius * 0.3f, center.y + radius * 0.4f)
                        close()
                    }
                    drawPath(arrow, accent)
                }
            }
        }
        if (validHeading == null) Box(Modifier.size(64.dp).align(dialAlignment), contentAlignment = Alignment.Center) {
            Text("?", Modifier.testTag("rover-heading-unknown"), style = MaterialTheme.typography.titleMedium)
        }
        Text("N", Modifier.align(Alignment.TopCenter).testTag("rover-heading-north"),
            style = MaterialTheme.typography.labelSmall)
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
    val live = state.forDisplay()
    val position = live.position
    val clockTick by produceState(android.os.SystemClock.elapsedRealtime()) {
        while (true) { delay(1_000); value = android.os.SystemClock.elapsedRealtime() }
    }
    val positionStatus = remember(clockTick, live) { MapPositionEvidence.status(live, android.os.SystemClock.elapsedRealtime()) }
    BoxWithConstraints(modifier.testTag("operation-map")) {
        val enlargedText = LocalDensity.current.fontScale >= 1.8f
        val largeTextOnPhone = showOperatorTools && maxWidth < 600.dp && enlargedText
        val largeTextWide = showOperatorTools && maxWidth >= 600.dp && enlargedText
        val toolbarWidth = if (largeTextOnPhone) 120.dp else 72.dp
        VehicleMap(live, Modifier.fillMaxSize().testTag("operation-map-viewport"), styleUrl = mapStyleUrl)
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
                if (live.connectionStatus == VehicleConnectionState.DISCONNECTED) {
                    Text("MAVLink map disconnected", style = MaterialTheme.typography.labelMedium)
                } else if (largeTextWide) {
                    Text("MODE ${live.mode ?: "UNKNOWN"}", style = MaterialTheme.typography.labelMedium)
                    Text(arming, style = MaterialTheme.typography.labelMedium)
                } else Text("${live.mode ?: "MODE UNKNOWN"} · $arming", style = MaterialTheme.typography.labelMedium)
                Text(when (positionStatus) {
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

@Composable
fun TelemetryScreen(state: VehicleState, modifier: Modifier = Modifier) = ScreenBody(modifier) {
    val batteryClock = rememberBatteryClock()
    ScreenHeader("Telemetry", "Vehicle measurements and receive ages")
    RoverSpeedMonitorPanel(state)
    com.mamadrones.gcs.presentation.dashboard.HomePositionCard(state)
    CardGrid(listOf(
        ConsolePanels.vehicle(state), ConsolePanels.gps(state), ConsolePanels.position(state),
        ConsolePanels.battery(state, batteryClock), ConsolePanels.attitude(state), ConsolePanels.systemStatus(state),
        ConsolePanels.spray(state), ConsolePanels.hydraulic(state), ConsolePanels.motors(state),
    ))
}
