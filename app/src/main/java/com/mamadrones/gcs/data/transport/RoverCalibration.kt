package com.mamadrones.gcs.data.transport

import java.util.UUID
import kotlin.math.abs
import kotlin.math.sqrt

enum class RoverCalibrationPhase { IDLE, RUNNING, SAVING, SAVED, FAILED }

/**
 * The rover's own `calibration` report. [accuracy] is the BNO-085 magnetic accuracy:
 * 0 unreliable, 1 low, 2 medium, 3 high; null when the rover does not know it.
 */
data class RoverCalibrationReport(val phase: RoverCalibrationPhase, val accuracy: Int?,
    /** Accelerometer accuracy on the same scale. Optional. */
    val accelAccuracy: Int? = null,
    /** Measured acceleration in m/s2 as x forward, y left, z up. Level and still is about 0, 0, 9.8. Optional. */
    val accel: List<Double>? = null)

/**
 * The guided steps, in Mission Planner's order: six ways up for the accelerometer, then one turn for
 * the compass. [up] is the direction that points to the sky in the rover's own x forward, y left,
 * z up axes; it is null for the compass steps, where the rover stays level.
 */
enum class CalibrationStep(val label: String, internal val up: List<Double>?) {
    LEVEL("Level", listOf(0.0, 0.0, 1.0)),
    LEFT_SIDE("On its left side", listOf(0.0, -1.0, 0.0)),
    RIGHT_SIDE("On its right side", listOf(0.0, 1.0, 0.0)),
    NOSE_DOWN("Nose down", listOf(-1.0, 0.0, 0.0)),
    NOSE_UP("Nose up", listOf(1.0, 0.0, 0.0)),
    ON_BACK("On its back", listOf(0.0, 0.0, -1.0)),
    NORTH("Nose to north", null),
    EAST("Nose to east", null),
    SOUTH("Nose to south", null),
    WEST("Nose to west", null);

    val tilts: Boolean get() = up != null && this != LEVEL

    /** True when the reading is close to 1 g, so the rover is not being moved, and this side is up. */
    internal fun matches(accel: List<Double>): Boolean {
        val target = up ?: return false
        val size = sqrt(accel.sumOf { it * it })
        if (accel.size != 3 || size !in 8.3..11.3) return false
        return accel.indices.sumOf { accel[it] * target[it] } / size >= POSITION_COSINE
    }

    private companion object { const val POSITION_COSINE = 0.9 } // About 25 degrees.
}

/** The accuracy the rover must report before the app offers to save. */
const val CALIBRATION_GOOD_ACCURACY = 3

data class RoverCalibrationStatus(
    /** False until the rover sends a `calibration` report: older rover software has no such command. */
    val supported: Boolean = false,
    val phase: RoverCalibrationPhase = RoverCalibrationPhase.IDLE,
    val accuracy: Int? = null,
    /** Why a new calibration cannot start now; null when it may. */
    val startBlock: String? = "No rover telemetry",
    /** This page started the calibration that is running, so it can save or cancel without the token. */
    val own: Boolean = false,
    val waiting: Boolean = false,
    val canSave: Boolean = false,
    val accelAccuracy: Int? = null,
    /** The guided step to do now; null when every step was done or skipped. */
    val step: CalibrationStep? = CalibrationStep.LEVEL,
    val done: Set<CalibrationStep> = emptySet(),
    val skipped: Set<CalibrationStep> = emptySet(),
    /** The rover reports how it is standing, so the app checks the position instead of the operator. */
    val checksPosition: Boolean = false,
    val inPosition: Boolean = false,
    val message: String = "",
)

/**
 * Compass calibration requests. This class decides what may be sent; it opens no connection itself.
 *
 * Invariants:
 * - It can send only `cmd/calibrate`. It never arms, moves, disarms or changes the mode.
 * - Start needs a tap, a fresh report, a disarmed rover without an E-stop, and a rover that reports
 *   calibration support. The rover must check the same things itself.
 * - Success is shown only when telemetry confirms it. A reply alone never does.
 * - Save is offered only after every guided step was done or skipped. The steps are guidance: they
 *   send nothing, and the rover alone decides how accurate its sensor is.
 * - A started calibration is cancelled when the page closes, the rover arms or stops, or the start
 *   was not confirmed. A cancel never saves, so the old calibration stays on the sensor.
 *
 * Callers must serialize access and send the returned commands in order.
 */
internal class RoverCalibration(private val requestPrefix: String = "cal-" + UUID.randomUUID().toString().take(8)) {
    private enum class Step { NONE, STARTING, RUNNING, SAVING, CANCELLING }

    private var step = Step.NONE
    private var token: String? = null
    private var stepAtMs = 0L
    private var lastSentMs = 0L
    private var sequence = 0L
    private var requestId = ""
    private var message = ""
    private var report: RoverCalibrationReport? = null
    private var receivedAtMs: Long? = null
    private var armed = false
    private var estop = false
    private val done = mutableSetOf<CalibrationStep>()
    private val skipped = mutableSetOf<CalibrationStep>()
    private var inPositionSinceMs: Long? = null

    private val guided: CalibrationStep? get() = CalibrationStep.entries.firstOrNull { it !in done && it !in skipped }

    fun status(nowMs: Long): RoverCalibrationStatus {
        val current = report.takeIf { fresh(nowMs) }
        return RoverCalibrationStatus(
            supported = current != null,
            phase = current?.phase ?: RoverCalibrationPhase.IDLE,
            accuracy = current?.accuracy,
            startBlock = startBlock(nowMs),
            own = token != null,
            waiting = step != Step.NONE && step != Step.RUNNING,
            canSave = saveAllowed(nowMs),
            accelAccuracy = current?.accelAccuracy,
            step = guided,
            done = done.toSet(),
            skipped = skipped.toSet(),
            checksPosition = current?.accel != null && guided?.up != null,
            inPosition = current != null && inPositionSinceMs != null,
            message = message,
        )
    }

    fun observe(value: RoverZenohTelemetry, atMs: Long, nowMs: Long): List<RoverBenchCommand> {
        report = value.calibration
        receivedAtMs = atMs
        armed = value.base.armed
        estop = value.base.estop || value.base.mode == 255
        followPosition(atMs)
        // A report from before the last request says nothing about its result.
        if (step == Step.NONE || atMs <= stepAtMs) return emptyList()
        val phase = value.calibration?.phase
        val active = phase == RoverCalibrationPhase.RUNNING || phase == RoverCalibrationPhase.SAVING
        if (step == Step.CANCELLING) {
            if (!active) end("Calibration cancelled. Nothing was saved.")
            return emptyList()
        }
        // A save already sent is left to finish, as in [leave].
        if ((armed || estop) && step != Step.SAVING) return cancelWith(requireNotNull(token), nowMs,
            if (estop) "The rover reports an emergency stop. Cancelling the calibration."
            else "The rover is armed. Cancelling the calibration.")
        when (step) {
            Step.STARTING -> if (phase == RoverCalibrationPhase.RUNNING) {
                step = Step.RUNNING
                message = "Calibrating. Follow the steps."
            }
            Step.RUNNING -> if (!active) end(if (phase == RoverCalibrationPhase.FAILED)
                "The rover reports that the calibration failed." else "The rover ended the calibration without saving.")
            Step.SAVING -> if (phase == RoverCalibrationPhase.SAVED) end("Saved on the rover. Now repeat the direction check.")
                else if (!active) end("The rover did not save the calibration.")
            else -> Unit
        }
        return emptyList()
    }

    /** Finishes a position by itself after it was held still, when the rover reports how it stands. */
    private fun followPosition(atMs: Long) {
        val target = guided
        val accel = report?.accel
        if (step != Step.RUNNING || target == null || accel == null || !target.matches(accel)) {
            inPositionSinceMs = null
            return
        }
        val since = inPositionSinceMs ?: atMs.also { inPositionSinceMs = it }
        if (atMs - since >= HOLD_MS) { done += target; inPositionSinceMs = null }
    }

    /** The operator says the current step is done. Refused while the rover itself checks the position. */
    fun stepDone(nowMs: Long): List<RoverBenchCommand> {
        val target = guided
        if (step == Step.RUNNING && target != null && !status(nowMs).checksPosition) done += target
        return emptyList()
    }

    /** Skips the current step, or every step that needs the rover to be tilted. */
    fun skip(allTilting: Boolean): List<RoverBenchCommand> {
        if (step != Step.RUNNING) return emptyList()
        inPositionSinceMs = null
        if (allTilting) skipped += CalibrationStep.entries.filter { it.tilts && it !in done }
        else guided?.let { skipped += it }
        return emptyList()
    }

    /** Does the steps again from the first one without restarting the calibration. */
    fun repeatSteps(): List<RoverBenchCommand> {
        if (step == Step.RUNNING) clearSteps()
        return emptyList()
    }

    private fun clearSteps() { done.clear(); skipped.clear(); inPositionSinceMs = null }

    /** A refusal ends the request. An acceptance is receipt only; telemetry decides the rest. */
    fun observeReply(reply: RoverCommandReply) {
        if (reply.ok || reply.requestId != requestId) return
        val reason = ownReplyReason(reply)
        when (step) {
            Step.STARTING -> end("The rover refused: $reason")
            Step.SAVING -> { step = Step.RUNNING; message = "The rover did not save: $reason" }
            else -> Unit
        }
    }

    /** The rover's text for this page's own request, with the token masked. Null for any other reply. */
    fun ownReplyReason(reply: RoverCommandReply): String? =
        if (!reply.requestId.startsWith("$requestPrefix-")) null
        else token?.let { reply.reason.replace(it, "[hidden]") } ?: reply.reason

    fun start(candidate: String, nowMs: Long): List<RoverBenchCommand> {
        startBlock(nowMs)?.let { message = "$it."; return emptyList() }
        if (!validRoverToken(candidate)) { message = "Enter a valid rover command token."; return emptyList() }
        token = candidate
        clearSteps()
        return request(candidate, "start", Step.STARTING, nowMs, "Waiting for the rover to start.")
    }

    fun save(nowMs: Long): List<RoverBenchCommand> {
        val held = token
        if (held == null || !saveAllowed(nowMs)) return emptyList()
        return request(held, "save", Step.SAVING, nowMs, "Waiting for the rover to save.")
    }

    /** [candidate] is needed only for a calibration that this page did not start. */
    fun cancel(candidate: String, nowMs: Long): List<RoverBenchCommand> {
        if (step == Step.CANCELLING) return emptyList()
        val held = token ?: candidate.takeIf(::validRoverToken)
        if (held == null) { message = "Enter the rover command token to cancel."; return emptyList() }
        return cancelWith(held, nowMs, "Cancelling.")
    }

    /** The page closed. A save already sent is left to finish; cancelling it could leave half a result. */
    fun leave(nowMs: Long): List<RoverBenchCommand> {
        val held = token ?: return emptyList()
        return if (step == Step.STARTING || step == Step.RUNNING)
            cancelWith(held, nowMs, "Cancelled because the Calibration page was closed.") else emptyList()
    }

    /** Best effort: the rover must also end a calibration that runs too long. */
    fun sessionClosed(nowMs: Long): List<RoverBenchCommand> {
        val commands = leave(nowMs)
        val wasActive = step != Step.NONE
        end(if (wasActive) "The rover connection closed. The result is not known." else "")
        report = null
        receivedAtMs = null
        return commands
    }

    fun tick(nowMs: Long): List<RoverBenchCommand> {
        val held = token ?: return emptyList()
        val waited = nowMs - stepAtMs
        return when (step) {
            // Withdraw the request so that it cannot take effect unnoticed later.
            Step.STARTING -> if (waited >= CONFIRM_MS) cancelWith(held, nowMs, "The rover did not start. Cancelling.") else emptyList()
            Step.SAVING -> {
                if (waited >= SAVE_CONFIRM_MS) end("The save was not confirmed. Check the rover before you rely on it.")
                emptyList()
            }
            Step.CANCELLING -> when {
                waited >= CONFIRM_MS -> { end("The cancel was not confirmed."); emptyList() }
                nowMs - lastSentMs >= RETRY_MS -> listOf(command(held, "cancel", nowMs))
                else -> emptyList()
            }
            else -> emptyList()
        }
    }

    private fun fresh(nowMs: Long) = receivedAtMs?.let { nowMs - it in 0..MAX_REPORT_AGE_MS } == true

    private fun startBlock(nowMs: Long): String? = when {
        receivedAtMs == null -> "No rover telemetry"
        !fresh(nowMs) -> "Rover telemetry is over 1 second old"
        report == null -> "The rover software has no calibration command yet"
        estop -> "The rover reports an emergency stop"
        armed -> "Disarm the rover first"
        step != Step.NONE -> "Wait for the last request to finish"
        report?.phase == RoverCalibrationPhase.RUNNING || report?.phase == RoverCalibrationPhase.SAVING ->
            "The rover is already calibrating"
        else -> null
    }

    private fun saveAllowed(nowMs: Long) = step == Step.RUNNING && fresh(nowMs) &&
        report?.phase == RoverCalibrationPhase.RUNNING && (report?.accuracy ?: 0) >= CALIBRATION_GOOD_ACCURACY && guided == null

    private fun cancelWith(held: String, nowMs: Long, why: String): List<RoverBenchCommand> {
        token = held
        return request(held, "cancel", Step.CANCELLING, nowMs, why)
    }

    private fun request(held: String, action: String, next: Step, nowMs: Long, text: String): List<RoverBenchCommand> {
        step = next
        stepAtMs = nowMs
        message = text
        return listOf(command(held, action, nowMs))
    }

    private fun end(text: String) {
        step = Step.NONE
        token = null
        message = text
    }

    /** Same shape as the other commands. Request IDs are unique because the rover rejects repeats. */
    private fun command(held: String, action: String, nowMs: Long): RoverBenchCommand {
        lastSentMs = nowMs
        requestId = "$requestPrefix-${++sequence}"
        return RoverBenchCommand("rover/v1/cmd/calibrate",
            "{\"cmd\":\"calibrate\",\"token\":\"$held\",\"sensor\":\"compass\",\"action\":\"$action\",\"req_id\":\"$requestId\"}")
    }

    private companion object {
        const val MAX_REPORT_AGE_MS = 1_000L
        const val CONFIRM_MS = 3_000L
        const val SAVE_CONFIRM_MS = 5_000L
        const val RETRY_MS = 1_000L
        const val HOLD_MS = 2_000L
    }
}

enum class CompassPoint(val label: String, val degrees: Double) {
    NORTH("North", 0.0), EAST("East", 90.0), SOUTH("South", 180.0), WEST("West", 270.0)
}

enum class HeadingVerdict { INCOMPLETE, GOOD, SAME_OFFSET, UNEVEN }

/** Compares the rover's heading with the direction it was really facing. Nothing is sent. */
data class HeadingCheck(val readings: Map<CompassPoint, Double> = emptyMap()) {
    /** Signed error, -180 to 180 degrees. Positive means the rover reads too far clockwise. */
    fun error(point: CompassPoint): Double? = readings[point]?.let { wrap(it - point.degrees) }

    val worst: Double? get() = CompassPoint.entries.mapNotNull { error(it) }.maxOfOrNull { abs(it) }

    val verdict: HeadingVerdict get() {
        val errors = CompassPoint.entries.map { error(it) ?: return HeadingVerdict.INCOMPLETE }
        if (errors.all { abs(it) <= HEADING_LIMIT_DEG }) return HeadingVerdict.GOOD
        // Measured from the first error so that errors on both sides of 180 still compare correctly.
        val relative = errors.map { wrap(it - errors.first()) }
        return if (relative.max() - relative.min() <= HEADING_LIMIT_DEG) HeadingVerdict.SAME_OFFSET else HeadingVerdict.UNEVEN
    }

    companion object {
        /** The project's limit for using Go to point, agreed for the hand test; not a rover-approved value. */
        const val HEADING_LIMIT_DEG = 10.0
        private fun wrap(degrees: Double): Double = ((degrees + 180.0) % 360.0 + 360.0) % 360.0 - 180.0
    }
}
