package com.mamadrones.gcs.presentation.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mamadrones.gcs.data.transport.*
import com.mamadrones.gcs.presentation.components.*
import java.util.Locale

/** Operator actions only. The view model decides whether any of them may reach the rover. */
data class RoverCalibrationActions(
    val start: (token: String) -> Unit = {},
    val save: () -> Unit = {},
    val stepDone: () -> Unit = {},
    val skip: (allTilting: Boolean) -> Unit = {},
    val repeatSteps: () -> Unit = {},
    /** The token is used only for a calibration that this page did not start. */
    val cancel: (token: String) -> Unit = {},
    /** The page was closed or the app left the screen. */
    val leave: () -> Unit = {},
    val record: (CompassPoint) -> Unit = {},
    val clearCheck: () -> Unit = {},
)

@Composable
fun VehicleCalibrationScreen(state: RoverZenohUiState, status: RoverCalibrationStatus, check: HeadingCheck,
    actions: RoverCalibrationActions, phone: PhoneCompass = rememberPhoneCompass().value) = ScreenBody {
    val currentActions by rememberUpdatedState(actions)
    val owner = LocalLifecycleOwner.current
    // Plain remember on purpose: the token must not survive leaving this screen.
    var token by remember { mutableStateOf("") }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) { token = ""; currentActions.leave() }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer); currentActions.leave() }
    }
    val now = rememberZenohDisplayNow(state.sessionOpen)
    val report = currentZenohReport(state, now)
    ScreenHeader("Calibration", if (report == null) "No live report. Connect the rover to calibrate or check it."
        else "Sensor calibration and direction check. Keep motor power off for both.")
    SensorCalibrationCard(report != null, status, token, { token = it }, phone, actions)
    DirectionCheckCard(report?.imuHeadingDeg, report != null,
        status.phase == RoverCalibrationPhase.RUNNING || status.phase == RoverCalibrationPhase.SAVING, check, phone, actions)
}

@Composable
private fun CalibrationCard(title: String, tag: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth().testTag(tag), shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SensorCalibrationCard(live: Boolean, status: RoverCalibrationStatus, token: String, onToken: (String) -> Unit,
    phone: PhoneCompass, actions: RoverCalibrationActions) = CalibrationCard("Accelerometer and compass calibration", "calibration-compass") {
    if (live && !status.supported) {
        Text("Not available yet. The rover's software must be updated by the rover builder before the app can " +
            "calibrate the sensor. You can use the direction check below now.",
            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("calibration-unsupported"))
        return@CalibrationCard
    }
    val running = status.phase == RoverCalibrationPhase.RUNNING || status.phase == RoverCalibrationPhase.SAVING
    if (running) {
        if (status.own && status.phase == RoverCalibrationPhase.RUNNING) GuidedSteps(status, phone, actions)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            AccuracyMeter("Compass", status.accuracy, Modifier.weight(1f).testTag("calibration-accuracy"))
            if (status.accelAccuracy != null) AccuracyMeter("Accelerometer", status.accelAccuracy, Modifier.weight(1f))
        }
    } else Text("Go outdoors, away from cars, buildings and steel. Switch motor power off and disarm. " +
        "The sensor must already be fixed where it will stay. The app then guides you through 10 steps: level, on each " +
        "side, nose down, nose up, on its back, then north, east, south and west.", style = MaterialTheme.typography.bodyMedium)
    if (status.message.isNotEmpty()) Text(status.message, style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.primary, modifier = Modifier.testTag("calibration-message"))
    // Needed to start, or to cancel a calibration that this page did not start.
    if (!status.own) OutlinedTextField(token, { if (it.length <= 128) onToken(it) }, label = { Text("Rover command token") },
        singleLine = true, visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth().testTag("calibration-token"))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!running && !status.own) Button({ val entered = token; onToken(""); actions.start(entered) },
            Modifier.heightIn(min = 48.dp).testTag("calibration-start"),
            enabled = status.startBlock == null && token.isNotEmpty()) { Text("Start calibration") }
        if (running && status.own) Button(actions.save, Modifier.heightIn(min = 48.dp).testTag("calibration-save"),
            enabled = status.canSave) { Text("Save") }
        if (running || status.own) OutlinedButton({ val entered = token; onToken(""); actions.cancel(entered) },
            Modifier.heightIn(min = 48.dp).testTag("calibration-cancel"),
            enabled = !status.waiting && (status.own || token.isNotEmpty())) { Text("Cancel without saving") }
    }
    if (!running && !status.own) status.startBlock?.let {
        Text("Cannot start: $it.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
            modifier = Modifier.testTag("calibration-blocker"))
    }
    if (running && status.own) Text("Leaving this page cancels the calibration.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private fun stepInstruction(step: CalibrationStep): String = when (step) {
    CalibrationStep.LEVEL -> "Stand the rover on its wheels on level ground."
    CalibrationStep.LEFT_SIDE -> "Lay the rover on its left side."
    CalibrationStep.RIGHT_SIDE -> "Lay the rover on its right side."
    CalibrationStep.NOSE_DOWN -> "Tip the rover so its front points straight down."
    CalibrationStep.NOSE_UP -> "Tip the rover so its front points straight up."
    CalibrationStep.ON_BACK -> "Turn the rover upside down."
    CalibrationStep.NORTH -> "Put the rover back on its wheels. Turn it slowly until its front points north."
    CalibrationStep.EAST -> "Turn the rover slowly to the right until its front points east."
    CalibrationStep.SOUTH -> "Keep turning slowly to the right until its front points south."
    CalibrationStep.WEST -> "Keep turning slowly to the right until its front points west."
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GuidedSteps(status: RoverCalibrationStatus, phone: PhoneCompass, actions: RoverCalibrationActions) {
    val step = status.step
    if (step == null) {
        Text(if (status.canSave) "All steps are finished and the compass accuracy is High. Tap Save."
            else "All steps are finished. Keep turning the rover slowly in full circles until the compass accuracy is High.",
            style = MaterialTheme.typography.titleSmall, modifier = Modifier.testTag("calibration-step"))
        if (status.skipped.any { it.tilts }) Text("You skipped some positions, so the accelerometer may be less accurate.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
        OutlinedButton(actions.repeatSteps, Modifier.heightIn(min = 48.dp).testTag("calibration-repeat")) { Text("Repeat the steps") }
        return
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        if (step.ordinal < CalibrationStep.NORTH.ordinal) RoverPositionPicture(step)
        else CompassDial("Phone compass", phone.headingDeg, if (phone.available) "Waiting" else "Not in this phone", "calibration-step-compass")
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Step ${step.ordinal + 1} of ${CalibrationStep.entries.size}", style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(step.label, style = MaterialTheme.typography.titleLarge, modifier = Modifier.testTag("calibration-step"))
            Text(stepInstruction(step), style = MaterialTheme.typography.bodyMedium)
            if (step.tilts) Text("Only do this if you can hold the rover safely. Get help to lift it, and keep the battery secured.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
            Text(when {
                status.inPosition -> "Position found. Hold still."
                status.checksPosition -> "The app moves to the next step when the rover is in position and still."
                else -> "Hold still for 2 seconds, then tap Done."
            }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("calibration-position"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!status.checksPosition) Button(actions.stepDone, Modifier.heightIn(min = 48.dp).testTag("calibration-done")) { Text("Done") }
                OutlinedButton({ actions.skip(false) }, Modifier.heightIn(min = 48.dp).testTag("calibration-skip")) { Text("Skip") }
                if (step.tilts) TextButton({ actions.skip(true) }, Modifier.heightIn(min = 48.dp).testTag("calibration-skip-tilting")) {
                    Text("Skip all tilting")
                }
            }
        }
    }
    LinearProgressIndicator({ (status.done.size + status.skipped.size) / CalibrationStep.entries.size.toFloat() }, Modifier.fillMaxWidth())
}

internal fun compassAccuracyName(accuracy: Int?): String = when (accuracy) {
    0 -> "Unreliable"
    1 -> "Low"
    2 -> "Medium"
    3 -> "High"
    else -> "Not reported"
}

@Composable
private fun AccuracyMeter(name: String, accuracy: Int?, modifier: Modifier) {
    val color = toneColor(when (accuracy) {
        null -> StatusTone.NEUTRAL
        0 -> StatusTone.BAD
        CALIBRATION_GOOD_ACCURACY -> StatusTone.GOOD
        else -> StatusTone.CAUTION
    })
    Column(modifier.semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("$name accuracy: ${compassAccuracyName(accuracy)}" + (accuracy?.let { " ($it of 3)" } ?: ""),
            style = MaterialTheme.typography.titleSmall)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (step in 1..3) Surface(Modifier.weight(1f).height(10.dp), shape = MaterialTheme.shapes.small,
                color = if ((accuracy ?: 0) >= step) color else MaterialTheme.colorScheme.surfaceContainerHigh) {}
        }
    }
}

@Composable
private fun DirectionCheckCard(heading: Double?, live: Boolean, calibrating: Boolean, check: HeadingCheck,
    phone: PhoneCompass, actions: RoverCalibrationActions) = CalibrationCard("Direction check", "calibration-check") {
    Text("Stand a few steps away from the rover and hold the phone flat. Point the top of the screen the same way as " +
        "the front of the rover. Turn the rover until the phone shows North, wait 5 seconds, then tap North. " +
        "Do the same for East, South and West. This sends nothing to the rover.",
        style = MaterialTheme.typography.bodyMedium)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CompassDial("Phone compass", phone.headingDeg, if (phone.available) "Waiting for the sensor" else "No compass in this phone",
            "phone-compass", Modifier.weight(1f))
        CompassDial("Rover heading", heading, if (live) "Not reported" else "No live report",
            "calibration-heading", Modifier.weight(1f))
    }
    val warning = when {
        !phone.available -> "Use a separate compass, held away from the rover."
        phone.headingDeg == null -> null
        phone.poor -> "The phone compass is not accurate now. Move the phone in a figure 8 until this message goes away."
        !phone.flat -> "Hold the phone flat."
        else -> null
    }
    // Keeps its line when empty so that the buttons below do not jump under a finger.
    Text(warning.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary,
        modifier = Modifier.testTag("phone-compass-warning"))
    AdaptiveGrid(CompassPoint.entries, minCell = 130) { point, modifier ->
        val error = check.error(point)
        Surface({ actions.record(point) }, modifier.heightIn(min = 72.dp).testTag("calibration-${point.name.lowercase(Locale.ROOT)}"),
            enabled = heading != null && !calibrating, shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("${point.label} · ${point.degrees.toInt()}°", style = MaterialTheme.typography.titleSmall)
                Text(check.readings[point]?.let { "Read ${degrees(it)}" } ?: "Tap to record", style = MaterialTheme.typography.bodySmall)
                if (error != null) Text("Error %+.1f°".format(Locale.ROOT, error), style = MaterialTheme.typography.labelLarge,
                    color = toneColor(if (kotlin.math.abs(error) <= HeadingCheck.HEADING_LIMIT_DEG) StatusTone.GOOD else StatusTone.BAD))
            }
        }
    }
    val limit = HeadingCheck.HEADING_LIMIT_DEG.toInt()
    val worst = check.worst?.let(::degrees) ?: ""
    when (check.verdict) {
        HeadingVerdict.INCOMPLETE -> null
        HeadingVerdict.GOOD -> StatusItem("heading", "Result", "Passed", StatusTone.GOOD,
            "Every direction is within $limit°. The largest error is $worst.")
        HeadingVerdict.SAME_OFFSET -> StatusItem("heading", "Result", "Failed: the same error in every direction", StatusTone.BAD,
            "The largest error is $worst. The sensor may be mounted turned, or north was not found correctly. " +
                "Check north first, then ask the rover builder. Do not use Go to point.")
        HeadingVerdict.UNEVEN -> StatusItem("heading", "Result", "Failed: a different error in each direction", StatusTone.BAD,
            "The largest error is $worst. Metal, motors or the battery may be disturbing the compass. " +
                "Move the sensor away from them and calibrate. Do not use Go to point.")
    }?.let { StatusCard(it, Modifier.fillMaxWidth()) }
    if (check.readings.isNotEmpty()) TextButton(actions.clearCheck, Modifier.heightIn(min = 48.dp).testTag("calibration-clear")) {
        Text("Clear readings")
    }
}

private fun degrees(value: Double) = "%.1f°".format(Locale.ROOT, value)
