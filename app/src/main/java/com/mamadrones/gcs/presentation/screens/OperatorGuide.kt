package com.mamadrones.gcs.presentation.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mamadrones.gcs.data.transport.RoverBenchBlock
import com.mamadrones.gcs.data.transport.RoverBenchStatus
import com.mamadrones.gcs.data.transport.RoverPoint
import com.mamadrones.gcs.data.transport.roverModeName
import com.mamadrones.gcs.data.transport.roverReasonList
import com.mamadrones.gcs.data.transport.roverReasonWords
import com.mamadrones.gcs.presentation.components.*
import java.util.Locale

enum class GuideStep(val title: String) {
    CONNECT("Connect"), SENSORS("Check sensors"), HEADING("Set heading"), PLAN("Plan"), DRIVE("Drive")
}

/** One condition of a step. [help] says what to do while it is red. */
internal data class GuideCheck(val label: String, val ok: Boolean, val help: String, val manual: Boolean = false)

/**
 * What each step needs. Display and navigation only: [RoverBenchStatus] comes from the class that
 * decides what may really be sent, and it checks its own conditions again.
 */
internal fun guideChecks(step: GuideStep, bench: RoverBenchStatus, sessionOpen: Boolean,
    plan: List<RoverPoint>): List<GuideCheck> = when (step) {
    GuideStep.CONNECT -> {
        val fresh = sessionOpen && bench.linkBlock != RoverBenchBlock.NO_REPORT && bench.linkBlock != RoverBenchBlock.STALE_REPORT
        val connected = GuideCheck("Connected", fresh, when {
            !sessionOpen -> "Connect to the rover."
            bench.linkBlock == RoverBenchBlock.STALE_REPORT -> "Connection lost. Move closer to the router and wait."
            else -> "Waiting for the rover's first message."
        })
        // Without a fresh report the other conditions are unknown, not wrong.
        if (!fresh) listOf(connected) else listOf(
            connected,
            GuideCheck("App has control", bench.controlOwner == "app_only", when (bench.controlOwner) {
                "r12_only" -> "The remote has control. Turn Button A on the remote off."
                "auto" -> "Enter the token below, then tap Take app control."
                else -> "The rover does not report who has control."
            }),
            GuideCheck("No E-stop", !bench.reportedStop, "The rover is in E-stop. Make the area safe, then clear it."),
            // The later steps arm the rover from this app. Only an arming from elsewhere is a problem.
            GuideCheck(if (bench.armedHere) "Armed by this app" else "Disarmed", !bench.reportedArmed || bench.armedHere, when {
                bench.controlOwner == "r12_only" -> "The rover is armed. Move switch F on the remote to the middle."
                bench.canDisarm -> "The rover is armed. Tap DISARM."
                else -> "The rover is armed. Unlock below, then tap DISARM."
            }),
            GuideCheck("App controls unlocked", bench.unlocked, "Enter the rover command token below."),
        )
    }
    GuideStep.SENSORS -> listOf(
        GuideCheck("Motor controller (ESP32)", bench.esp32Ok, "Cut motor power, then check the USB cable.", manual = true),
        GuideCheck("Remote (R12)", bench.remoteOk, "Switch the remote on. It must always stay on.", manual = true),
        GuideCheck("Motion sensor (IMU)", bench.imuOk, "Ask the rover builder to check the sensor."),
        GuideCheck("GPS (RTK float or fixed)", bench.gpsOk, "Move to open sky and start the GPS corrections."),
    )
    GuideStep.HEADING -> listOf(
        GuideCheck("Heading ready", bench.progress?.headingUsable == true, "The rover does not know which way it points yet."),
    )
    GuideStep.PLAN -> listOf(
        GuideCheck("Plan has points", plan.isNotEmpty() || bench.storedMission != null, "Put points on the map."),
        GuideCheck("Plan stored on the rover", bench.storedMissionBlock == null &&
            bench.progress?.mission?.state in setOf("ready", "running", "paused", "complete", "aborted"),
            bench.storedMissionBlock?.takeIf { it.isNotEmpty() } ?: "Upload the plan."),
        GuideCheck("Rover has the latest plan", bench.storedRoute == null || bench.storedRoute == plan,
            "You changed the plan after the upload. Upload it again."),
    )
    GuideStep.DRIVE -> emptyList()
}

/** The first step that is not green. Later steps stay closed. */
internal fun guideReached(bench: RoverBenchStatus, sessionOpen: Boolean, plan: List<RoverPoint>): GuideStep =
    GuideStep.entries.first { step -> step == GuideStep.DRIVE || guideChecks(step, bench, sessionOpen, plan).any { !it.ok } }

/** While this app has the rover armed the open step stays, so that its stop buttons cannot disappear. */
internal fun guideShown(chosen: GuideStep, reached: GuideStep, bench: RoverBenchStatus): GuideStep =
    if (bench.armedHere) chosen else minOf(chosen, reached)

@Composable
fun OperatorGuideScreen(bench: RoverBenchStatus, actions: RoverBenchActions, sessionOpen: Boolean,
    planName: String, plan: List<RoverPoint>, onNavigate: (String) -> Unit, modifier: Modifier = Modifier) {
    var chosen by rememberSaveable { mutableStateOf(GuideStep.CONNECT) }
    val reached = guideReached(bench, sessionOpen, plan)
    val shown = guideShown(chosen, reached, bench)
    val choose: (GuideStep) -> Unit = { chosen = it }
    BoxWithConstraints(modifier.fillMaxSize()) {
        if (maxWidth >= 600.dp) Row(Modifier.fillMaxSize()) {
            Column(Modifier.width(200.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                GuideStep.entries.forEach { GuideStepButton(it, shown, reached, Modifier.fillMaxWidth(), choose) }
            }
            VerticalDivider()
            GuideContent(shown, reached, bench, actions, sessionOpen, planName, plan, onNavigate, choose, Modifier.weight(1f))
        } else Column(Modifier.fillMaxSize()) {
            Text("Step ${shown.ordinal + 1} of 5", Modifier.padding(start = 16.dp, top = 8.dp), style = MaterialTheme.typography.labelLarge)
            GuideContent(shown, reached, bench, actions, sessionOpen, planName, plan, onNavigate, choose, Modifier.weight(1f))
        }
    }
}

@Composable
private fun GuideStepButton(step: GuideStep, shown: GuideStep, reached: GuideStep, modifier: Modifier, onChoose: (GuideStep) -> Unit) {
    val open = step <= reached
    val colors = MaterialTheme.colorScheme
    Surface({ onChoose(step) }, modifier.heightIn(min = 44.dp).testTag("guide-step-${step.ordinal + 1}")
        .semantics { selected = step == shown }, enabled = open, shape = MaterialTheme.shapes.small,
        color = if (step == shown) colors.primaryContainer else colors.surface,
        contentColor = if (step == shown) colors.onPrimaryContainer else colors.onSurface.copy(alpha = if (open) 1f else 0.5f)) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ToneMark(if (step < reached) StatusTone.GOOD else StatusTone.NEUTRAL)
            Text("${step.ordinal + 1}. ${step.title}", style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun GuideContent(step: GuideStep, reached: GuideStep, bench: RoverBenchStatus, actions: RoverBenchActions,
    sessionOpen: Boolean, planName: String, plan: List<RoverPoint>, onNavigate: (String) -> Unit,
    onChoose: (GuideStep) -> Unit, modifier: Modifier) {
    // A new step starts at its top.
    key(step) {
        ScreenBody(modifier.testTag("guide-content")) {
            Text("${step.ordinal + 1}. ${step.title}", style = MaterialTheme.typography.titleLarge)
            if (reached < step) Text("Step ${reached.ordinal + 1}, ${reached.title}, is no longer OK: " +
                guideChecks(reached, bench, sessionOpen, plan).first { !it.ok }.help,
                color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("guide-warning"))
            AdaptiveGrid(guideChecks(step, bench, sessionOpen, plan), minCell = 250, maxColumns = 2) { check, cell -> GuideCheckRow(check, cell) }
            if (sessionOpen) {
                Text(bench.message, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("guide-message"))
                bench.refusal?.let {
                    Text("The rover refused $it", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
            when (step) {
                GuideStep.CONNECT -> ConnectStep(bench, actions, sessionOpen, onNavigate)
                GuideStep.SENSORS -> SensorsStep(bench, onNavigate)
                GuideStep.HEADING -> HeadingStep(bench, actions, ready = reached >= step)
                GuideStep.PLAN -> PlanStep(bench, actions, planName, plan, onNavigate)
                GuideStep.DRIVE -> DriveStep(bench, actions, ready = reached == step)
            }
            if (step != GuideStep.DRIVE) Button({ onChoose(GuideStep.entries[step.ordinal + 1]) },
                Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("guide-next"),
                enabled = reached > step && !bench.armedHere) { Text("Next: ${GuideStep.entries[step.ordinal + 1].title}") }
        }
    }
}

@Composable
private fun GuideCheckRow(check: GuideCheck, modifier: Modifier) {
    Row(modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ToneMark(if (check.ok) StatusTone.GOOD else StatusTone.BAD)
        Column {
            Text(check.label, style = MaterialTheme.typography.titleSmall)
            if (!check.ok) Text(check.help, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun ConnectStep(bench: RoverBenchStatus, actions: RoverBenchActions, sessionOpen: Boolean, onNavigate: (String) -> Unit) {
    if (!sessionOpen) {
        Button({ onNavigate("rover-zenoh") }, Modifier.heightIn(min = 48.dp).testTag("guide-connect")) { Text("Connect to the rover") }
        return
    }
    if (!bench.unlocked) BenchUnlockControls(bench, actions)
    else if (bench.reportedAuto) OutlinedButton(actions.takeControl, Modifier.heightIn(min = 48.dp).testTag("guide-take-control"),
        enabled = bench.canTakeControl) { Text("Take app control") }
}

@Composable
private fun SensorsStep(bench: RoverBenchStatus, onNavigate: (String) -> Unit) {
    Text("The first two are enough to drive by hand. A mission needs all four. The depth camera is not needed.",
        style = MaterialTheme.typography.bodyMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton({ onNavigate("ntrip-caster") }, Modifier.heightIn(min = 48.dp).testTag("guide-corrections")) { Text("GPS corrections") }
        OutlinedButton({ onNavigate("control") }, Modifier.heightIn(min = 48.dp).testTag("guide-manual"),
            enabled = bench.esp32Ok && bench.remoteOk) { Text("Drive by hand") }
    }
}

/** Guided mode and arm are separate taps, in the order the rover needs. */
@Composable
private fun GuidedAndArm(bench: RoverBenchStatus, actions: RoverBenchActions, ready: Boolean, prefix: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(actions.setUpMission, Modifier.heightIn(min = 48.dp).testTag("$prefix-guided"),
            enabled = ready && bench.missionSetUpBlock == null) { Text("Set guided mode") }
        OutlinedButton(actions.arm, Modifier.heightIn(min = 48.dp).testTag("$prefix-arm"),
            enabled = ready && bench.targetReady && bench.forMission && bench.canArm) { Text("Arm") }
    }
}

@Composable
private fun NextReason(reason: String?, tag: String) {
    reason?.takeIf { it.isNotEmpty() }?.let {
        Text("Next: $it", style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag(tag))
    }
}

@Composable
private fun HeadingStep(bench: RoverBenchStatus, actions: RoverBenchActions, ready: Boolean) {
    val drive = bench.progress?.headingDrive
    val running = drive?.state == "running"
    if (!running) Text("The rover drives straight ahead by itself, about 2 m and up to 4 m, at up to 0.60 m/s. The app cannot " +
        "change this speed. It works only on the ground, with RTK fixed. Keep the way ahead clear. " +
        "The app asks the rover to disarm when the heading is set.", style = MaterialTheme.typography.bodyMedium)
    drive?.state?.takeIf { it != "idle" }?.let { state ->
        Text("Heading drive ${roverReasonWords(state)}" + drive.reason?.let { ": ${roverReasonList(it)}" }.orEmpty() +
            (if (state == "running") drive.distanceM?.let { ", %.1f m".format(Locale.ROOT, it) }.orEmpty() else ""),
            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("bench-heading"))
    }
    // First while it moves, so that no scrolling is needed to stop it.
    if (running) Button(actions.cancelHeading, Modifier.heightIn(min = 56.dp).testTag("bench-heading-cancel"),
        enabled = bench.unlocked) { Text("Cancel heading drive") }
    GuidedAndArm(bench, actions, ready, "bench-heading")
    HoldToConfirm("Hold 2 seconds to drive and set the heading", "bench-heading-start",
        enabled = ready && bench.headingBlock == null) { actions.startHeading() }
    NextReason((if (bench.forMission) bench.headingBlock else bench.missionSetUpBlock)
        .takeUnless { running }, "bench-heading-blocker")
    if (!running) OutlinedButton(actions.cancelHeading, Modifier.heightIn(min = 48.dp).testTag("bench-heading-cancel"),
        enabled = bench.unlocked) { Text("Cancel heading drive") }
}

@Composable
private fun PlanStep(bench: RoverBenchStatus, actions: RoverBenchActions, planName: String, plan: List<RoverPoint>,
    onNavigate: (String) -> Unit) {
    Text("Plan on this phone: ${planName.ifEmpty { "none" }}, ${plan.size} points." +
        bench.storedMission?.let { " Stored on the rover: ${it.points} points." }.orEmpty(),
        style = MaterialTheme.typography.bodyMedium)
    Button({ onNavigate("mission") }, Modifier.heightIn(min = 48.dp).testTag("guide-open-plan")) { Text("Put points on the map") }
    SelfDrivingSpeed(bench, actions)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button({ actions.uploadMission(plan) }, Modifier.heightIn(min = 48.dp).testTag("bench-mission-upload"),
            enabled = bench.missionUploadBlock == null && plan.isNotEmpty()) { Text("Upload to the rover") }
        OutlinedButton(actions.checkMission, Modifier.heightIn(min = 48.dp).testTag("bench-mission-check")) { Text("Check stored mission") }
    }
    NextReason(bench.missionUploadBlock, "bench-upload-blocker")
}

@Composable
private fun DriveStep(bench: RoverBenchStatus, actions: RoverBenchActions, ready: Boolean) {
    val mission = bench.progress?.mission?.state
    val paused = mission == "paused"
    val running = mission == "running"
    // First while it moves, so that no scrolling is needed to stop it.
    if (running) MissionStops(bench, actions)
    bench.progress?.let { RoverProgressLines(it) }
    Text("The rover does not see obstacles. Keep the route clear and the remote in your hand. " +
        "The app asks the rover to disarm when the mission is complete.", style = MaterialTheme.typography.bodyMedium)
    GuidedAndArm(bench, actions, ready, "bench-mission")
    // Separate call sites, so that a held finger cannot carry over from one to the other.
    if (paused) HoldToConfirm("Hold 2 seconds to resume", "bench-mission-resume",
        enabled = ready && bench.missionResumeBlock == null) { actions.resumeMission() }
    else HoldToConfirm("Hold 2 seconds to start from point 1", "bench-mission-start",
        enabled = ready && bench.missionStartBlock == null) { actions.startMission() }
    NextReason((if (!bench.forMission) bench.missionSetUpBlock else if (paused) bench.missionResumeBlock else bench.missionStartBlock)
        .takeUnless { running }, "bench-mission-blocker")
    if (!running) MissionStops(bench, actions)
}

@Composable
private fun MissionStops(bench: RoverBenchStatus, actions: RoverBenchActions) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(actions.pauseMission, Modifier.heightIn(min = 56.dp).testTag("bench-mission-pause"), enabled = bench.unlocked) { Text("Pause") }
        Button(actions.abortMission, Modifier.heightIn(min = 56.dp).testTag("bench-mission-abort"), enabled = bench.unlocked) { Text("Abort") }
    }
}

/** On every page. The state shown is the rover's own last fresh report. */
@Composable
fun RoverSafetyBar(bench: RoverBenchStatus, actions: RoverBenchActions, sessionOpen: Boolean, onEnterToken: () -> Unit,
    modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val canStop = bench.canStop || roverTokenSaved()
    val lost = sessionOpen && bench.linkBlock == RoverBenchBlock.STALE_REPORT
    val alarm = bench.reportedArmed || bench.reportedStop || lost
    Surface(modifier, color = if (alarm) colors.errorContainer else colors.surfaceContainerLow,
        contentColor = if (alarm) colors.onErrorContainer else colors.onSurfaceVariant) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Without a token nothing can be sent, so the tap leads to where it is entered.
            Button({ actions.emergencyStop(""); if (!canStop) onEnterToken() }, Modifier.heightIn(min = 48.dp).testTag("safety-estop"),
                enabled = sessionOpen, colors = ButtonDefaults.buttonColors(containerColor = colors.error, contentColor = colors.onError)) {
                Text("E-STOP")
            }
            FilledTonalButton(actions.disarm, Modifier.heightIn(min = 48.dp).testTag("safety-disarm"),
                enabled = sessionOpen && bench.canDisarm && bench.controlOwner != "r12_only") { Text("DISARM") }
            Column(Modifier.weight(1f)) {
                Text(safetyBarText(bench, sessionOpen), style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.testTag("safety-state"))
                Text(if (sessionOpen && bench.controlOwner == "r12_only") "To disarm: move switch F on the remote to the middle"
                    else "In an emergency use the R12 E-stop or cut motor power",
                    style = MaterialTheme.typography.labelSmall, modifier = Modifier.testTag("station-safety-status"))
            }
        }
    }
}

internal fun safetyBarText(bench: RoverBenchStatus, sessionOpen: Boolean): String = when {
    !sessionOpen -> "Not connected to the rover"
    bench.linkBlock == RoverBenchBlock.STALE_REPORT -> "Connection lost"
    bench.linkBlock == RoverBenchBlock.NO_REPORT -> "Waiting for the rover"
    else -> listOf(
        if (bench.reportedStop) "E-STOP" else if (bench.reportedArmed) "ARMED" else "DISARMED",
        "Mode: ${bench.mode?.let(::roverModeName) ?: "unknown"}",
        "Control: " + when (bench.controlOwner) { "app_only" -> "app"; "r12_only" -> "remote"; "auto" -> "not chosen"; else -> "unknown" },
    ).joinToString(" · ")
}
