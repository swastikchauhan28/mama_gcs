package com.mamadrones.gcs.data.mavlink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SimulatorAuthorityGateTest {
    private val sent = mutableListOf<ByteArray>()
    private val control = SimulatorRoverControl(SimulatorFrameSink { sent += it })
    private val gate = SimulatorAuthorityGate(control, expectedSource = "fixture-authority")

    @Test fun rcOwnsControlWhileHeartbeatObservationContinues() {
        ready()
        gate.observeHeartbeat(heartbeat(), 110)
        assertEquals(SimAuthorityState.RC_MONITORING, gate.state)
        assertEquals(SimControlStatus.READY, gate.controlStatus)
        assertFalse(gate.requestGuided(7, 111))
        assertTrue(sent.isEmpty())
    }

    @Test fun matchingFreshHandoverGrantsOneLeaseAndGuidedRequest() {
        val token = grant()
        assertTrue(token > 0)
        assertEquals(SimAuthorityState.APP_CONTROL, gate.state)
        assertFalse(gate.requestGuided(8, 103))
        assertTrue(gate.requestGuided(7, 103))
        assertEquals(SimControlStatus.GUIDED_PENDING, gate.controlStatus)
        assertEquals(1, sent.size)
        gate.observeAck(1, 1, 176, 0, 104)
        gate.observeHeartbeat(heartbeat(mode = 15), 105)
        assertEquals(SimControlStatus.GUIDED, gate.controlStatus)
        assertFalse(gate.requestGuided(7, 106))
    }

    @Test fun foreignFutureAndOutOfOrderClaimsCannotGrant() {
        ready()
        val token = gate.beginHandover(7, 101)
        assertNotNull(token)
        gate.observeAuthority(claim(SimAuthorityOwner.APP, token!!, 102, "foreign"), 102)
        gate.observeAuthority(claim(SimAuthorityOwner.APP, token, 105), 103)
        gate.observeAuthority(claim(SimAuthorityOwner.APP, token, 100), 103)
        assertEquals(SimAuthorityState.HANDOVER_PENDING, gate.state)
        assertFalse(gate.requestGuided(7, 103))
        gate.observeAuthority(claim(SimAuthorityOwner.APP, token, 104), 104)
        assertEquals(SimAuthorityState.APP_CONTROL, gate.state)
        assertTrue(sent.isEmpty())
    }

    @Test fun wrongTokenCancelsRequestAndCannotBeReplayed() {
        ready()
        val token = gate.beginHandover(7, 101)!!
        gate.observeAuthority(claim(SimAuthorityOwner.APP, token + 1, 102), 102)
        assertEquals(SimAuthorityState.UNVERIFIED, gate.state)
        gate.observeAuthority(claim(SimAuthorityOwner.APP, token, 103), 103)
        assertFalse(gate.requestGuided(7, 104))
        assertTrue(sent.isEmpty())
        gate.observeAuthority(claim(SimAuthorityOwner.RC, at = 105), 105)
        val replacement = gate.beginHandover(7, 106)
        assertNotNull(replacement)
        assertFalse(replacement == token)
    }

    @Test fun handoverExpiresWithoutGrantOrCommand() {
        ready()
        val token = gate.beginHandover(7, 101)!!
        gate.tick(1_602)
        assertEquals(SimAuthorityState.RC_MONITORING, gate.state)
        gate.observeAuthority(claim(SimAuthorityOwner.APP, token, 1_603), 1_603)
        assertFalse(gate.requestGuided(7, 1_604))
        assertTrue(sent.isEmpty())
    }

    @Test fun rcConflictRevokesLeaseAndHoldsWithoutClaimingPhysicalStop() {
        grant()
        assertTrue(gate.requestGuided(7, 103))
        gate.observeAuthority(claim(SimAuthorityOwner.RC, at = 104), 104)
        assertEquals(SimAuthorityState.REVOKED, gate.state)
        assertEquals(SimControlStatus.STOP_PENDING, gate.controlStatus)
        assertEquals(2, sent.size)
        assertFalse(gate.requestGuided(7, 105))
        gate.observeAck(1, 1, 176, 0, 106)
        gate.observeHeartbeat(heartbeat(), 107)
        assertEquals(SimControlStatus.STOP_CONFIRMED, gate.controlStatus)
        assertEquals(SimAuthorityState.REVOKED, gate.state)
    }

    @Test fun unknownAuthorityRevokesAndMissingHoldAckStaysUnconfirmed() {
        grant()
        gate.observeAuthority(claim(SimAuthorityOwner.UNKNOWN, at = 104), 104)
        assertEquals(SimAuthorityState.REVOKED, gate.state)
        assertEquals(SimControlStatus.STOP_PENDING, gate.controlStatus)
        gate.observeHeartbeat(heartbeat(), 1_000)
        gate.tick(1_605)
        assertEquals(SimControlStatus.STOP_UNCONFIRMED, gate.controlStatus)
        assertFalse(gate.requestGuided(7, 1_606))
        assertEquals(1, sent.size)
    }

    @Test fun armedRoverAndStaleClaimCannotBeginHandover() {
        gate.observeHeartbeat(MavlinkMessage.Heartbeat(1, 1, 4, 10, 3, 128, 4, 3), 100)
        gate.observeAuthority(claim(SimAuthorityOwner.RC, at = 100), 100)
        assertNull(gate.beginHandover(7, 101))
        assertTrue(sent.isEmpty())

        val freshController = SimulatorRoverControl(SimulatorFrameSink { sent += it })
        val freshGate = SimulatorAuthorityGate(freshController, "fixture-authority")
        freshGate.observeHeartbeat(heartbeat(), 100)
        freshGate.observeAuthority(claim(SimAuthorityOwner.RC, at = 100), 2_101)
        assertEquals(SimAuthorityState.UNVERIFIED, freshGate.state)
        assertNull(freshGate.beginHandover(7, 2_101))
    }

    @Test fun authoritySilenceRevokesAndRequestsHoldOnlyWithFreshHeartbeat() {
        grant()
        gate.observeHeartbeat(heartbeat(), 2_050)
        gate.tick(2_103)
        assertEquals(SimAuthorityState.REVOKED, gate.state)
        assertEquals(SimControlStatus.STOP_PENDING, gate.controlStatus)
        assertEquals(1, sent.size)
        assertFalse(gate.requestGuided(7, 2_104))
    }

    @Test fun lateAppRefreshCannotReviveAnExpiredLease() {
        val token = grant()
        gate.observeHeartbeat(heartbeat(), 2_050)
        gate.observeAuthority(claim(SimAuthorityOwner.APP, token, 2_103), 2_103)
        assertEquals(SimAuthorityState.REVOKED, gate.state)
        assertEquals(SimControlStatus.STOP_PENDING, gate.controlStatus)
        assertFalse(gate.requestGuided(7, 2_104))
        assertEquals(1, sent.size)
    }

    @Test fun backgroundCancelsPendingAndRevokesActiveLease() {
        ready()
        assertNotNull(gate.beginHandover(7, 101))
        gate.background(102)
        assertEquals(SimAuthorityState.UNVERIFIED, gate.state)
        assertTrue(sent.isEmpty())
        gate.observeAuthority(claim(SimAuthorityOwner.RC, at = 103), 103)
        val token = gate.beginHandover(7, 104)!!
        gate.observeAuthority(claim(SimAuthorityOwner.APP, token, 105), 105)
        gate.background(106)
        assertEquals(SimAuthorityState.REVOKED, gate.state)
        assertEquals(SimControlStatus.STOP_PENDING, gate.controlStatus)
        assertEquals(1, sent.size)
        assertFalse(gate.requestGuided(7, 107))
    }

    @Test fun socketLossRevokesWithoutSendingHoldAndRequiresNewSession() {
        grant()
        gate.connectionClosed()
        assertEquals(SimAuthorityState.LINK_LOST, gate.state)
        assertEquals(SimControlStatus.LINK_LOST, gate.controlStatus)
        assertTrue(sent.isEmpty())
        assertFalse(gate.requestGuided(7, 103))
        gate.observeAuthority(claim(SimAuthorityOwner.RC, at = 104), 104)
        assertNull(gate.beginHandover(8, 105))
    }

    @Test fun controllerCommandTimeoutAlsoRevokesAuthority() {
        grant()
        assertTrue(gate.requestGuided(7, 103))
        gate.observeHeartbeat(heartbeat(), 1_500)
        gate.tick(1_604)
        assertEquals(SimAuthorityState.REVOKED, gate.state)
        assertEquals(SimControlStatus.STOP_PENDING, gate.controlStatus)
        assertEquals(2, sent.size)
    }

    private fun ready() {
        gate.observeHeartbeat(heartbeat(), 100)
        gate.observeAuthority(claim(SimAuthorityOwner.RC, at = 100), 100)
    }

    private fun grant(): Long {
        ready()
        val token = gate.beginHandover(7, 101)!!
        gate.observeAuthority(claim(SimAuthorityOwner.APP, token, 102), 102)
        return token
    }

    private fun claim(owner: SimAuthorityOwner, token: Long = 0, at: Long,
                      source: String = "fixture-authority") =
        SimAuthorityClaim(source, owner, token, at)

    private fun heartbeat(mode: Long = 4) =
        MavlinkMessage.Heartbeat(1, 1, mode, 10, 3, 0, 4, 3)
}
