package com.mamadrones.gcs.data.mavlink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SimulatorMavlinkWireDecoderTest {
    private fun ack(system: Int = 1, component: Int = 1, targetSystem: Int = 255,
                    targetComponent: Int = 190): ByteArray {
        val payload = ByteArray(10)
        payload.putUInt16(0, 176)
        payload[8] = targetSystem.toByte()
        payload[9] = targetComponent.toByte()
        return mavlinkTestFrame(77, payload, 143, system, component)
    }

    @Test fun decodesSplitHeartbeatAndAck() {
        val decoder = SimulatorMavlinkWireDecoder()
        val heartbeat = heartbeatFrame(customMode = 4)
        val response = ack()
        assertTrue(decoder.feed(heartbeat.copyOfRange(0, 5)).isEmpty())
        assertEquals(5, decoder.pendingBytes)
        val events = decoder.feed(heartbeat.copyOfRange(5, heartbeat.size) + response)
        assertEquals(2, events.size)
        assertEquals(4L, (events[0] as SimulatorWireEvent.Heartbeat).message.customMode)
        assertEquals(176, (events[1] as SimulatorWireEvent.Ack).command)
        assertEquals(0, decoder.pendingBytes)
    }

    @Test fun rejectsCorruptionForeignSourceAndWrongAckTarget() {
        val decoder = SimulatorMavlinkWireDecoder()
        val corrupt = ack().also { it[12] = (it[12].toInt() xor 1).toByte() }
        assertTrue(decoder.feed(corrupt).isEmpty())
        assertTrue(decoder.feed(ack(system = 2)).isEmpty())
        assertTrue(decoder.feed(ack(component = 200)).isEmpty())
        assertTrue(decoder.feed(ack(targetSystem = 3)).isEmpty())
        assertTrue(decoder.feed(ack(targetComponent = 4)).isEmpty())
        assertEquals(0, decoder.pendingBytes)
        assertEquals(1, decoder.feed(ack()).size)
    }

    @Test fun ignoresUnsupportedFramesAndBoundsPendingBytes() {
        val decoder = SimulatorMavlinkWireDecoder()
        val unknown = mavlinkTestFrame(111, byteArrayOf(1, 2), 0)
        assertTrue(decoder.feed(unknown).isEmpty())
        val incomplete = byteArrayOf(0xFD.toByte(), 255.toByte())
        assertTrue(decoder.feed(incomplete).isEmpty())
        assertEquals(2, decoder.pendingBytes)
        decoder.reset()
        assertEquals(0, decoder.pendingBytes)
        assertTrue(decoder.feed(ByteArray(4096) { 0 }).isEmpty())
        assertEquals(0, decoder.pendingBytes)
        assertEquals(1, decoder.feed(heartbeatFrame()).size)
    }

    @Test fun rejectsIncompatibleAndTruncatedAck() {
        val decoder = SimulatorMavlinkWireDecoder()
        val incompatible = ack().also { it[2] = 2 }
        assertTrue(decoder.feed(incompatible).isEmpty())
        assertTrue(decoder.feed(mavlinkTestFrame(77, byteArrayOf(176.toByte(), 0), 143)).isEmpty())
        assertEquals(1, decoder.feed(ack()).size)
    }
}
