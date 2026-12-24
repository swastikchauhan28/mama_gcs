package com.mamadrones.gcs.presentation.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mamadrones.gcs.data.transport.*
import com.mamadrones.gcs.presentation.components.*

/** Every part the rover reports on, with what to check when it is not OK. */
@Composable
fun VehicleSensorsScreen(state: RoverZenohUiState) = ScreenBody {
    val now = rememberZenohDisplayNow(state.sessionOpen)
    val report = currentZenohReport(state, now)
    ScreenHeader("Sensors & parts", if (report == null) "No live report. Connect the rover to see the state of each part."
        else "As reported by the rover")
    AdaptiveGrid(RoverStatus.components(report), minCell = 210, maxColumns = 3) { item, modifier -> StatusCard(item, modifier) }
}

private data class SwitchPosition(val position: String, val effect: String, val active: Boolean)

/** The R12 switch map the rover builder supplied, with the rover's current state marked. */
@Composable
fun VehicleRemoteScreen(state: RoverZenohUiState) = ScreenBody {
    val now = rememberZenohDisplayNow(state.sessionOpen)
    val report = currentZenohReport(state, now)
    val stopped = report != null && (report.base.estop || report.base.mode == 255)
    val mode = report?.base?.mode.takeUnless { stopped }
    ScreenHeader("Remote & modes", "What each switch on the R12 remote does")
    AdaptiveGrid(listOf(
        Triple("Button F", "Arm and E-stop · channel 5", listOf(
            SwitchPosition("High", "Arm", report != null && report.base.armed && !stopped),
            SwitchPosition("Middle", "Disarm, and clear an E-stop", report != null && !report.base.armed && !stopped),
            SwitchPosition("Low", "E-STOP", stopped))),
        Triple("Button E", "Driving mode · channel 8", listOf(
            SwitchPosition("High", roverModeName(4), mode == 4),
            SwitchPosition("Middle", roverModeName(2), mode == 2),
            SwitchPosition("Low", roverModeName(1), mode == 1))),
        Triple("Button A", "Who has control · channel 9", listOf(
            SwitchPosition("On", "Remote only", report?.controlOwner == "r12_only"),
            SwitchPosition("Off", "App only", report?.controlOwner == "app_only"))),
    ), minCell = 210, maxColumns = 3) { (name, purpose, positions), modifier ->
        Surface(modifier, shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                Text(purpose, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                positions.forEach { item ->
                    Surface(shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                        color = if (item.active) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer) {
                        Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text("${item.position}: ${item.effect}", style = MaterialTheme.typography.bodyMedium)
                            if (item.active) Text("Rover reports this now", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
    Text("Sticks: throttle is channel 2, steering is channel 4. This map comes from the rover builder (23 December 2026) and the " +
        "remote was adjusted later that day. Check each switch with motor power off before you rely on it. The marks show what the " +
        "rover reports, which can come from the app instead of the switch.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text("Driving modes", style = MaterialTheme.typography.titleMedium)
    AdaptiveGrid(listOf(
        roverModeName(1) to "You drive with the remote, or from Bench control.",
        roverModeName(4) to "The rover drives to one target point. It needs RTK float or better and does not avoid obstacles.",
        roverModeName(2) to "The rover drives itself with GPS and the depth camera.",
        roverModeName(3) to "The rover drives itself with the depth camera only.",
    ), minCell = 240, maxColumns = 2) { (name, detail), modifier ->
        Surface(modifier, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.padding(12.dp)) {
                Text(name, style = MaterialTheme.typography.titleSmall)
                Text(detail, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** Active faults first, then the fixed limits. Nothing here can be changed from the app. */
@Composable
fun VehicleSafetyScreen(state: RoverZenohUiState, onDrive: () -> Unit) = ScreenBody {
    val now = rememberZenohDisplayNow(state.sessionOpen)
    val report = currentZenohReport(state, now)
    ScreenHeader("Faults & limits", when {
        report == null -> "No live report. Connect the rover to see faults."
        report.base.faults.isEmpty() -> "The rover reports no faults."
        else -> "The rover reports ${report.base.faults.size} ${if (report.base.faults.size == 1) "fault" else "faults"}."
    })
    report?.base?.faults?.forEach { fault ->
        val help = roverFaultHelp(fault, report.faultMode)
        StatusCard(StatusItem("fault-$fault", "Fault", help.title,
            if (fault == "ESTOP_ACTIVE" || fault == "ESP32_USB_LOST_LATCHED") StatusTone.BAD else StatusTone.CAUTION, help.check),
            Modifier.fillMaxWidth())
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cards = listOf(
            PanelSpec("App limits", "Bench control only", listOf(
                "Top speed" to "$BENCH_MAX_SPEED_MPS m/s",
                "Top turn rate" to "$BENCH_MAX_TURN_RADPS rad/s",
                "Furthest target point" to "${BENCH_MAX_GOAL_M.toInt()} m",
                "Drive locks without data for" to "1 s"), "Set in the app. Driving on the ground stays locked."),
            PanelSpec("Rover timeouts", "Reported by the builder", listOf(
                "Manual drive stops after" to "0.4 s",
                "Automatic modes disarm after" to "3 s",
                "Motor controller cuts off after" to "0.35 s"), "Time without a command or app contact. Not measured by this app."),
        )
        if (maxWidth >= 480.dp) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            cards.forEach { SubsystemCard(it, Modifier.weight(1f)) }
        } else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { cards.forEach { SubsystemCard(it) } }
    }
    Notice("Changing rover settings", "The rover does not accept settings from the app yet, so these values are read-only. " +
        "The rover builder needs to add a settings message first.")
    OutlinedButton(onDrive, Modifier.heightIn(min = 48.dp).testTag("open-drive")) { Text("Open Drive & safety") }
}
