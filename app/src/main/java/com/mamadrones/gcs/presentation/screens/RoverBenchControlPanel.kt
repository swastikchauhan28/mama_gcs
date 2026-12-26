package com.mamadrones.gcs.presentation.screens

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mamadrones.gcs.data.transport.AUTO_MAX_SPEED_MPS
import com.mamadrones.gcs.data.transport.AUTO_MIN_SPEED_MPS
import com.mamadrones.gcs.data.transport.AUTO_START_SPEED_MPS
import com.mamadrones.gcs.data.transport.BENCH_MAX_SPEED_MPS
import com.mamadrones.gcs.data.transport.BENCH_MAX_TURN_RADPS
import com.mamadrones.gcs.data.transport.RoverBenchStatus
import com.mamadrones.gcs.data.transport.RoverProgress
import com.mamadrones.gcs.data.transport.RoverPoint
import com.mamadrones.gcs.data.transport.roverReasonList
import com.mamadrones.gcs.data.transport.roverReasonWords
import com.mamadrones.gcs.data.transport.roverSetSpeedText
import com.mamadrones.gcs.data.transport.roverSpeedText
import com.mamadrones.gcs.data.transport.roverWords
import java.util.Locale
import kotlin.math.roundToInt

const val BENCH_UNLOCK_HOLD_MS = 2_000L

/** Operator actions only. The view model decides whether any of them may reach the rover. */
data class RoverBenchActions(
    val unlock: (String) -> Unit = {},
    val lock: () -> Unit = {},
    /** The token is used only while locked. */
    val emergencyStop: (String) -> Unit = {},
    /** Uses the typed token, because an E-stop always locks the panel. */
    val clearStop: (String) -> Unit = {},
    /** The panel was closed or paused. */
    val leave: () -> Unit = {},
    val takeControl: () -> Unit = {},
    val arm: () -> Unit = {},
    val disarm: () -> Unit = {},
    val manualMode: () -> Unit = {},
    val goTo: (latitude: Double, longitude: Double) -> Unit = { _, _ -> },
    val setSpeed: (speedMps: Double) -> Unit = {},
    val uploadMission: (points: List<RoverPoint>) -> Unit = {},
    val checkMission: () -> Unit = {},
    val setUpMission: () -> Unit = {},
    val startHeading: () -> Unit = {},
    val cancelHeading: () -> Unit = {},
    val startMission: () -> Unit = {},
    val resumeMission: () -> Unit = {},
    val pauseMission: () -> Unit = {},
    val abortMission: () -> Unit = {},
    val hold: (id: String, forwardMps: Double, turnRadps: Double) -> Unit = { _, _, _ -> },
    val release: (id: String) -> Unit = {},
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoverBenchControlPanel(status: RoverBenchStatus, actions: RoverBenchActions, modifier: Modifier = Modifier,
    planName: String = "", planPoints: List<RoverPoint> = emptyList()) {
    val currentActions by rememberUpdatedState(actions)
    val owner = LocalLifecycleOwner.current
    // Plain remember on purpose: the token and confirmation must not survive leaving this screen.
    var token by remember { mutableStateOf("") }
    var wheelsOff by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(0.10f) }
    var targetLat by remember { mutableStateOf("") }
    var targetLon by remember { mutableStateOf("") }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) { token = ""; wheelsOff = false; currentActions.leave() }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer); currentActions.leave() }
    }
    OutlinedCard(modifier.testTag("bench-control")) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (status.unlocked) "BENCH CONTROL · UNLOCKED" else "BENCH CONTROL · LOCKED",
                style = MaterialTheme.typography.titleMedium,
                color = if (status.unlocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("bench-state"))
            Button({ actions.emergencyStop(token) },
                Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("bench-estop"),
                enabled = status.unlocked || token.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError)) { Text("E-STOP") }
            Text(status.message, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("bench-message"))
            status.refusal?.let {
                Text("The rover refused $it", color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("bench-refusal"))
            }
            status.progress?.let { RoverProgressLines(it) }
            // Outside the unlocked part, so that it can still be read after the rover is disarmed.
            status.travelledM?.let {
                Text((if (status.goalRunning && !status.forMission) "Travelled: about %.1f m"
                    else "Last Go to point: travelled about %.1f m").format(Locale.ROOT, it),
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("bench-travelled"))
            }
            if (!status.unlocked) {
                status.linkBlock?.takeUnless { status.reportedAuto }?.let {
                    Text("Cannot unlock: ${it.text}.", color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("bench-blocker"))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(wheelsOff, { wheelsOff = it }, Modifier.testTag("bench-wheels-off"))
                    Text("Wheels are off the ground, or the area is clear of people and obstacles. The R12 E-stop is in my hand.",
                        style = MaterialTheme.typography.bodyMedium)
                }
                OutlinedTextField(token, { if (it.length <= 128) token = it }, label = { Text("Rover command token") },
                    singleLine = true, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth().testTag("bench-token"))
                if (status.reportedStop) {
                    status.clearBlock?.let {
                        Text("Cannot clear E-stop: $it", color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("bench-clear-blocker"))
                    }
                    // The token stays typed, because the panel is still locked after the stop is cleared.
                    HoldToConfirm("Hold 2 seconds to clear E-stop", "bench-clear-estop",
                        enabled = status.clearBlock == null && wheelsOff && token.isNotEmpty()) { actions.clearStop(token) }
                } else HoldToConfirm("Hold 2 seconds to unlock", "bench-unlock", enabled = status.canUnlock && wheelsOff && token.isNotEmpty()) {
                    val entered = token
                    token = ""; wheelsOff = false
                    actions.unlock(entered)
                }
            } else {
                Text("Reported: ${if (status.reportedArmed) "ARMED" else "DISARMED"} · " +
                    if (status.reportedManual) "MANUAL" else "NOT MANUAL", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Disarm stays available whenever the panel is unlocked.
                    Button(actions.disarm, Modifier.heightIn(min = 48.dp).testTag("bench-disarm")) { Text("Disarm") }
                    if (status.reportedAuto) OutlinedButton(actions.takeControl,
                        Modifier.heightIn(min = 48.dp).testTag("bench-take-control"),
                        enabled = status.canTakeControl) { Text("Take app control") }
                    OutlinedButton(actions.arm, Modifier.heightIn(min = 48.dp).testTag("bench-arm"),
                        enabled = status.canArm) { Text(if (status.targetReady && !status.forMission) "Arm and start" else "Arm") }
                    OutlinedButton(actions.manualMode, Modifier.heightIn(min = 48.dp).testTag("bench-manual"),
                        enabled = !status.reportedManual) { Text("Manual mode") }
                    OutlinedButton(actions.lock, Modifier.heightIn(min = 48.dp).testTag("bench-lock")) { Text("Lock") }
                }
                status.driveBlock?.let {
                    Text("Cannot drive: ${it.text}.", style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.testTag("bench-blocker"))
                }
                Text("Manual speed while held: %.2f m/s (limit %.2f)".format(Locale.ROOT, speed, BENCH_MAX_SPEED_MPS),
                    style = MaterialTheme.typography.bodySmall)
                Slider(speed, { speed = it }, valueRange = 0.05f..BENCH_MAX_SPEED_MPS.toFloat(),
                    enabled = !status.driving, modifier = Modifier.testTag("bench-speed"))
                // Float-to-double rounding must not push the top of the slider past the limit.
                val forward = speed.toDouble().coerceAtMost(BENCH_MAX_SPEED_MPS)
                val turn = forward / BENCH_MAX_SPEED_MPS * BENCH_MAX_TURN_RADPS
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HoldToDrive("Forward", status.canDrive, forward, 0.0, actions)
                    HoldToDrive("Reverse", status.canDrive, -forward, 0.0, actions)
                    HoldToDrive("Left", status.canDrive, 0.0, turn, actions)
                    HoldToDrive("Right", status.canDrive, 0.0, -turn, actions)
                }
                HorizontalDivider()
                SelfDrivingSpeed(status, actions)
                HorizontalDivider()
                Text("Go to one point", style = MaterialTheme.typography.titleSmall)
                Text("The rover may keep turning its wheels until you tap Disarm. It does not avoid obstacles " +
                    "without its depth camera. Send the target before arming, then tap Arm and start; or arm in Manual mode first.",
                    style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(targetLat, { targetLat = it.take(16) }, label = { Text("Target latitude") },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("bench-target-lat"))
                OutlinedTextField(targetLon, { targetLon = it.take(16) }, label = { Text("Target longitude") },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("bench-target-lon"))
                status.goBlock?.takeIf { it.isNotEmpty() }?.let {
                    Text("Go to point is not ready: $it", style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.testTag("bench-go-blocker"))
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val lat = status.latitude
                    val lon = status.longitude
                    OutlinedButton({
                        if (lat != null && lon != null) {
                            // About 10 m north of where the rover reports it is.
                            targetLat = "%.7f".format(Locale.ROOT, lat + 10.0 / 111_320.0)
                            targetLon = "%.7f".format(Locale.ROOT, lon)
                        }
                    }, Modifier.heightIn(min = 48.dp).testTag("bench-target-fill"),
                        enabled = lat != null && lon != null) { Text("Fill 10 m north") }
                    Button({
                        val toLat = targetLat.trim().toDoubleOrNull()
                        val toLon = targetLon.trim().toDoubleOrNull()
                        if (toLat != null && toLon != null) actions.goTo(toLat, toLon)
                    }, Modifier.heightIn(min = 48.dp).testTag("bench-go"),
                        enabled = status.canGo && targetLat.trim().toDoubleOrNull() != null &&
                            targetLon.trim().toDoubleOrNull() != null) { Text("Go to point") }
                    Button(actions.disarm, Modifier.heightIn(min = 48.dp).testTag("bench-goal-stop")) {
                        Text("Stop (disarm)")
                    }
                }
                HorizontalDivider()
                MissionControls(status, actions, planName, planPoints)
            }
            Text("E-STOP here depends on Wi-Fi. In an emergency use the R12 E-stop or cut motor power.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The rover's own report of its target and mission. Nothing is shown for older rover software. */
@Composable
private fun RoverProgressLines(progress: RoverProgress) {
    val style = MaterialTheme.typography.bodyMedium
    val running = progress.mission?.state == "running"
    if (progress.blockedBy.isNotEmpty())
        Text("Self-driving is blocked: ${progress.blockedBy.joinToString(transform = ::roverReasonWords)}." +
            // The rover resumes by itself if the cause goes away within 30 seconds.
            if (running) " The mission is still running: the rover can move again without a tap." else "",
            color = if (running) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            style = style, modifier = Modifier.testTag("bench-blocked-by"))
    if (progress.goalState == "active" || progress.goalState == "arrived")
        Text(listOfNotNull("Target: ${roverWords(progress.goalState)}",
            progress.distanceM?.let { "%.1f m left".format(Locale.ROOT, it) }).joinToString(),
            style = style, modifier = Modifier.testTag("bench-goal-state"))
    progress.mission?.takeIf { it.state != "none" }?.let { mission ->
        Text(listOfNotNull(
            "Mission: ${roverReasonWords(mission.state ?: "not readable")}" +
                mission.reason?.takeIf { it.isNotEmpty() }?.let { " (${roverReasonWords(it)})" }.orEmpty(),
            if (mission.waypoint != null && mission.total != null) "point ${mission.waypoint} of ${mission.total}" else null,
            mission.toWaypointM?.let { "%.1f m to the point".format(Locale.ROOT, it) },
            mission.leftM?.let { "%.1f m left".format(Locale.ROOT, it) },
        ).joinToString(), style = style, modifier = Modifier.testTag("bench-mission"))
    }
}

/** Moving the slider sends nothing. Only the button does, so a stray touch cannot speed the rover up. */
@Composable
private fun SelfDrivingSpeed(status: RoverBenchStatus, actions: RoverBenchActions) {
    var chosen by remember { mutableFloatStateOf(AUTO_START_SPEED_MPS.toFloat()) }
    // A refused or unanswered change puts the slider back to the speed the rover did accept.
    LaunchedEffect(status.autoSpeedMps, status.speedPending) {
        if (!status.speedPending) status.autoSpeedMps?.let { chosen = it.toFloat() }
    }
    val rounded = (chosen * 100).roundToInt() / 100.0
    Text("Self-driving speed: ${status.autoSpeedMps?.let { "%.2f m/s".format(Locale.ROOT, it) } ?: "not confirmed yet"}",
        style = MaterialTheme.typography.titleSmall, modifier = Modifier.testTag("bench-auto-speed"))
    Text("Rover reports: set ${roverSetSpeedText(status.progress)}, GPS speed ${roverSpeedText(status.progress)}. " +
        "This applies to Go to point and missions, also while driving. It does not change manual driving.",
        style = MaterialTheme.typography.bodySmall)
    // 21 stops between the ends give steps of 0.05 m/s.
    Slider(chosen, { chosen = it }, valueRange = AUTO_MIN_SPEED_MPS.toFloat()..AUTO_MAX_SPEED_MPS.toFloat(), steps = 21,
        enabled = status.canSetSpeed, modifier = Modifier.testTag("bench-auto-speed-slider"))
    OutlinedButton({ actions.setSpeed(rounded) }, Modifier.heightIn(min = 48.dp).testTag("bench-auto-speed-set"),
        enabled = status.canSetSpeed) { Text("Set %.2f m/s".format(Locale.ROOT, rounded)) }
}

/** Upload, guided mode, arm and start are separate steps, in the order the rover needs. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MissionControls(status: RoverBenchStatus, actions: RoverBenchActions, planName: String,
    points: List<RoverPoint>) {
    val small = MaterialTheme.typography.bodySmall
    val button = Modifier.heightIn(min = 48.dp)
    val upload by rememberUpdatedState { actions.uploadMission(points) }
    Text("Heading and mission", style = MaterialTheme.typography.titleSmall)
    Text("Plan: ${planName.ifEmpty { "none" }}, ${points.size} points. It uses the self-driving speed above. " +
        "Keep this page open: leaving it disarms the rover and pauses the mission. It does not avoid obstacles " +
        "without its depth camera.", style = small)
    status.storedMission?.let {
        Text("Stored on the rover: ${it.points} points",
            style = small, modifier = Modifier.testTag("bench-mission-stored"))
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton({ upload() }, button.testTag("bench-mission-upload"),
            enabled = status.missionUploadBlock == null && points.isNotEmpty()) { Text("1. Upload plan") }
        OutlinedButton(actions.setUpMission, button.testTag("bench-mission-guided"),
            enabled = status.missionSetUpBlock == null) { Text("2. Set guided mode") }
        OutlinedButton(actions.arm, button.testTag("bench-mission-arm"),
            enabled = status.targetReady && status.forMission && status.canArm) { Text("3. Arm") }
        OutlinedButton(actions.checkMission, button.testTag("bench-mission-check")) { Text("Check stored mission") }
    }
    val heading = status.progress?.headingDrive
    Text("Heading: " + (if (status.progress?.headingSource == "gps_cog+gyro") "set from GPS" else "not set") +
        heading?.state?.takeIf { it != "idle" }?.let { state ->
            ". Heading drive ${roverReasonWords(state)}" + heading.reason?.let { ": ${roverReasonList(it)}" }.orEmpty() +
                (if (state == "running") heading.distanceM?.let { ", %.1f m".format(Locale.ROOT, it) }.orEmpty() else "")
        }.orEmpty(), style = small, modifier = Modifier.testTag("bench-heading"))
    Text("Setting the heading drives the rover straight ahead, about 2 m and up to 4 m, at its own speed of up to " +
        "0.60 m/s. It works only on the ground, with RTK fixed. Keep the way ahead clear. Needed after every rover " +
        "restart and compass calibration.", style = small)
    HoldToConfirm("4. Hold 2 seconds to drive and set the heading", "bench-heading-start",
        enabled = status.headingBlock == null) { actions.startHeading() }
    OutlinedButton(actions.cancelHeading, button.testTag("bench-heading-cancel")) { Text("Cancel heading drive") }
    val paused = status.progress?.mission?.state == "paused"
    // Separate call sites, so that a held finger cannot carry over from one to the other.
    if (paused) HoldToConfirm("5. Hold 2 seconds to resume", "bench-mission-resume",
        enabled = status.missionResumeBlock == null) { actions.resumeMission() }
    else HoldToConfirm("5. Hold 2 seconds to start from point 1", "bench-mission-start",
        enabled = status.missionStartBlock == null) { actions.startMission() }
    // The next step's own reason; the other steps are waiting for it.
    (if (status.forMission) (if (paused) status.missionResumeBlock else status.missionStartBlock) else status.missionSetUpBlock)
        ?.takeIf { it.isNotEmpty() && status.progress?.mission?.state != "running" }?.let {
            Text("Next step: $it", style = small, modifier = Modifier.testTag("bench-mission-blocker"))
        }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(actions.pauseMission, button.testTag("bench-mission-pause")) { Text("Pause") }
        Button(actions.abortMission, button.testTag("bench-mission-abort")) { Text("Abort") }
        Button(actions.disarm, button.testTag("bench-mission-disarm")) { Text("Stop (disarm)") }
    }
}

@Composable
private fun HoldToConfirm(label: String, tag: String, enabled: Boolean, onConfirm: () -> Unit) {
    val currentConfirm by rememberUpdatedState(onConfirm)
    var holding by remember { mutableStateOf(false) }
    HoldSurface(if (holding) "Keep holding…" else label, enabled,
        Modifier.fillMaxWidth().testTag(tag)) {
        awaitEachGesture {
            awaitFirstDown()
            holding = true
            try {
                // A timeout here means the finger stayed down for the whole period.
                val ended = withTimeoutOrNull(BENCH_UNLOCK_HOLD_MS) { waitForUpOrCancellation(); true }
                if (ended == null) currentConfirm()
            } finally { holding = false }
        }
    }
}

/** Dead-man control: lifting, sliding off, cancellation or removal all release it. */
@Composable
private fun HoldToDrive(label: String, enabled: Boolean, forwardMps: Double, turnRadps: Double,
    actions: RoverBenchActions) {
    val currentActions by rememberUpdatedState(actions)
    val currentMotion by rememberUpdatedState(forwardMps to turnRadps)
    HoldSurface(label, enabled, Modifier.testTag("bench-drive-$label")) {
        awaitEachGesture {
            awaitFirstDown()
            currentActions.hold(label, currentMotion.first, currentMotion.second)
            try { waitForUpOrCancellation() } finally { currentActions.release(label) }
        }
    }
}

@Composable
private fun HoldSurface(label: String, enabled: Boolean, modifier: Modifier,
    gestures: suspend androidx.compose.ui.input.pointer.PointerInputScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.heightIn(min = 56.dp).widthIn(min = 96.dp)
            .then(if (enabled) Modifier.pointerInput(Unit, block = gestures) else Modifier.semantics { disabled() }),
        shape = MaterialTheme.shapes.small,
        color = if (enabled) colors.primaryContainer else colors.surfaceVariant,
        contentColor = if (enabled) colors.onPrimaryContainer else colors.onSurfaceVariant.copy(alpha = 0.5f),
    ) {
        Box(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}
