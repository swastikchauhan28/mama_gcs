package com.mamadrones.gcs.data.transport

import java.util.UUID
import org.junit.Assert.*
import org.junit.Test

class RoverReceiveLinkGateTest {
    @Test fun oneReceivePathAtATimeAndOnlyItsOwnerCanRelease() {
        val bluetooth = "bluetooth-${UUID.randomUUID()}"
        val zenoh = "zenoh-${UUID.randomUUID()}"
        try {
            assertTrue(RoverReceiveLinkGate.tryAcquire(bluetooth, RoverReceiveLinkGate.Kind.T12_BLUETOOTH))
            assertEquals(RoverReceiveLinkGate.Kind.T12_BLUETOOTH, RoverReceiveLinkGate.activeKind())
            assertFalse(RoverReceiveLinkGate.tryAcquire(zenoh, RoverReceiveLinkGate.Kind.SECURE_ZENOH))
            RoverReceiveLinkGate.release(zenoh)
            assertFalse(RoverReceiveLinkGate.tryAcquire(zenoh, RoverReceiveLinkGate.Kind.SECURE_ZENOH))
            RoverReceiveLinkGate.release(bluetooth)
            assertTrue(RoverReceiveLinkGate.tryAcquire(zenoh, RoverReceiveLinkGate.Kind.SECURE_ZENOH))
            assertFalse(RoverReceiveLinkGate.tryAcquire(bluetooth, RoverReceiveLinkGate.Kind.T12_BLUETOOTH))
        } finally {
            RoverReceiveLinkGate.release(bluetooth)
            RoverReceiveLinkGate.release(zenoh)
        }
        assertNull(RoverReceiveLinkGate.activeKind())
    }
}
