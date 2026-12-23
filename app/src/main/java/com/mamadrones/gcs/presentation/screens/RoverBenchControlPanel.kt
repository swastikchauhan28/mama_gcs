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
import com.mamadrones.gcs.data.transport.BENCH_MAX_SPEED_MPS
import com.mamadrones.gcs.data.transport.BENCH_MAX_TURN_RADPS
import com.mamadrones.gcs.data.transport.RoverBenchStatus
import java.util.Locale

const val BENCH_UNLOCK_HOLD_MS = 2_000L

/** Operator actions only. The view model decides whether any of them may reach the rover. */
data class RoverBenchActions(
    val unlock: (String) -> Unit = {},
    val lock: () -> Unit = {},
    /** The token is used only while locked. */
    val emergencyStop: (String) -> Unit = {},
    /** The panel was closed or paused. */
    val leave: () -> Unit = {},
    val takeControl: () -> Unit = {},
    val arm: () -> Unit = {},
    val disarm: () -> Unit = {},
    val manualMode: () -> Unit = {},
    val goTo: (latitude: Double, longitude: Double, speedMps: Double) -> Unit = { _, _, _ -> },
    val hold: (id: String, forwardMps: Double, turnRadps: Double) -> Unit = { _, _, _ -> },
    val release: (id: String) -> Unit = {},
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoverBenchControlPanel(status: RoverBenchStatus, actions: RoverBenchActions, modifier: Modifier = Modifier) {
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
            if (!status.unlocked) {
                status.linkBlock?.takeUnless { status.reportedAuto }?.let {
                    Text("Cannot unlock: ${it.text}.", color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("bench-blocker"))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(wheelsOff, { wheelsOff = it }, Modifier.testTag("bench-wheels-off"))
                    Text("Wheels are off the ground and the R12 E-stop is in my hand.",
                        style = MaterialTheme.typography.bodyMedium)
                }
                OutlinedTextField(token, { if (it.length <= 128) token = it }, label = { Text("Rover command token") },
                    singleLine = true, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth().testTag("bench-token"))
                HoldToUnlock(enabled = status.canUnlock && wheelsOff && token.isNotEmpty()) {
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
                        enabled = status.canArm) { Text("Arm") }
                    OutlinedButton(actions.manualMode, Modifier.heightIn(min = 48.dp).testTag("bench-manual"),
                        enabled = !status.reportedManual) { Text("Manual mode") }
                    OutlinedButton(actions.lock, Modifier.heightIn(min = 48.dp).testTag("bench-lock")) { Text("Lock") }
                }
                status.driveBlock?.let {
                    Text("Cannot drive: ${it.text}.", style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.testTag("bench-blocker"))
                }
                Text("Speed while held: %.2f m/s (limit %.2f)".format(Locale.ROOT, speed, BENCH_MAX_SPEED_MPS),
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
                Text("Go to one point (wheels up)", style = MaterialTheme.typography.titleSmall)
                Text("The rover may keep turning its wheels until you tap Disarm. It does not avoid obstacles " +
                    "without its depth camera, and it holds still without an RTK position.",
                    style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(targetLat, { targetLat = it.take(16) }, label = { Text("Target latitude") },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("bench-target-lat"))
                OutlinedTextField(targetLon, { targetLon = it.take(16) }, label = { Text("Target longitude") },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("bench-target-lon"))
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
                        if (toLat != null && toLon != null) actions.goTo(toLat, toLon, forward)
                    }, Modifier.heightIn(min = 48.dp).testTag("bench-go"),
                        enabled = status.canGo && targetLat.trim().toDoubleOrNull() != null &&
                            targetLon.trim().toDoubleOrNull() != null) { Text("Go to point") }
                    Button(actions.disarm, Modifier.heightIn(min = 48.dp).testTag("bench-goal-stop")) {
                        Text("Stop (disarm)")
                    }
                }
            }
            Text("E-STOP here depends on Wi-Fi. In an emergency use the R12 E-stop or cut motor power.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HoldToUnlock(enabled: Boolean, onUnlock: () -> Unit) {
    val currentUnlock by rememberUpdatedState(onUnlock)
    var holding by remember { mutableStateOf(false) }
    HoldSurface(if (holding) "Keep holding…" else "Hold 2 seconds to unlock", enabled,
        Modifier.fillMaxWidth().testTag("bench-unlock")) {
        awaitEachGesture {
            awaitFirstDown()
            holding = true
            try {
                // A timeout here means the finger stayed down for the whole period.
                val ended = withTimeoutOrNull(BENCH_UNLOCK_HOLD_MS) { waitForUpOrCancellation(); true }
                if (ended == null) currentUnlock()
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
