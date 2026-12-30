package com.mamadrones.gcs.data.transport

import java.util.Base64
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot

/** Manual driving limits. Self-driving uses the AUTO speeds below. The turn limit is an app choice, not a rover-approved value. */
const val BENCH_MAX_SPEED_MPS = 0.35
const val BENCH_MAX_TURN_RADPS = 0.5
/** Self-driving speed (targets and missions): the rover's own range. The owner lets the operator choose. */
const val AUTO_MIN_SPEED_MPS = 0.10
const val AUTO_MAX_SPEED_MPS = 1.20
/** Sent after every unlock, because the rover returns to 0.60 on each restart. */
const val AUTO_START_SPEED_MPS = 0.35
/** An app limit against mistyped targets, not a rover-approved value. */
const val BENCH_MAX_GOAL_M = 50.0

/** Rover limits, builder-reported 2026-12-26. */
const val MISSION_MAX_POINTS = 500
const val MISSION_MAX_LEG_M = 1_000.0

data class RoverPoint(val latitude: Double, val longitude: Double)

/** [toString] leaves out the payload because it carries the command token. */
/** [urgent] is for E-stop only: sent at the highest priority and never dropped for congestion. */
internal class RoverBenchCommand(val key: String, val payload: String, val urgent: Boolean = false) {
    override fun toString() = "RoverBenchCommand($key)"
}

/** The same token rule for every command: it keeps the JSON payload unambiguous. */
internal fun validRoverToken(token: String): Boolean =
    token.length in 1..128 && token.all { it in ' '..'~' && it != '"' && it != '\\' }

/** One CRC-checked correction frame. It asks for no reply; the rover still reports errors. */
internal fun roverCorrectionCommand(token: String, frame: ByteArray, requestId: String): RoverBenchCommand {
    require(validRoverToken(token) && frame.size in 1..4096)
    return RoverBenchCommand("rover/v1/cmd/rtcm",
        "{\"token\":\"$token\",\"data\":\"${Base64.getEncoder().encodeToString(frame)}\",\"req_id\":\"$requestId\"}")
}

/** The parts of one telemetry report that decide whether a command may be sent. */
internal data class RoverBenchReport(
    val receivedAtMs: Long,
    val mode: Int,
    val armed: Boolean,
    val estop: Boolean,
    val esp32Ok: Boolean,
    val controlOwner: String?,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    /** The rover's own words on its target and mission. Shown only; it never permits a command. */
    val progress: RoverProgress? = null,
    val rtk: Int = 0,
    /** The R12 remote's receiver. Without it nobody can use the remote's E-stop. */
    val remoteOk: Boolean = true,
    val imuOk: Boolean = true,
    /** RTK float or fixed. */
    val gpsOk: Boolean = true,
) {
    companion object {
        fun from(report: RoverZenohTelemetry, receivedAtMs: Long) = RoverBenchReport(
            receivedAtMs, report.base.mode, report.base.armed,
            // Any one of these stop indications is enough to block.
            estop = report.base.estop || report.base.mode == 255 ||
                report.base.faults.any { it == "ESTOP_ACTIVE" || it == "ESP32_USB_LOST_LATCHED" },
            esp32Ok = report.components?.values?.get("esp32") == "OK" && "ESP32_DISCONNECTED" !in report.base.faults,
            controlOwner = report.controlOwner,
            latitude = report.base.latitude, longitude = report.base.longitude,
            progress = report.progress, rtk = report.base.rtk,
            remoteOk = report.components?.values?.get("sbus") == "OK",
            imuOk = report.components?.values?.get("imu") == "OK",
            gpsOk = report.components?.values?.get("gps") in setOf("RTK_FLOAT", "RTK_FIXED"),
        )
    }
}

/**
 * [sendsZero]: end a running stream with one zero command.
 * [disarms]: ask the rover to disarm if this session armed it. Neither happens after an E-stop or a
 * change of owner, because the rover or the R12 operator is then in charge.
 */
enum class RoverBenchBlock(val text: String, internal val sendsZero: Boolean, internal val disarms: Boolean) {
    NO_REPORT("No rover telemetry", true, true),
    STALE_REPORT("Connection lost: no rover telemetry for 2 seconds", true, true),
    LATE_REPORT("Rover telemetry is late", true, false),
    ESTOP("The rover reports an emergency stop", false, false),
    OWNER_UNKNOWN("The rover does not report who has control", false, false),
    NOT_OWNER("The rover does not report app_only control. Turn R12 Button A off", false, false),
    ESP32_LOST("The ESP32 motor controller is not reported OK", false, true),
    NOT_MANUAL("The rover is not in Manual mode", false, false),
    NOT_ARMED("The rover is not armed", false, false),
    NOT_ARMED_HERE("The rover was armed elsewhere. Disarm it, then arm it here", false, false),
    GOAL_RUNNING("A target or mission is set up or running. Disarm to stop it", true, false),
    INVALID_INPUT("Drive input is outside the bench limits", true, false),
    APP_STALLED("The app paused while driving", true, false),
    REMOTE_LOST("The R12 remote is not reported OK. Switch it on", true, false),
    LEFT_SCREEN("The app was closed or paused", true, true),
    OPERATOR_LOCKED("Locked by the operator", true, true),
    SESSION_CLOSED("The rover connection closed", true, true),
}

data class RoverBenchStatus(
    val unlocked: Boolean = false,
    /** Why the rover link cannot be used now; null only when every link condition holds. */
    val linkBlock: RoverBenchBlock? = RoverBenchBlock.NO_REPORT,
    val reportedArmed: Boolean = false,
    val reportedManual: Boolean = false,
    /** The rover reports `auto` and everything else is in order, so app control may be requested. */
    val reportedAuto: Boolean = false,
    val canTakeControl: Boolean = false,
    val canArm: Boolean = false,
    /** Why driving is refused now; null only when a held control may move the rover. */
    val driveBlock: RoverBenchBlock? = RoverBenchBlock.NO_REPORT,
    val driving: Boolean = false,
    val message: String = "Locked. Nothing is sent to the rover.",
    /** The rover's own reason for refusing this session's last refused request. Display only. */
    val refusal: String? = null,
    val canGo: Boolean = false,
    /** A target has been sent and not yet ended. */
    val goalRunning: Boolean = false,
    val latitude: Double? = null,
    val longitude: Double? = null,
    /** A target was accepted while disarmed. Arming now starts the drive to it. */
    val targetReady: Boolean = false,
    val progress: RoverProgress? = null,
    val reportedStop: Boolean = false,
    /** Why the app may not ask the rover to clear its E-stop now; null when it may. */
    val clearBlock: String? = "The rover does not report an emergency stop.",
    /** The stored mission this session uploaded or read back. */
    val storedMission: RoverMissionPlan? = null,
    /** Guided mode was set for a mission, so arming must not move the rover. */
    val forMission: Boolean = false,
    /** Why each step is refused now; null when it may be sent. */
    val missionUploadBlock: String? = "",
    val missionSetUpBlock: String? = "",
    val missionStartBlock: String? = "",
    val missionResumeBlock: String? = "",
    /** The self-driving speed the rover accepted in this session. Null blocks targets and missions. */
    val autoSpeedMps: Double? = null,
    val speedPending: Boolean = false,
    val canSetSpeed: Boolean = false,
    /** Why a target may not be sent now; null when it may. */
    val goBlock: String? = "",
    /** Why the heading drive may not start now; null when it may. */
    val headingBlock: String? = "",
    /** Metres driven for the current or last target, measured by GPS. Null when not measured. Display only. */
    val travelledM: Double? = null,
    /** From the last fresh report; null without one. */
    val mode: Int? = null,
    val controlOwner: String? = null,
    val esp32Ok: Boolean = false,
    val remoteOk: Boolean = false,
    val imuOk: Boolean = false,
    val gpsOk: Boolean = false,
    val rtkFixed: Boolean = false,
    /** Armed by this app session. */
    val armedHere: Boolean = false,
    /** An E-stop can be sent without typing the token again. */
    val canStop: Boolean = false,
    val canDisarm: Boolean = false,
    /** Why the stored mission cannot be used now; null when it can. */
    val storedMissionBlock: String? = "",
    /** The route this session uploaded. Null when unknown, for example after reading a mission back. */
    val storedRoute: List<RoverPoint>? = null,
) {
    val canDrive: Boolean get() = unlocked && driveBlock == null
    val canUnlock: Boolean get() = linkBlock == null || reportedAuto
}

/**
 * Supervised bench control. This class decides what may be sent; it opens no connection itself.
 *
 * Invariants:
 * - Locked at construction and after any lost link condition. Only [unlock] unlocks it.
 * - A go-to target is followed by guided mode only after the rover accepts that same target, so an
 *   older target cached on the rover is never driven to. A target set up while disarmed starts only
 *   when the operator arms, and it expires.
 * - A mission is started or resumed only on a tap, and only while the rover reports the same mission this
 *   session uploaded or read back. An unconfirmed pause disarms.
 * - The heading drive moves the rover. It starts only on a tap, and an unconfirmed cancel disarms.
 * - Targets and missions wait until the rover reports a usable heading.
 * - The rover is disarmed, never armed, without a tap: once its heading is set and once a mission is complete.
 * - Targets and missions wait until the rover accepts a speed, and every goal and upload repeats that speed.
 * - The ping runs only while unlocked with app control, so the rover disarms by itself if the app is gone.
 * - Motion is streamed only while a control is held. A lost condition stops it until release.
 * - [emergencyStop] is the one command allowed while locked, under any owner and without fresh
 *   telemetry, because it can only stop.
 * - After the first unlock the token is kept until the connection closes, only so that [emergencyStop] and
 *   [disarm] still work while locked. Every other command needs [unlock] again.
 * - [clearStop] is sent once per tap, never repeated and never automatic. It needs a fresh report of a
 *   disarmed, stopped rover that the remote does not own. It leaves the app locked.
 * - Unknown always means no. In particular, a missing control owner blocks everything.
 * - The only control owner it ever requests is `app_only`, on a tap, from `auto`, while disarmed.
 *   It never asks while the R12 has control, and never releases or retries the request.
 *
 * App checks cannot replace the rover's own command timeout or the physical E-stop.
 * Callers must serialize access and send the returned commands in order.
 */
internal class RoverBenchControl(
    private val requestPrefix: String = UUID.randomUUID().toString().take(8),
) {
    private var token: String? = null
    private var safetyToken: String? = null
    private var report: RoverBenchReport? = null
    private var message = RoverBenchStatus().message
    private var sequence = 0L
    private var refusal: Pair<String, String>? = null

    private var ownerSentAtMs: Long? = null
    // Set once app_only is seen in this unlocked session; losing it afterwards always locks.
    private var hadControl = false
    private var armSentAtMs: Long? = null
    private var armedHere = false

    private var goal = Goal.NONE
    private var goalRequestId = ""
    private var goalStepAtMs = 0L
    /** The target was sent while disarmed, so it waits for the operator to arm. */
    private var goalBeforeArm = false
    /** Guided mode is wanted for the stored mission instead of a target. */
    private var forMission = false
    private var missionStarted = false
    // Seen in telemetry since the last start, so that an older "complete" or "done" does not count.
    private var missionSeenRunning = false
    private var headingSeenRunning = false
    private var missionRequest: MissionRequest? = null
    private var missionStopAtMs: Long? = null
    private var storedMission: RoverMissionPlan? = null
    private var storedRoute: List<RoverPoint>? = null

    private var headingRequestId: String? = null
    private var headingSentAtMs = 0L
    private var headingStopAtMs: Long? = null

    // Display only. The last target's distance is kept after it ends, until the next target is sent.
    private var travelled: Double? = null
    private var travelFrom: RoverBenchReport? = null

    private var autoSpeed: Double? = null
    private var speedAsked = false
    private var speedRequest: SpeedRequest? = null
    private var lastPingMs = -PING_PERIOD_MS

    // A stop in progress keeps its own copy, so locking cannot cancel its retries.
    private var stopToken: String? = null
    private var stopStartedAtMs = 0L
    private var stopLastSentAtMs = 0L
    private var clearSentAtMs: Long? = null

    // Kept apart from [token] so that a locked session can only finish its own disarm.
    private var disarmToken: String? = null
    private var disarmStartedAtMs = 0L
    private var disarmLastSentAtMs = 0L

    private var holder: String? = null
    private var latched = false
    private var streaming = false
    private var vx = 0.0
    private var omega = 0.0
    private var lastSentMs: Long? = null
    private var lastTickMs: Long? = null

    fun status(nowMs: Long): RoverBenchStatus {
        val link = linkBlock(nowMs)
        val current = report.takeIf { link != RoverBenchBlock.NO_REPORT && link != RoverBenchBlock.STALE_REPORT }
        val unlocked = token != null
        return RoverBenchStatus(
            unlocked = unlocked,
            linkBlock = link,
            reportedArmed = current?.armed == true,
            reportedManual = current?.mode == MODE_MANUAL,
            reportedAuto = offersControl(nowMs),
            canTakeControl = unlocked && takeControlBlock(nowMs) == null,
            canArm = unlocked && armBlock(nowMs) == null,
            driveBlock = driveBlock(nowMs),
            driving = streaming,
            message = message,
            refusal = refusal?.let { "${it.first}: ${it.second}" },
            canGo = unlocked && goalBlock(nowMs) == null,
            goalRunning = goal != Goal.NONE,
            latitude = current?.latitude,
            longitude = current?.longitude,
            targetReady = goal == Goal.READY,
            progress = current?.progress,
            reportedStop = current?.estop == true,
            clearBlock = clearBlock(nowMs),
            storedMission = storedMission,
            forMission = forMission && goal != Goal.NONE,
            missionUploadBlock = missionPrepareBlock(nowMs),
            missionSetUpBlock = missionPrepareBlock(nowMs),
            missionStartBlock = missionMoveBlock("start", nowMs),
            missionResumeBlock = missionMoveBlock("resume", nowMs),
            autoSpeedMps = autoSpeed,
            goBlock = goalBlock(nowMs),
            headingBlock = headingDriveBlock(nowMs),
            speedPending = speedRequest != null,
            canSetSpeed = unlocked && link == null && speedRequest == null,
            travelledM = travelled,
            mode = current?.mode,
            controlOwner = current?.controlOwner,
            esp32Ok = current?.esp32Ok == true,
            remoteOk = current?.remoteOk == true,
            imuOk = current?.imuOk == true,
            gpsOk = current?.gpsOk == true,
            rtkFixed = current?.rtk == RTK_FIXED,
            armedHere = armedHere && current?.armed == true,
            canStop = token != null || safetyToken != null,
            canDisarm = token != null || lockedDisarmToken(nowMs) != null,
            storedMissionBlock = storedMissionBlock(),
            storedRoute = storedRoute,
        )
    }

    /** Keeps a refusal until the same command is accepted. It never changes what may be sent. */
    fun observeReply(reply: RoverCommandReply) {
        if (reply.requestId.isEmpty() && token != null) {
            // The reply names no request, so this is a hint only and changes nothing.
            refusal = reply.command to "unauthorized. If you just sent something, check the command token"
            return
        }
        if (!reply.requestId.startsWith("$requestPrefix-")) return
        observeMissionReply(reply)
        observeSpeedReply(reply)
        if (reply.requestId == headingRequestId) {
            headingRequestId = null
            // Accepted means started. Telemetry decides when it has finished.
            message = if (reply.ok) "The rover answered: ${ownReplyReason(reply)}" else "The rover refused the heading drive."
        }
        if (goal == Goal.SENT && reply.requestId == goalRequestId) {
            if (reply.ok) goal = Goal.ACCEPTED else {
                goal = Goal.NONE
                message = "The rover did not accept the target."
            }
        } else if (goal == Goal.MODE_SENT && goalBeforeArm && reply.ok && reply.requestId == goalRequestId) {
            // A disarmed rover may keep reporting mode 0, so its reply counts as well as telemetry.
            targetReady(goalStepAtMs)
        }
        if (!reply.ok) refusal = reply.command to (token?.let { reply.reason.replace(it, "[hidden]") } ?: reply.reason)
        else if (refusal?.first == reply.command && reply.command != "arm") refusal = null
    }

    /** The rover's text for this session's own request, with the token masked. Null for any other reply. */
    fun ownReplyReason(reply: RoverCommandReply): String? {
        if (!reply.requestId.startsWith("$requestPrefix-")) return null
        return listOfNotNull(token, stopToken, disarmToken).fold(reply.reason) { text, held -> text.replace(held, "[hidden]") }
    }

    fun observe(value: RoverBenchReport, nowMs: Long): List<RoverBenchCommand> {
        report = value
        if (token != null && value.controlOwner == "app_only") {
            if (ownerSentAtMs != null) message = "The rover reports app control."
            ownerSentAtMs = null
            hadControl = true
        }
        val armSent = armSentAtMs
        if (armSent != null && value.armed && value.receivedAtMs > armSent) {
            armSentAtMs = null
            armedHere = true
            message = "The rover reports armed."
        } else if (armSent == null && !value.armed) {
            armedHere = false
        }
        measureTravel(value)
        val commands = checkLink(nowMs).toMutableList()
        val held = token
        if (goalBeforeArm && goal != Goal.NONE) {
            if (value.armed) {
                goalBeforeArm = false
                if (goal == Goal.READY && armedHere) {
                    // From here on this is the same check as for a target sent while armed.
                    goal = Goal.MODE_SENT
                    goalStepAtMs = nowMs
                    message = "Armed. Waiting for the rover to report guided mode."
                } else if (held != null) {
                    commands += endGoal(held, nowMs, "The rover was armed too early. Disarm requested.")
                }
            } else if (goal == Goal.MODE_SENT && value.mode == MODE_GUIDED && value.receivedAtMs > goalStepAtMs) {
                targetReady(nowMs)
            }
        } else if (!value.armed) goal = Goal.NONE
        else if (held != null && value.receivedAtMs > goalStepAtMs) {
            if (goal == Goal.MODE_SENT && value.mode == MODE_GUIDED) {
                goal = Goal.RUNNING
                message = if (forMission) "Armed in guided mode. The rover waits for your next step."
                    else "The rover reports guided mode. Disarm to stop."
            } else if (goal == Goal.RUNNING && value.mode != MODE_GUIDED) {
                commands += endGoal(held, nowMs, "The rover left guided mode. Disarm requested.")
            } else if (goal == Goal.RUNNING && forMission) {
                val mission = value.progress?.mission?.state
                val heading = value.progress?.headingDrive?.state
                if (mission == "running" && !missionStarted)
                    commands += endGoal(held, nowMs, "The mission started without this app. Disarm requested.")
                else if (mission == "complete" && missionSeenRunning)
                    commands += endGoal(held, nowMs, "The mission is complete. Disarm requested.")
                else if (heading == "done" && headingSeenRunning && value.progress.headingUsable)
                    commands += endGoal(held, nowMs, "The heading is set. Disarm requested.")
                if (mission == "running") missionSeenRunning = true
                if (heading == "running") headingSeenRunning = true
            } else if (goal == Goal.RUNNING && value.progress?.goalState == GOAL_ARRIVED) {
                message = "The rover reports that it arrived. It is still armed: tap Disarm before you go near it."
            }
        }
        return commands
    }

    /** The token stays in memory only and is dropped on every lock. */
    fun unlock(candidate: String, nowMs: Long): Boolean {
        if (token != null) return false
        val refusal = when {
            disarmToken != null -> "Wait for the disarm request to finish."
            // Refusing quotes, backslashes and control characters keeps the JSON payload unambiguous.
            !validRoverToken(candidate) ->
                "Enter a valid rover command token."
            else -> linkBlock(nowMs)?.takeUnless { offersControl(nowMs) }?.text
        }
        if (refusal != null) { message = refusal; return false }
        token = candidate
        safetyToken = candidate
        hadControl = linkBlock(nowMs) == null
        message = if (hadControl) "Unlocked for a supervised test."
            else "Unlocked. The rover is in auto: take app control before arming."
        return true
    }

    fun lock(reason: RoverBenchBlock, nowMs: Long): List<RoverBenchCommand> {
        val held = token ?: return emptyList()
        val commands = mutableListOf<RoverBenchCommand>()
        commands += endStream(reason.sendsZero)
        // A disarm also makes the rover drop a target that is waiting for the operator to arm.
        if (reason.disarms && (armedHere || armSentAtMs != null || goal != Goal.NONE)) commands += startDisarm(held, nowMs)
        token = null
        armSentAtMs = null
        ownerSentAtMs = null
        hadControl = false
        armedHere = false
        goal = Goal.NONE
        missionRequest = null
        missionStopAtMs = null
        headingRequestId = null
        headingStopAtMs = null
        autoSpeed = null
        speedAsked = false
        speedRequest = null
        // A finger still on a control must not start motion after a later unlock.
        latched = holder != null
        message = "Locked: ${reason.text}."
        return commands
    }

    /** The connection is going away, so there is no later chance to retry a disarm. */
    fun sessionClosed(nowMs: Long): List<RoverBenchCommand> {
        val commands = lock(RoverBenchBlock.SESSION_CLOSED, nowMs)
        disarmToken = null
        if (stopToken != null) message = STOP_UNCONFIRMED
        stopToken = null
        safetyToken = null
        clearSentAtMs = null
        storedMission = null
        storedRoute = null
        report = null
        lastTickMs = null
        return commands
    }

    /** Latches the rover's software E-stop. [candidate] is used only while locked. */
    fun emergencyStop(candidate: String, nowMs: Long): List<RoverBenchCommand> {
        val held = token ?: candidate.takeIf(::validRoverToken) ?: safetyToken
        if (held == null) { message = "Enter the rover command token to send E-stop."; return emptyList() }
        val commands = mutableListOf<RoverBenchCommand>()
        commands += endStream(sendsZero = false)
        latched = holder != null
        goal = Goal.NONE
        missionRequest = null
        missionStopAtMs = null
        headingRequestId = null
        headingStopAtMs = null
        armSentAtMs = null
        disarmToken = null
        clearSentAtMs = null
        stopToken = held
        stopStartedAtMs = nowMs
        stopLastSentAtMs = nowMs
        refusal = null
        commands += stopCommand(held)
        message = "E-stop sent. Waiting for the rover to report it."
        return commands
    }

    private fun stopCommand(held: String) = command(held, "estop", "\"estop\":true").let {
        RoverBenchCommand(it.key, it.payload, urgent = true)
    }

    /**
     * Asks the rover once to clear its software E-stop. [candidate] is the typed token: an E-stop has
     * already locked this session. It is marked urgent so that it uses the same queue as [emergencyStop].
     * Otherwise a stop pressed just afterwards could overtake it and then be cleared.
     */
    fun clearStop(candidate: String, nowMs: Long): List<RoverBenchCommand> {
        val problem = clearBlock(nowMs) ?: "Enter the rover command token to clear E-stop.".takeUnless { validRoverToken(candidate) }
        if (problem != null) { message = problem; return emptyList() }
        clearSentAtMs = nowMs
        refusal = null
        message = "Clear requested. Waiting for the rover to report it."
        return listOf(command(candidate, "estop", "\"estop\":false").let {
            RoverBenchCommand(it.key, it.payload, urgent = true)
        })
    }

    private fun clearBlock(nowMs: Long): String? {
        val current = report
        return when {
            current == null -> RoverBenchBlock.NO_REPORT.text
            nowMs - current.receivedAtMs !in 0..MAX_REPORT_AGE_MS -> RoverBenchBlock.STALE_REPORT.text
            !current.estop -> "The rover does not report an emergency stop."
            stopToken != null || clearSentAtMs != null -> "Wait for the last request to finish."
            current.controlOwner == "r12_only" -> "The remote has control. Clear the stop from the remote."
            current.controlOwner == null -> RoverBenchBlock.OWNER_UNKNOWN.text
            !current.esp32Ok -> RoverBenchBlock.ESP32_LOST.text
            current.armed -> "The rover still reports armed. Use the remote."
            else -> null
        }
    }

    private fun continueClear(nowMs: Long) {
        val sent = clearSentAtMs ?: return
        val fresh = report?.takeIf { nowMs - it.receivedAtMs in 0..MAX_REPORT_AGE_MS && it.receivedAtMs > sent }
        if (fresh?.estop == false) {
            clearSentAtMs = null
            message = "The rover reports E-stop cleared. Unlock, then send the target again."
        } else if (nowMs - sent >= CONFIRM_MS) {
            clearSentAtMs = null
            message = "E-stop was not cleared. Read the rover's reason, or clear it from the remote."
        }
    }

    private fun continueStop(nowMs: Long): List<RoverBenchCommand> {
        val held = stopToken ?: return emptyList()
        val fresh = report?.takeIf { nowMs - it.receivedAtMs in 0..MAX_REPORT_AGE_MS && it.receivedAtMs > stopStartedAtMs }
        return when {
            fresh?.estop == true -> {
                stopToken = null
                message = "The rover reports E-stop. When the area is safe, clear it here or from the remote."
                emptyList()
            }
            nowMs - stopStartedAtMs >= CONFIRM_MS -> {
                stopToken = null
                message = STOP_UNCONFIRMED
                emptyList()
            }
            nowMs - stopLastSentAtMs >= DISARM_RETRY_MS -> {
                stopLastSentAtMs = nowMs
                listOf(stopCommand(held))
            }
            else -> emptyList()
        }
    }

    fun takeControl(nowMs: Long): List<RoverBenchCommand> {
        val held = token ?: return emptyList()
        takeControlBlock(nowMs)?.let { message = it; return emptyList() }
        ownerSentAtMs = nowMs
        message = "App control requested. Waiting for the rover to report app_only."
        return listOf(command(held, "set_source", "\"source\":\"app_only\""))
    }

    fun arm(nowMs: Long): List<RoverBenchCommand> {
        val held = token ?: return emptyList()
        armBlock(nowMs)?.let { message = it; return emptyList() }
        armSentAtMs = nowMs
        refusal = null
        if (goal == Goal.READY) goalStepAtMs = nowMs
        message = "Arm requested. Waiting for the rover to report armed."
        return listOf(command(held, "arm", "\"arm\":true"))
    }

    /** Also works while locked, if this session was unlocked before and the app still has control. */
    fun disarm(nowMs: Long): List<RoverBenchCommand> {
        val held = token ?: lockedDisarmToken(nowMs) ?: return emptyList()
        val commands = endStream(sendsZero = true) + startDisarm(held, nowMs)
        latched = holder != null
        armSentAtMs = null
        goal = Goal.NONE
        message = "Disarm requested. Waiting for the rover to report disarmed."
        return commands
    }

    /** Never during an E-stop: the rover also clears a latched USB-loss stop when it is told to disarm. */
    private fun lockedDisarmToken(nowMs: Long): String? = safetyToken.takeIf {
        val block = linkBlock(nowMs)
        disarmToken == null && report?.armed == true && (block == null || block == RoverBenchBlock.ESP32_LOST)
    }

    fun manualMode(nowMs: Long): List<RoverBenchCommand> {
        val held = token ?: return emptyList()
        if (linkBlock(nowMs) != null || disarmToken != null) return emptyList()
        goal = Goal.NONE
        message = "Manual mode requested. Waiting for the rover to report it."
        return listOf(command(held, "set_mode", "\"mode\":$MODE_MANUAL"))
    }

    /** Sends one target. Guided mode is requested later, only if the rover accepts it. */
    fun goTo(latitude: Double, longitude: Double, nowMs: Long): List<RoverBenchCommand> {
        val held = token ?: return emptyList()
        goalBlock(nowMs)?.let { message = it; return emptyList() }
        val current = report ?: return emptyList()
        val problem = when {
            !latitude.isFinite() || !longitude.isFinite() || abs(latitude) > 90 || abs(longitude) > 180 ->
                "Enter a valid latitude and longitude."
            current.latitude == 0.0 && current.longitude == 0.0 -> "The rover has no position yet."
            metres(current.latitude, current.longitude, latitude, longitude) > BENCH_MAX_GOAL_M ->
                "The target is more than ${BENCH_MAX_GOAL_M.toInt()} m from the rover."
            else -> null
        }
        if (problem != null) { message = problem; return emptyList() }
        val speed = autoSpeed ?: return emptyList()
        val sent = command(held, "goal", "\"lat\":%.7f,\"lon\":%.7f,\"speed\":%.2f,\"rtk_fixed\":false"
            .format(Locale.ROOT, latitude, longitude, speed))
        goal = Goal.SENT
        goalBeforeArm = !current.armed
        forMission = false
        goalRequestId = "$requestPrefix-$sequence"
        goalStepAtMs = nowMs
        refusal = null
        travelled = null
        travelFrom = null
        message = "Target sent. Waiting for the rover to accept it."
        return listOf(sent)
    }

    /** Changes the speed of the current and later target or mission, also while driving. It never starts one. */
    fun setSpeed(speedMps: Double, nowMs: Long): List<RoverBenchCommand> {
        val held = token ?: return emptyList()
        val problem = linkBlock(nowMs)?.text ?: when {
            speedRequest != null -> "Wait for the rover to confirm the last speed."
            // Also refuses NaN.
            speedMps !in AUTO_MIN_SPEED_MPS..AUTO_MAX_SPEED_MPS -> "Choose a speed from 0.10 to 1.20 m/s."
            else -> null
        }
        if (problem != null) { message = problem; return emptyList() }
        speedAsked = true
        message = "Speed requested. Waiting for the rover to accept it."
        return listOf(speedCommand(held, speedMps, nowMs))
    }

    private fun speedCommand(held: String, speedMps: Double, nowMs: Long): RoverBenchCommand =
        command(held, "set_speed", "\"speed\":%.2f".format(Locale.ROOT, speedMps)).also {
            speedRequest = SpeedRequest("$requestPrefix-$sequence", speedMps, nowMs)
        }

    private fun observeSpeedReply(reply: RoverCommandReply) {
        val request = speedRequest?.takeIf { it.requestId == reply.requestId } ?: return
        speedRequest = null
        val accepted = reply.speedMps ?: request.speedMps
        if (reply.ok && accepted in AUTO_MIN_SPEED_MPS..AUTO_MAX_SPEED_MPS) {
            autoSpeed = accepted
            message = "The rover accepted %.2f m/s for self-driving.".format(Locale.ROOT, accepted)
        } else message = "The rover did not accept the speed. The old speed stays."
    }

    private fun speedBlock(): String? = when {
        autoSpeed == null -> "Wait until the rover accepts a speed, or set it again."
        speedRequest != null -> "Wait for the rover to confirm the speed."
        else -> null
    }

    /** Stores the whole route on the rover. It starts nothing. */
    fun uploadMission(points: List<RoverPoint>, nowMs: Long): List<RoverBenchCommand> {
        val held = token ?: return emptyList()
        val current = report ?: return emptyList()
        val problem = missionPrepareBlock(nowMs) ?: when {
            points.isEmpty() -> "The plan has no points."
            points.size > MISSION_MAX_POINTS -> "The rover stores at most $MISSION_MAX_POINTS points."
            points.any { !it.latitude.isFinite() || !it.longitude.isFinite() || abs(it.latitude) > 90 || abs(it.longitude) > 180 } ->
                "The plan has an invalid point."
            current.latitude == 0.0 && current.longitude == 0.0 -> "The rover has no position yet."
            metres(current.latitude, current.longitude, points[0].latitude, points[0].longitude) > BENCH_MAX_GOAL_M ->
                "The first point is more than ${BENCH_MAX_GOAL_M.toInt()} m from the rover."
            points.zipWithNext().any { (a, b) -> metres(a.latitude, a.longitude, b.latitude, b.longitude) > MISSION_MAX_LEG_M } ->
                "Two points are more than ${MISSION_MAX_LEG_M.toInt()} m apart."
            else -> null
        }
        if (problem != null) { message = problem; return emptyList() }
        val speed = autoSpeed ?: return emptyList()
        // A new ID for every upload, so that a matching ID in telemetry means this exact route.
        val id = "app-$requestPrefix-$sequence"
        storedMission = null
        storedRoute = null
        val waypoints = points.joinToString(",") { "{\"lat\":%.7f,\"lon\":%.7f}".format(Locale.ROOT, it.latitude, it.longitude) }
        message = "Sending ${points.size} points. Waiting for the rover to store them."
        return listOf(missionCommand(held, "upload", nowMs, RoverMissionPlan(id, points.size, speed), route = points,
            // The rover applies this speed over an earlier set_speed, so both must be the same.
            fields = ",\"id\":\"$id\",\"speed\":%.2f,\"on_link_loss\":\"stop\",\"rtk_fixed\":true,\"waypoints\":[$waypoints]".format(Locale.ROOT, speed)))
    }

    /** Reads back what the rover has stored, for example after a restart of the rover or the app. */
    fun checkMission(nowMs: Long): List<RoverBenchCommand> {
        val held = token ?: return emptyList()
        if (linkBlock(nowMs) != null || missionRequest != null) return emptyList()
        message = "Reading the mission stored on the rover."
        return listOf(missionCommand(held, "get", nowMs))
    }

    /** Requests guided mode without a target, for the heading drive or the stored mission. */
    fun setUpMission(nowMs: Long): List<RoverBenchCommand> {
        val held = token ?: return emptyList()
        missionPrepareBlock(nowMs)?.let { message = it; return emptyList() }
        goal = Goal.MODE_SENT
        goalBeforeArm = true
        forMission = true
        missionStarted = false
        missionSeenRunning = false
        headingSeenRunning = false
        goalStepAtMs = nowMs
        refusal = null
        message = "Guided mode requested."
        return listOf(command(held, "set_mode", "\"mode\":$MODE_GUIDED")).also { goalRequestId = "$requestPrefix-$sequence" }
    }

    /** The rover drives straight ahead, about 2 m and at most 4 m, at a speed of its own. */
    fun startHeading(nowMs: Long): List<RoverBenchCommand> {
        val held = token ?: return emptyList()
        headingDriveBlock(nowMs)?.let { message = it; return emptyList() }
        headingSeenRunning = false
        message = "Heading drive requested. The rover will drive forward."
        return listOf(headingCommand(held, "start", nowMs))
    }

    /** Never waits for another request. If telemetry does not show the stop, the rover is disarmed. */
    fun cancelHeading(nowMs: Long): List<RoverBenchCommand> {
        val held = token ?: return emptyList()
        headingStopAtMs = nowMs
        message = "Heading cancel requested. The rover stays armed."
        return listOf(headingCommand(held, "cancel", nowMs))
    }

    private fun headingCommand(held: String, action: String, nowMs: Long): RoverBenchCommand {
        refusal = null
        return command(held, "set_heading", "\"action\":\"$action\"").also {
            headingRequestId = "$requestPrefix-$sequence"
            headingSentAtMs = nowMs
        }
    }

    private fun continueHeading(nowMs: Long): List<RoverBenchCommand> {
        val stop = headingStopAtMs
        if (stop == null) {
            if (headingRequestId == null || nowMs - headingSentAtMs < CONFIRM_MS) return emptyList()
            // An unanswered start may still have begun, so it is withdrawn.
            return cancelHeading(nowMs).also { message = "The rover did not answer. Heading cancel requested." }
        }
        val current = report?.takeIf { it.receivedAtMs > stop }
        if (current != null && (!current.armed ||
                (headingRequestId == null && current.progress?.headingDrive?.state?.let { it != "running" } == true))) {
            headingStopAtMs = null
        } else if (nowMs - stop >= STOP_CONFIRM_MS) {
            headingStopAtMs = null
            headingRequestId = null
            token?.let {
                return endGoal(it, nowMs, "The rover did not report that the heading drive stopped. Disarm requested.")
            }
        }
        return emptyList()
    }

    private fun headingDriveBlock(nowMs: Long): String? {
        val current = report
        return moveBlock(nowMs)?.text ?: when {
            goal != Goal.RUNNING || !forMission || !armedHere || current?.armed != true -> "Set guided mode, then arm."
            headingRequestId != null || headingStopAtMs != null || missionRequest != null || missionStopAtMs != null ||
                disarmToken != null -> "Wait for the last step to finish."
            current.progress?.headingDrive == null -> "The rover does not report heading drives."
            current.progress.headingDrive.state == "running" -> "The heading drive is running."
            current.progress.mission?.state == "running" -> "A mission is running. Pause or abort it first."
            !current.imuOk -> IMU_LOST
            current.rtk != RTK_FIXED -> "Wait for RTK fixed."
            else -> null
        }
    }

    private fun sensorMissing(): String? = when {
        report?.imuOk != true -> IMU_LOST
        report?.gpsOk != true -> "The GPS has no RTK. Start NTRIP corrections."
        else -> null
    }

    private fun headingMissing(): String? = when {
        report?.progress?.headingDrive?.state == "running" -> "Wait for the heading drive to finish."
        report?.progress?.headingUsable != true -> "The rover has no heading yet. Set the heading first."
        else -> null
    }

    fun startMission(nowMs: Long) = moveMission("start", nowMs)

    fun resumeMission(nowMs: Long) = moveMission("resume", nowMs)

    private fun moveMission(action: String, nowMs: Long): List<RoverBenchCommand> {
        val held = token ?: return emptyList()
        missionMoveBlock(action, nowMs)?.let { message = it; return emptyList() }
        missionStarted = true
        missionSeenRunning = false
        message = "Mission $action requested. The wheels will turn."
        return listOf(missionCommand(held, action, nowMs))
    }

    fun pauseMission(nowMs: Long) = stopMission("pause", nowMs)

    fun abortMission(nowMs: Long) = stopMission("abort", nowMs)

    /** Never waits for another request. If telemetry does not show the stop, the rover is disarmed. */
    private fun stopMission(action: String, nowMs: Long): List<RoverBenchCommand> {
        val held = token ?: return emptyList()
        missionStopAtMs = nowMs
        message = "Mission $action requested. The rover stays armed."
        return listOf(missionCommand(held, action, nowMs))
    }

    private fun missionCommand(held: String, action: String, nowMs: Long, upload: RoverMissionPlan? = null,
        route: List<RoverPoint>? = null, fields: String = ""): RoverBenchCommand {
        refusal = null
        return command(held, "mission", "\"action\":\"$action\"$fields").also {
            missionRequest = MissionRequest(action, "$requestPrefix-$sequence", nowMs, upload, route)
        }
    }

    private fun observeMissionReply(reply: RoverCommandReply) {
        val request = missionRequest?.takeIf { it.requestId == reply.requestId } ?: return
        missionRequest = null
        if (!reply.ok) {
            message = "The rover refused the mission ${request.action}."
            return
        }
        when (request.action) {
            "upload" -> {
                storedMission = request.upload
                storedRoute = request.route
                message = "The rover stored ${request.upload?.points} points."
            }
            "get" -> {
                // Reading back the mission this session uploaded does not make its route unknown.
                if (reply.plan?.id != storedMission?.id) storedRoute = null
                storedMission = reply.plan
                message = reply.plan?.let { "The rover has ${it.points} points stored." } ?: "The rover has no mission stored."
            }
            else -> message = "The rover accepted the mission ${request.action}."
        }
    }

    private fun continueMission(nowMs: Long): List<RoverBenchCommand> {
        missionRequest?.let {
            if (nowMs - it.sentAtMs >= if (it.action == "upload") UPLOAD_CONFIRM_MS else CONFIRM_MS) {
                missionRequest = null
                message = if (it.action == "upload") "The rover did not confirm the upload. Tap Check stored mission."
                    else "The rover did not answer the mission ${it.action}."
            }
        }
        val stop = missionStopAtMs ?: return emptyList()
        val current = report?.takeIf { it.receivedAtMs > stop }
        if (current != null && (!current.armed ||
                // The reply comes first: a report from before a start arrived would also say "not running".
                (missionRequest == null && current.progress?.mission?.state?.let { it != "running" } == true))) {
            missionStopAtMs = null
        } else if (nowMs - stop >= STOP_CONFIRM_MS) {
            missionStopAtMs = null
            token?.let { return endGoal(it, nowMs, "The rover did not report that the mission stopped. Disarm requested.") }
        }
        return emptyList()
    }

    private fun missionPrepareBlock(nowMs: Long): String? {
        val current = report
        val mission = current?.progress?.mission
        return when {
            linkBlock(nowMs) != null || current == null -> linkBlock(nowMs)?.text
            mission == null -> "The rover does not report its mission system."
            goal != Goal.NONE || disarmToken != null || armSentAtMs != null || missionRequest != null ->
                "Wait for the last step to finish."
            current.armed -> "Disarm the rover before you change or set up a mission."
            mission.state == "running" -> "A mission is running. Abort it first."
            speedBlock() != null -> speedBlock()
            current.progress.goalState == "active" -> "The rover still has a target. Disarm to delete it."
            else -> null
        }
    }

    private fun storedMissionBlock(): String? {
        val stored = storedMission
        val progress = report?.progress
        return when {
            stored == null -> "Upload a plan, or tap Check stored mission."
            stored.points == 0 -> "The stored mission has no points."
            progress?.mission?.id != stored.id -> "The rover reports a different mission. Tap Check stored mission."
            else -> speedBlock() ?: progress.speedSetMps?.takeIf { abs(it - (autoSpeed ?: 0.0)) > SPEED_ROUNDING }
                ?.let { "The rover reports a different speed: %.2f m/s. Set the speed again.".format(Locale.ROOT, it) }
        }
    }

    private fun missionMoveBlock(action: String, nowMs: Long): String? {
        val state = report?.progress?.mission?.state
        return moveBlock(nowMs)?.text ?: when {
            goal != Goal.RUNNING || !forMission || !armedHere || report?.armed != true -> "Set guided mode, then arm."
            missionRequest != null || missionStopAtMs != null || disarmToken != null || headingRequestId != null ||
                headingStopAtMs != null -> "Wait for the last step to finish."
            sensorMissing() != null -> sensorMissing()
            headingMissing() != null -> headingMissing()
            action == "resume" && state != "paused" -> "The mission is not paused."
            action == "start" && state !in setOf("ready", "complete", "aborted") -> "The mission is not ready to start."
            else -> storedMissionBlock()
        }
    }

    /** One control at a time: a second finger is ignored rather than mixed in. */
    fun hold(id: String, forwardMps: Double, turnRadps: Double) {
        if (token == null || (holder != null && holder != id)) return
        holder = id
        vx = forwardMps
        omega = turnRadps
    }

    /** Release is the only way to clear a latched stop. */
    fun release(id: String): List<RoverBenchCommand> {
        if (holder != id) return emptyList()
        holder = null
        latched = false
        vx = 0.0
        omega = 0.0
        return endStream(sendsZero = true)
    }

    /** Sends at most one motion command per call, so a late tick cannot cause a burst. */
    fun tick(nowMs: Long): List<RoverBenchCommand> {
        val gap = lastTickMs?.let { nowMs - it }
        lastTickMs = nowMs
        val commands = mutableListOf<RoverBenchCommand>()
        commands += checkLink(nowMs)
        commands += continueStop(nowMs)
        continueClear(nowMs)
        commands += continueMission(nowMs)
        commands += continueHeading(nowMs)
        commands += continueDisarm(nowMs)
        val held = token ?: return commands

        if (!speedAsked && linkBlock(nowMs) == null) {
            speedAsked = true
            commands += speedCommand(held, AUTO_START_SPEED_MPS, nowMs)
        }
        speedRequest?.let {
            if (nowMs - it.sentAtMs >= CONFIRM_MS) {
                speedRequest = null
                message = "The rover did not confirm the speed. Set it again."
            }
        }

        ownerSentAtMs?.let { sent ->
            if (nowMs - sent >= CONFIRM_MS) {
                ownerSentAtMs = null
                message = "The rover did not report app control."
            }
        }

        armSentAtMs?.let { sent ->
            if (nowMs - sent >= CONFIRM_MS) {
                // Withdraw the request so that it cannot take effect unnoticed later.
                armSentAtMs = null
                goal = Goal.NONE
                commands += startDisarm(held, nowMs)
                message = "The rover did not report armed. Read the rover's reason, then try again."
            }
        }

        if (goal == Goal.SENT || goal == Goal.ACCEPTED || goal == Goal.MODE_SENT) {
            if (nowMs - goalStepAtMs >= CONFIRM_MS) {
                commands += endGoal(held, nowMs, if (forMission) "The rover did not enter guided mode. Disarm requested."
                    else "The rover did not start the target. Disarm requested.")
            } else if (goal == Goal.ACCEPTED && linkBlock(nowMs) == null && (armedHere || goalBeforeArm)) {
                goal = Goal.MODE_SENT
                goalStepAtMs = nowMs
                message = "Guided mode requested."
                commands += command(held, "set_mode", "\"mode\":$MODE_GUIDED")
                goalRequestId = "$requestPrefix-$sequence"
            }
        } else if (goal == Goal.READY && armSentAtMs == null && nowMs - goalStepAtMs >= READY_MS) {
            commands += endGoal(held, nowMs, "This expired because the rover was not armed. Set it up again.")
        }
        // The rover disarms after 3 seconds of silence. Without app control the ping would hide a lost app.
        if (linkBlock(nowMs) == null && nowMs - lastPingMs >= PING_PERIOD_MS) {
            lastPingMs = nowMs
            commands += ping(held)
        }

        if (holder == null || latched) return commands
        val block = if (streaming && gap != null && gap !in 0..MAX_TICK_GAP_MS) RoverBenchBlock.APP_STALLED
            else driveBlock(nowMs)
        if (block != null) {
            commands += endStream(block.sendsZero)
            latched = true
            message = "Stopped: ${block.text}. Release the control before driving again."
            return commands
        }
        if (lastSentMs?.let { nowMs - it < SEND_PERIOD_MS } == true) return commands
        lastSentMs = nowMs
        streaming = true
        message = "Driving. Release to stop."
        commands += motion(held, vx, omega)
        return commands
    }

    private fun checkLink(nowMs: Long): List<RoverBenchCommand> =
        if (token == null || (!hadControl && offersControl(nowMs))) emptyList()
        else linkBlock(nowMs)?.let { lock(it, nowMs) }.orEmpty()

    /** True only when `auto` ownership is the single reason the link cannot be used. */
    private fun offersControl(nowMs: Long): Boolean {
        val current = report ?: return false
        return current.controlOwner == "auto" && linkBlock(nowMs) == RoverBenchBlock.NOT_OWNER && current.esp32Ok
    }

    private fun takeControlBlock(nowMs: Long): String? = when {
        !offersControl(nowMs) -> linkBlock(nowMs)?.text ?: "The app already has control."
        ownerSentAtMs != null || disarmToken != null -> "Wait for the last request to finish."
        report?.armed != false -> "Disarm the rover before taking control."
        else -> null
    }

    private fun linkBlock(nowMs: Long): RoverBenchBlock? {
        val current = report ?: return RoverBenchBlock.NO_REPORT
        return when {
            nowMs - current.receivedAtMs !in 0..MAX_REPORT_AGE_MS -> RoverBenchBlock.STALE_REPORT
            current.estop -> RoverBenchBlock.ESTOP
            current.controlOwner == null -> RoverBenchBlock.OWNER_UNKNOWN
            current.controlOwner != "app_only" -> RoverBenchBlock.NOT_OWNER
            !current.esp32Ok -> RoverBenchBlock.ESP32_LOST
            else -> null
        }
    }

    /** Stricter than [linkBlock]: starting or steering needs a report from the last second and a working remote. */
    private fun moveBlock(nowMs: Long): RoverBenchBlock? = linkBlock(nowMs) ?: report?.let {
        when {
            nowMs - it.receivedAtMs > MAX_MOVE_AGE_MS -> RoverBenchBlock.LATE_REPORT
            !it.remoteOk -> RoverBenchBlock.REMOTE_LOST
            else -> null
        }
    }

    private fun armBlock(nowMs: Long): String? {
        val current = report
        return when {
            moveBlock(nowMs) != null || current == null -> moveBlock(nowMs)?.text
            armSentAtMs != null || disarmToken != null -> "Wait for the last request to finish."
            current.armed -> RoverBenchBlock.NOT_ARMED_HERE.text
            goal != Goal.NONE && goal != Goal.READY -> "Wait for the last request to finish."
            goal == Goal.READY && current.mode == MODE_GUIDED -> null
            current.mode !in setOf(MODE_DISARMED, MODE_MANUAL) -> RoverBenchBlock.NOT_MANUAL.text
            else -> null
        }
    }

    private fun goalBlock(nowMs: Long): String? {
        val current = report
        return when {
            moveBlock(nowMs) != null || current == null -> moveBlock(nowMs)?.text
            goal != Goal.NONE || disarmToken != null || armSentAtMs != null -> "Wait for the last request to finish."
            current.armed && !armedHere -> RoverBenchBlock.NOT_ARMED_HERE.text
            current.mode != MODE_MANUAL && (current.armed || current.mode != MODE_DISARMED) -> RoverBenchBlock.NOT_MANUAL.text
            holder != null -> "Release the drive control first."
            else -> sensorMissing() ?: headingMissing() ?: speedBlock()
        }
    }

    private fun endGoal(held: String, nowMs: Long, why: String): List<RoverBenchCommand> {
        goal = Goal.NONE
        message = why
        return listOf(startDisarm(held, nowMs))
    }

    private fun targetReady(nowMs: Long) {
        goal = Goal.READY
        goalStepAtMs = nowMs
        message = if (forMission) "Guided mode is set. Tap Arm. The rover then waits for your next step."
            else "The rover has the target. Tap Arm to start: the wheels will turn."
    }

    /**
     * Adds up the GPS track of a target while the rover is armed in guided mode. A position counts only
     * once it is clearly away from the last counted one, because GPS noise would otherwise add distance
     * while the rover stands still. Positions without RTK are too coarse and are skipped.
     */
    private fun measureTravel(value: RoverBenchReport) {
        if (goal == Goal.NONE || forMission || value.rtk < RTK_FLOAT) return
        if (value.latitude == 0.0 && value.longitude == 0.0) return
        val from = travelFrom
        if (from == null || !value.armed || value.mode != MODE_GUIDED) {
            travelFrom = value
            return
        }
        val step = metres(from.latitude, from.longitude, value.latitude, value.longitude)
        val clear = if (minOf(from.rtk, value.rtk) >= RTK_FIXED) FIXED_STEP_M else FLOAT_STEP_M
        if (step >= clear) {
            travelled = (travelled ?: 0.0) + step
            travelFrom = value
        } else if (travelled == null) travelled = 0.0
    }

    private fun metres(fromLat: Double, fromLon: Double, toLat: Double, toLon: Double): Double {
        val north = (toLat - fromLat) * METRES_PER_DEGREE
        val east = (toLon - fromLon) * METRES_PER_DEGREE * cos(Math.toRadians(fromLat))
        return hypot(north, east)
    }

    /** The builder's ping carries no command name or other field. */
    private fun ping(held: String): RoverBenchCommand {
        sequence++
        return RoverBenchCommand("rover/v1/cmd/ping", "{\"token\":\"$held\",\"req_id\":\"$requestPrefix-$sequence\"}")
    }

    private fun driveBlock(nowMs: Long): RoverBenchBlock? {
        moveBlock(nowMs)?.let { return it }
        val current = report ?: return RoverBenchBlock.NO_REPORT
        return when {
            !current.armed || disarmToken != null -> RoverBenchBlock.NOT_ARMED
            !armedHere -> RoverBenchBlock.NOT_ARMED_HERE
            goal != Goal.NONE -> RoverBenchBlock.GOAL_RUNNING
            current.mode != MODE_MANUAL -> RoverBenchBlock.NOT_MANUAL
            !vx.isFinite() || !omega.isFinite() ||
                abs(vx) > BENCH_MAX_SPEED_MPS || abs(omega) > BENCH_MAX_TURN_RADPS -> RoverBenchBlock.INVALID_INPUT
            else -> null
        }
    }

    private fun startDisarm(held: String, nowMs: Long): RoverBenchCommand {
        disarmToken = held
        disarmStartedAtMs = nowMs
        disarmLastSentAtMs = nowMs
        return command(held, "arm", "\"arm\":false")
    }

    /** Repeats a disarm until telemetry confirms it, another owner takes over, or time runs out. */
    private fun continueDisarm(nowMs: Long): List<RoverBenchCommand> {
        val held = disarmToken ?: return emptyList()
        val fresh = report?.takeIf { nowMs - it.receivedAtMs in 0..MAX_REPORT_AGE_MS && it.receivedAtMs > disarmStartedAtMs }
        return when {
            // The rover clears a latched USB-loss stop on arm=false, so a retry must not reach it.
            // This check comes first because a latched rover also reports disarmed.
            fresh != null && fresh.estop -> { disarmToken = null; emptyList() }
            fresh != null && !fresh.armed -> {
                disarmToken = null
                message = "The rover reports disarmed."
                emptyList()
            }
            fresh != null && fresh.controlOwner != "app_only" -> { disarmToken = null; emptyList() }
            nowMs - disarmStartedAtMs >= CONFIRM_MS -> {
                disarmToken = null
                message = "Disarm was not confirmed. Use the R12 E-stop."
                emptyList()
            }
            nowMs - disarmLastSentAtMs >= DISARM_RETRY_MS -> {
                disarmLastSentAtMs = nowMs
                listOf(command(held, "arm", "\"arm\":false"))
            }
            else -> emptyList()
        }
    }

    /** A zero only ends a stream that was running; it is never sent unprompted. */
    private fun endStream(sendsZero: Boolean): List<RoverBenchCommand> {
        val wasStreaming = streaming
        streaming = false
        lastSentMs = null
        val held = token
        return if (wasStreaming && sendsZero && held != null) listOf(motion(held, 0.0, 0.0)) else emptyList()
    }

    private fun motion(held: String, forward: Double, turn: Double) = command(held, "manual",
        "\"vx\":%.3f,\"vy\":0.000,\"omega\":%.3f".format(Locale.ROOT, forward, turn))

    /** Request IDs carry a random prefix because the rover rejects IDs it has already seen. */
    private fun command(held: String, name: String, fields: String): RoverBenchCommand {
        sequence++
        return RoverBenchCommand("rover/v1/cmd/$name",
            "{\"cmd\":\"$name\",\"token\":\"$held\",$fields,\"req_id\":\"$requestPrefix-$sequence\"}")
    }

    private class SpeedRequest(val requestId: String, val speedMps: Double, val sentAtMs: Long)

    private class MissionRequest(val action: String, val requestId: String, val sentAtMs: Long,
        val upload: RoverMissionPlan? = null, val route: List<RoverPoint>? = null)

    private enum class Goal { NONE, SENT, ACCEPTED, MODE_SENT, READY, RUNNING }

    private companion object {
        const val STOP_UNCONFIRMED = "E-stop was not confirmed. Use the R12 E-stop or cut motor power."
        const val MODE_GUIDED = 4
        const val GOAL_ARRIVED = "arrived"
        /** An app limit, so that a forgotten target cannot start on a much later arm. */
        const val RTK_FIXED = 3
        const val RTK_FLOAT = 2
        /** Chosen above the usual noise of each fix, not measured on this rover. */
        const val FIXED_STEP_M = 0.1
        const val FLOAT_STEP_M = 0.5
        const val IMU_LOST = "The IMU is not reported OK."
        const val UPLOAD_CONFIRM_MS = 15_000L
        const val STOP_CONFIRM_MS = 2_000L
        const val SPEED_ROUNDING = 0.006
        const val READY_MS = 60_000L
        const val PING_PERIOD_MS = 1_000L
        const val METRES_PER_DEGREE = 111_320.0
        const val MODE_DISARMED = 0
        const val MODE_MANUAL = 1
        const val SEND_PERIOD_MS = 100L
        const val MAX_TICK_GAP_MS = 300L
        /** The owner's limit for "connection lost". */
        const val MAX_REPORT_AGE_MS = 2_000L
        const val MAX_MOVE_AGE_MS = 1_000L
        const val CONFIRM_MS = 3_000L
        const val DISARM_RETRY_MS = 500L
    }
}
