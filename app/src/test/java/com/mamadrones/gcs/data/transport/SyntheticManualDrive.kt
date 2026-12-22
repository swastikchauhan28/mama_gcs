package com.mamadrones.gcs.data.transport

import java.util.Locale
import kotlin.math.abs

/**
 * Phase 354 test-source model only. It opens no socket or Zenoh session, and production code
 * cannot import it. Limits and timings are test assumptions, not approved rover values.
 */
internal const val MANUAL_KEY = "rover/v1/cmd/manual"
internal const val MAX_VX = 0.35
internal const val MAX_OMEGA = 0.5
internal const val SEND_PERIOD_MS = 100L
internal const val MAX_TICK_GAP_MS = 300L
internal const val MAX_REPORT_AGE_MS = 1_000L
internal const val ROVER_WATCHDOG_MS = 400L

/** [controlOwner] is null when unknown. The telemetry the app parses today has no such field. */
internal data class DriveReport(
    val receivedAtMs: Long,
    val mode: Int = 1,
    val armed: Boolean = true,
    val estop: Boolean = false,
    val esp32Ok: Boolean = true,
    val controlOwner: String? = "app_only",
)

internal enum class DriveBlock(val sendsZero: Boolean) {
    NO_REPORT(true), STALE_REPORT(true), NOT_MANUAL(false), NOT_ARMED(false), ESTOP(false),
    ESP32_LOST(false), NOT_OWNER(false), INVALID_INPUT(true), APP_STALLED(true),
    BACKGROUND(true), RELEASED(true),
}

internal class ManualDriveSender(private val token: String) {
    private var report: DriveReport? = null
    private var held = false
    private var latched = false
    private var streaming = false
    private var vx = 0.0
    private var omega = 0.0
    private var lastSentMs: Long? = null
    private var lastTickMs: Long? = null
    private var sequence = 0
    var lastBlock: DriveBlock? = null
        private set

    fun observe(value: DriveReport) { report = value }

    fun hold(forwardMps: Double, turnRadps: Double = 0.0) {
        held = true; vx = forwardMps; omega = turnRadps
    }

    /** Release is the only way to clear a latched stop. */
    fun release(): String? {
        held = false
        latched = false
        lastBlock = DriveBlock.RELEASED
        return endStream(sendsZero = true)
    }

    fun background(): String? = block(DriveBlock.BACKGROUND)

    /** Returns at most one payload per call, so a late tick cannot send a burst. */
    fun tick(nowMs: Long): String? {
        val gap = lastTickMs?.let { nowMs - it }
        lastTickMs = nowMs
        if (!held || latched) return null
        val reason = if (streaming && gap != null && gap !in 0..MAX_TICK_GAP_MS) DriveBlock.APP_STALLED
            else blockReason(nowMs)
        if (reason != null) return block(reason)
        lastBlock = null
        if (lastSentMs?.let { nowMs - it < SEND_PERIOD_MS } == true) return null
        lastSentMs = nowMs
        streaming = true
        return payload(vx, omega)
    }

    private fun blockReason(nowMs: Long): DriveBlock? {
        val current = report ?: return DriveBlock.NO_REPORT
        return when {
            nowMs - current.receivedAtMs !in 0..MAX_REPORT_AGE_MS -> DriveBlock.STALE_REPORT
            current.estop -> DriveBlock.ESTOP
            current.controlOwner != "app_only" -> DriveBlock.NOT_OWNER
            !current.esp32Ok -> DriveBlock.ESP32_LOST
            current.mode != 1 -> DriveBlock.NOT_MANUAL
            !current.armed -> DriveBlock.NOT_ARMED
            !vx.isFinite() || !omega.isFinite() || abs(vx) > MAX_VX || abs(omega) > MAX_OMEGA ->
                DriveBlock.INVALID_INPUT
            else -> null
        }
    }

    private fun block(reason: DriveBlock): String? {
        lastBlock = reason
        latched = held
        return endStream(reason.sendsZero)
    }

    /** A zero is sent only to end a stream that was running, never as an unsolicited command. */
    private fun endStream(sendsZero: Boolean): String? {
        val wasStreaming = streaming
        streaming = false
        lastSentMs = null
        return if (wasStreaming && sendsZero) payload(0.0, 0.0) else null
    }

    private fun payload(forward: Double, turn: Double): String {
        sequence++
        return "{\"token\":\"$token\",\"vx\":%.3f,\"vy\":0.000,\"omega\":%.3f,\"req_id\":\"m-$sequence\"}"
            .format(Locale.ROOT, forward, turn)
    }
}

/** Behavior still open on the real rover, so tests can show both outcomes. */
internal data class RoverPolicy(
    val latchAfterUsbLoss: Boolean,
    val r12OnlyBlocksSetSource: Boolean,
) {
    companion object {
        /** As described by the builder and owner on 2026-12-22. */
        val REPORTED = RoverPolicy(latchAfterUsbLoss = false, r12OnlyBlocksSetSource = false)
        val REQUESTED = RoverPolicy(latchAfterUsbLoss = true, r12OnlyBlocksSetSource = true)
    }
}

/** In-memory fake that applies reported rules. It is not evidence of real rover behavior. */
internal class FakeManualRover(private val token: String, private val policy: RoverPolicy) {
    private var nowMs = 0L
    private var lastManualMs: Long? = null
    private var commandedVx = 0.0
    private var usbConnected = true
    private var usbLatched = false
    var owner = "app_only"
        private set
    var estop = false
        private set
    var received = 0
        private set

    val wheelVx: Double
        get() = if (estop || !usbConnected || usbLatched || owner != "app_only" ||
            lastManualMs?.let { nowMs - it < ROVER_WATCHDOG_MS } != true) 0.0 else commandedVx

    fun advanceTo(value: Long) { require(value >= nowMs); nowMs = value }

    /** Manual has no acknowledgement, so refusal is deliberately invisible to the caller. */
    fun manual(payload: String?) {
        if (payload == null) return
        received++
        val match = FORMAT.matchEntire(payload) ?: return
        val (sentToken, vx) = match.destructured
        if (sentToken != token || owner == "r12_only") return
        commandedVx = vx.toDouble()
        lastManualMs = nowMs
    }

    fun setSource(sentToken: String, value: String): Boolean {
        if (sentToken != token || (owner == "r12_only" && policy.r12OnlyBlocksSetSource)) return false
        owner = value
        return true
    }

    fun r12Takeover() { owner = "r12_only" }
    fun pressEstop() { estop = true }
    fun clearEstop() { estop = false }
    fun unplugUsb() { usbConnected = false; usbLatched = policy.latchAfterUsbLoss }
    fun replugUsb() { usbConnected = true }

    fun report() = DriveReport(nowMs, estop = estop, esp32Ok = usbConnected, controlOwner = owner)

    private companion object {
        val FORMAT = Regex("""\{"token":"([^"]*)","vx":(-?\d+\.\d{3}),"vy":0\.000,""" +
            """"omega":-?\d+\.\d{3},"req_id":"m-\d+"\}""")
    }
}
