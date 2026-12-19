package com.mamadrones.gcs.data.transport

import org.junit.Assert.*
import org.junit.Test

/** Executable interpretation of a builder report. No sockets, SDK session or production imports. */
class ProtectedZenohContractFixtureTest {
    private val fixtureToken = "fixture-token-not-a-rover-secret"

    @Test fun missingAndWrongTokensCannotChangeFakeRoverState() {
        val peer = FakeReportedRover(fixtureToken)
        for (token in listOf(null, "wrong")) {
            val reply = peer.accept(Command("set_mode", token, "id-$token", mode = 4))
            assertFalse(reply.ok)
            assertEquals("unauthorized", reply.error)
            assertEquals(0, peer.telemetry().mode)
        }
    }

    @Test fun duplicateRequestIdIsRejectedAndAckAloneDoesNotConfirmMode() {
        val peer = FakeReportedRover(fixtureToken)
        val client = FakeClientReview(baselineSeq = peer.telemetry().seq, pendingId = "r-mode-4", desiredMode = 4)
        val ack = peer.accept(Command("set_mode", fixtureToken, "r-mode-4", mode = 4))
        assertTrue(ack.ok)
        assertEquals("r-mode-4", ack.reqId)
        assertEquals(0, ack.mode) // The builder's example reports old/current mode in the ack.
        assertFalse(client.observeAck(ack.copy(reqId = "another-request")))
        assertTrue(client.observeAck(ack))
        assertFalse(client.confirmed)
        assertFalse(peer.accept(Command("set_mode", fixtureToken, "r-mode-4", mode = 4)).ok)
        assertEquals("duplicate_req_id", peer.lastError)
        assertFalse(client.observeState(peer.telemetry()))
        peer.applyPendingMode()
        assertTrue(client.observeState(peer.telemetry()))
        assertTrue(client.confirmed)
    }

    @Test fun staleAndForeignTelemetryCannotCompleteRequest() {
        val peer = FakeReportedRover(fixtureToken)
        val client = FakeClientReview(peer.telemetry().seq, "request-2", 4)
        assertTrue(client.observeAck(peer.accept(Command("set_mode", fixtureToken, "request-2", mode = 4))))
        peer.applyPendingMode()
        val actual = peer.telemetry()
        assertFalse(client.observeState(actual.copy(seq = 0)))
        assertFalse(client.observeState(actual.copy(lastReqId = "someone-else")))
        assertFalse(client.observeState(actual.copy(mode = 1)))
        assertFalse(client.observeState(actual, receiveAgeMs = 2_501))
        assertTrue(client.observeState(actual))
    }

    @Test fun fakeManualOutputExpiresAtReportedWatchdogBoundary() {
        val peer = FakeReportedRover(fixtureToken)
        peer.accept(Command("manual", fixtureToken, "manual-1", vx = 0.2))
        assertEquals(0.2, peer.manualVx, 0.0)
        peer.advanceTo(399)
        assertEquals(0.2, peer.manualVx, 0.0)
        peer.advanceTo(400)
        assertEquals(0.0, peer.manualVx, 0.0)
    }

    @Test fun fakeAutonomousLossUsesReportedThreeSecondDeadline() {
        val peer = FakeReportedRover(fixtureToken)
        peer.startSyntheticAuto()
        peer.accept(Command("ping", fixtureToken, "ping-1"))
        peer.advanceTo(2_999)
        assertTrue(peer.telemetry().armed)
        peer.advanceTo(3_000)
        val state = peer.telemetry()
        assertFalse(state.armed)
        assertEquals(0, state.mode)
        assertEquals("app_link_lost", state.modeReason)
        assertFalse(state.appOk)
    }

    @Test fun syntheticPingsRefreshReportedAutonomousDeadline() {
        val peer = FakeReportedRover(fixtureToken)
        peer.startSyntheticAuto()
        peer.accept(Command("ping", fixtureToken, "ping-0"))
        peer.advanceTo(1_000)
        peer.accept(Command("ping", fixtureToken, "ping-1"))
        peer.advanceTo(3_999)
        assertTrue(peer.telemetry().armed)
        peer.advanceTo(4_000)
        assertFalse(peer.telemetry().armed)
    }

    @Test fun reportedRcTakeoverRemovesAppAuthority() {
        val peer = FakeReportedRover(fixtureToken)
        peer.startSyntheticAuto()
        peer.source = "app_only"
        peer.rcInput(ch7 = false, manualSwitch = false, stick = 0.8)
        assertEquals("app_only", peer.source)
        peer.rcInput(ch7 = true, manualSwitch = false, stick = 0.0)
        assertEquals("r12_only", peer.source)
        assertEquals(1, peer.telemetry().mode)
        assertEquals("rc_takeover_from_app_only", peer.telemetry().modeReason)
        assertFalse(peer.accept(Command("manual", fixtureToken, "after-takeover", vx = 0.4)).ok)

        val second = FakeReportedRover(fixtureToken)
        second.startSyntheticAuto()
        second.source = "app_only"
        second.rcInput(ch7 = false, manualSwitch = true, stick = 0.31)
        assertEquals("r12_only", second.source)
    }
}

private data class Command(val cmd: String, val token: String?, val reqId: String,
                           val mode: Int? = null, val vx: Double = 0.0)
private data class Reply(val ok: Boolean, val reqId: String, val mode: Int? = null,
                         val error: String? = null)
private data class ReportedState(val seq: Int, val lastReqId: String?, val mode: Int,
                                 val armed: Boolean, val modeReason: String?, val appOk: Boolean)

/** A bounded single-session fake. Its timing and authority rules are claims to verify on hardware. */
private class FakeReportedRover(private val token: String) {
    private val seen = HashSet<String>(32)
    private var nowMs = 0L
    private var lastManualMs: Long? = null
    private var lastAppMs: Long? = null
    private var pendingMode: Pair<Int, String>? = null
    private var seq = 0
    private var mode = 0
    private var armed = false
    private var lastReqId: String? = null
    private var modeReason: String? = null
    private var appOk = false
    var source = "auto"
    var manualVx = 0.0
        private set
    var lastError: String? = null
        private set

    fun telemetry() = ReportedState(seq, lastReqId, mode, armed, modeReason, appOk)

    fun accept(request: Command): Reply {
        val error = when {
            request.token != token -> "unauthorized"
            request.reqId.isBlank() -> "invalid_req_id"
            request.reqId in seen -> "duplicate_req_id"
            seen.size >= 32 -> "fixture_capacity"
            source == "r12_only" && request.cmd == "manual" -> "rc_has_control"
            else -> null
        }
        lastError = error
        if (error != null) return Reply(false, request.reqId, error = error)
        seen.add(request.reqId)
        lastAppMs = nowMs
        appOk = true
        when (request.cmd) {
            "set_mode" -> pendingMode = Pair(requireNotNull(request.mode), request.reqId)
            "manual" -> { manualVx = request.vx; lastManualMs = nowMs }
            "ping" -> Unit
            else -> return Reply(false, request.reqId, error = "unknown_command")
        }
        return Reply(true, request.reqId, mode = mode)
    }

    fun applyPendingMode() {
        val pending = requireNotNull(pendingMode)
        mode = pending.first
        lastReqId = pending.second
        pendingMode = null
        seq++
    }

    fun startSyntheticAuto() { mode = 4; armed = true; seq++ }

    fun advanceTo(absoluteMs: Long) {
        require(absoluteMs >= nowMs)
        nowMs = absoluteMs
        if (lastManualMs?.let { nowMs - it >= 400 } == true) manualVx = 0.0
        if (armed && mode == 4 && lastAppMs?.let { nowMs - it >= 3_000 } == true) {
            mode = 0; armed = false; appOk = false; modeReason = "app_link_lost"; seq++
        }
    }

    fun rcInput(ch7: Boolean, manualSwitch: Boolean, stick: Double) {
        if (source == "app_only" && (ch7 || (manualSwitch && kotlin.math.abs(stick) > 0.30))) {
            source = "r12_only"; mode = 1; modeReason = "rc_takeover_from_app_only"; seq++
        }
    }
}

/** Deliberately treats a matching ack as receipt only, never as a mode transition. */
private class FakeClientReview(private val baselineSeq: Int, private val pendingId: String,
                               private val desiredMode: Int) {
    private var acked = false
    var confirmed = false
        private set
    fun observeAck(reply: Reply): Boolean {
        acked = reply.ok && reply.reqId == pendingId
        return acked
    }
    fun observeState(state: ReportedState, receiveAgeMs: Long = 0): Boolean {
        confirmed = acked && receiveAgeMs in 0..2_500 && state.seq > baselineSeq &&
            state.lastReqId == pendingId &&
            state.mode == desiredMode
        return confirmed
    }
}
