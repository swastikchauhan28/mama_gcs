package com.mamadrones.gcs.data.transport

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoverZenohConnectionFailureTest {
    @Test fun refusedPortAndTlsFailureHaveDifferentNextSteps() {
        assertTrue(roverZenohConnectionFailureMessage("failed_ConnectException").contains("port 7447 refused"))
        assertTrue(roverZenohConnectionFailureMessage("failed_SSLHandshakeException").contains("TLS verification failed"))
        assertTrue(roverZenohConnectionFailureMessage("tls_verified").contains("Zenoh session did not open"))
        assertTrue(roverZenohConnectionFailureMessage("failed_SSLException").contains("Code: failed_SSLException"))
    }

    @Test fun unknownStageCannotEchoAnEndpointOrSecret() {
        val privateValue = "192.0.2.55?token=SYNTHETIC"
        val message = roverZenohConnectionFailureMessage("failed_$privateValue")
        assertFalse(message.contains(privateValue))
        assertTrue(message.contains("Code: unclassified"))
        assertTrue(message.contains("Secure Zenoh connection failed"))
    }

    @Test fun postOpenClosureKeepsFirstEventAndBoundedMetadata() {
        val events = RoverTunnelEndEvents()
        events.record("uplink_eof", 1_000)
        events.record("downlink_eof", 2_000)
        assertTrue(events.snapshot() == RoverTunnelEndSnapshot("uplink_eof", "downlink_eof", 1_000))
        val message = roverZenohTunnelClosedMessage(
            events.snapshot().first, events.snapshot().last, 10_200, 440, 2_400)
        assertTrue(message.contains("First: uplink_eof; last: downlink_eof"))
        assertTrue(message.contains("Session: 10 s; outbound: 440 B; last outbound: 2400 ms ago"))
        val privateValue = "192.0.2.55?token=SYNTHETIC"
        val unsafe = roverZenohTunnelClosedMessage("downlink_$privateValue", "downlink_SSLException",
            -1, -5, null)
        assertFalse(unsafe.contains(privateValue))
        assertTrue(unsafe.contains("First: unclassified; last: downlink_SSLException"))
        assertTrue(unsafe.contains("Session: 0 s; outbound: 0 B; last outbound: none"))
    }
}
