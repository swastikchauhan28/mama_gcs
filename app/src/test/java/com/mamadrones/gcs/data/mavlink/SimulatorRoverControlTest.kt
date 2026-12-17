package com.mamadrones.gcs.data.mavlink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SimulatorRoverControlTest {
    private val sent = mutableListOf<ByteArray>()
    private val control = SimulatorRoverControl(SimulatorFrameSink { sent += it })

    @Test fun rejectsForeignAndNonAutopilotHeartbeats() {
        control.observeHeartbeat(heartbeat(system = 2), 100)
        control.observeHeartbeat(heartbeat(component = 200), 101)
        control.observeHeartbeat(heartbeat(autopilot = 0), 102)
        control.observeHeartbeat(heartbeat(type = 2), 103)
        assertFalse(control.acquire(7, 104))
        assertEquals(SimControlStatus.UNAVAILABLE, control.status)
        assertTrue(sent.isEmpty())
    }

    @Test fun requiresSingleLeaseAndFreshDisarmedHold() {
        control.observeHeartbeat(heartbeat(mode = 15), 100)
        assertFalse(control.acquire(7, 100))
        control.observeHeartbeat(heartbeat(armed = true), 110)
        assertFalse(control.acquire(7, 110))
        control.observeHeartbeat(heartbeat(), 120)
        assertTrue(control.acquire(7, 120))
        val ready = SimulatorRoverControl(SimulatorFrameSink { sent += it })
        ready.observeHeartbeat(heartbeat(), 200)
        assertTrue(ready.acquire(7, 201))
        assertFalse(ready.acquire(8, 201))
        assertFalse(ready.requestGuided(8, 201))
        assertFalse(ready.release(8, 201))
        assertTrue(sent.isEmpty())
    }

    @Test fun guidedAndArmRequireAckAndMatchingHeartbeat() {
        control.observeHeartbeat(heartbeat(), 100)
        assertTrue(control.acquire(7, 100))
        assertTrue(control.requestGuided(7, 101))
        assertCommand(sent.single(), 176, 1f, 15f)
        // Independently generated with PyMAVLink 2.4.50 using a full 33-byte COMMAND_LONG payload.
        assertEquals(
            "fd21000000ffbe4c00000000803f000070410000000000000000000000000000000000000000b000010100eead",
            sent.single().joinToString("") { "%02x".format(it.toInt() and 255) },
        )
        assertFalse(control.requestArm(7, 102))
        control.observeAck(2, 1, 176, 0, 103)
        control.observeHeartbeat(heartbeat(mode = 15), 104)
        assertEquals(SimControlStatus.GUIDED_PENDING, control.status)
        control.observeAck(1, 1, 400, 0, 105)
        assertEquals(SimControlStatus.GUIDED_PENDING, control.status)
        control.observeAck(1, 1, 176, 0, 106)
        assertEquals(SimControlStatus.GUIDED, control.status)
        assertTrue(control.requestArm(7, 107))
        assertCommand(sent.last(), 400, 1f, 0f)
        control.observeAck(1, 1, 400, 0, 108)
        assertEquals(SimControlStatus.ARM_PENDING, control.status)
        control.observeHeartbeat(heartbeat(mode = 15, armed = true), 109)
        assertEquals(SimControlStatus.ARMED, control.status)
    }

    @Test fun releaseSendsHoldAndRevokesOwnerBeforeAcknowledgement() {
        control.observeHeartbeat(heartbeat(), 100)
        assertTrue(control.acquire(7, 100))
        assertTrue(control.requestGuided(7, 101))
        assertTrue(control.release(7, 102))
        assertEquals(SimControlStatus.STOP_PENDING, control.status)
        assertCommand(sent.last(), 176, 1f, 4f)
        assertFalse(control.requestGuided(7, 103))
        assertFalse(control.acquire(8, 103))
        control.observeAck(1, 1, 176, 0, 104)
        control.observeHeartbeat(heartbeat(mode = 4), 101)
        assertEquals(SimControlStatus.STOP_PENDING, control.status)
        control.observeHeartbeat(heartbeat(mode = 4), 105)
        assertEquals(SimControlStatus.STOP_CONFIRMED, control.status)
        assertTrue(control.acquire(8, 106))
    }

    @Test fun timeoutSendsHoldWhenFreshAndCannotClaimPhysicalStop() {
        control.observeHeartbeat(heartbeat(), 100)
        assertTrue(control.acquire(7, 100))
        assertTrue(control.requestGuided(7, 101))
        control.tick(1_602)
        assertEquals(SimControlStatus.STOP_PENDING, control.status)
        assertCommand(sent.last(), 176, 1f, 4f)
        control.tick(3_103)
        assertEquals(SimControlStatus.LINK_LOST, control.status)
        assertEquals(2, sent.size)
    }

    @Test fun backgroundAndLinkLossFailClosed() {
        control.observeHeartbeat(heartbeat(), 100)
        assertTrue(control.acquire(7, 100))
        assertTrue(control.background(7, 101))
        assertEquals(SimControlStatus.STOP_PENDING, control.status)
        val count = sent.size
        control.tick(2_102)
        assertEquals(SimControlStatus.LINK_LOST, control.status)
        assertEquals(count, sent.size)
        assertFalse(control.acquire(7, 2_103))
    }

    @Test fun stopTimeoutWithFreshLinkRemainsUnconfirmed() {
        control.observeHeartbeat(heartbeat(), 100)
        assertTrue(control.acquire(7, 100))
        assertTrue(control.release(7, 101))
        control.observeHeartbeat(heartbeat(), 1_000) // no ACK for HOLD
        control.tick(1_602)
        assertEquals(SimControlStatus.STOP_UNCONFIRMED, control.status)
        assertEquals(1, sent.size)
        assertFalse(control.acquire(8, 1_603))
    }

    @Test fun lostLinkCannotTransmitHold() {
        control.observeHeartbeat(heartbeat(), 100)
        assertTrue(control.acquire(7, 100))
        control.tick(2_101)
        assertEquals(SimControlStatus.LINK_LOST, control.status)
        assertTrue(sent.isEmpty())
    }

    @Test fun rejectedAckCannotAdvanceAndStopRejectionIsUnconfirmed() {
        control.observeHeartbeat(heartbeat(), 100)
        assertTrue(control.acquire(7, 100))
        assertTrue(control.requestGuided(7, 101))
        control.observeAck(1, 1, 176, 2, 102)
        assertEquals(SimControlStatus.STOP_PENDING, control.status)
        control.observeAck(1, 1, 176, 2, 103)
        assertEquals(SimControlStatus.STOP_UNCONFIRMED, control.status)
        assertFalse(control.acquire(8, 104))
    }

    @Test fun staleAckAndStaleHeartbeatCannotAdvance() {
        control.observeHeartbeat(heartbeat(), 100)
        assertTrue(control.acquire(7, 100))
        assertTrue(control.requestGuided(7, 101))
        control.observeAck(1, 1, 176, 0, 2_102)
        control.observeHeartbeat(heartbeat(mode = 15), 102)
        assertEquals(SimControlStatus.GUIDED_PENDING, control.status)
        control.tick(1_602)
        assertEquals(SimControlStatus.STOP_PENDING, control.status)
    }

    @Test fun sitlBootstrapRequiresFreshDisarmedHeartbeatAndMatchingHoldConfirmation() {
        assertFalse(control.prepareHold(100))
        control.observeHeartbeat(heartbeat(mode = 0), 100)
        assertTrue(control.prepareHold(101))
        assertCommand(sent.single(), 176, 1f, 4f)
        assertFalse(control.acquire(7, 102))
        control.observeAck(1, 1, 176, 0, 103)
        control.observeHeartbeat(heartbeat(mode = 4), 104)
        assertEquals(SimControlStatus.STOP_CONFIRMED, control.status)
        assertTrue(control.acquire(7, 105))
    }

    @Test fun socketClosureRevokesLeaseWithoutClaimingStop() {
        control.observeHeartbeat(heartbeat(), 100)
        assertTrue(control.acquire(7, 100))
        control.connectionClosed()
        assertEquals(SimControlStatus.LINK_LOST, control.status)
        assertFalse(control.requestGuided(7, 101))
        assertTrue(sent.isEmpty())
    }

    private fun assertCommand(frame: ByteArray, command: Int, p1: Float, p2: Float) {
        assertEquals(45, frame.size)
        assertEquals(0xFD, frame[0].toInt() and 0xFF)
        assertEquals(76, frame[7].toInt() and 0xFF)
        assertEquals(255, frame[5].toInt() and 0xFF)
        assertEquals(190, frame[6].toInt() and 0xFF)
        assertEquals(p1.toBits(), intAt(frame, 10))
        assertEquals(p2.toBits(), intAt(frame, 14))
        assertEquals(command, (frame[38].toInt() and 255) or ((frame[39].toInt() and 255) shl 8))
        assertEquals(1, frame[40].toInt() and 255)
        assertEquals(1, frame[41].toInt() and 255)
        val crc = MavlinkChecksum.calculate(frame.copyOfRange(1, 43), 152)
        assertEquals(crc, (frame[43].toInt() and 255) or ((frame[44].toInt() and 255) shl 8))
    }

    private fun intAt(bytes: ByteArray, start: Int): Int = (0..3).fold(0) { acc, i ->
        acc or ((bytes[start + i].toInt() and 255) shl (8 * i))
    }

    private fun heartbeat(
        system: Int = 1, component: Int = 1, autopilot: Int = 3, type: Int = 10,
        mode: Long = 4, armed: Boolean = false,
    ) = MavlinkMessage.Heartbeat(system, component, mode, type, autopilot,
        if (armed) 128 else 0, 4, 3)
}
