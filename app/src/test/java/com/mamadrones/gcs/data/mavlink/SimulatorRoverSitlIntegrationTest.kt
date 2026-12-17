package com.mamadrones.gcs.data.mavlink

import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Explicit opt-in: local SITL instance 37 only; no Android transport or physical rover. */
class SimulatorRoverSitlIntegrationTest {
    @Test fun kotlinControllerConfirmsDisarmedHoldGuidedHold() {
        assumeTrue("Set MAMA_GCS_SITL_37=1 with local Rover SITL on 127.0.0.1:6130",
            System.getenv("MAMA_GCS_SITL_37") == "1")
        Socket().use { socket ->
            socket.connect(InetSocketAddress("127.0.0.1", 6130), 2_000)
            socket.soTimeout = 250
            val decoder = SimulatorMavlinkWireDecoder()
            val control = SimulatorRoverControl(SimulatorFrameSink { frame ->
                socket.getOutputStream().write(frame)
                socket.getOutputStream().flush()
            })
            val input = socket.getInputStream()
            val buffer = ByteArray(512)
            fun pump(): Boolean {
                val size = try { input.read(buffer) } catch (_: SocketTimeoutException) { 0 }
                if (size < 0) {
                    control.connectionClosed()
                    throw AssertionError("Local SITL socket closed before mode confirmation")
                }
                var heartbeat = false
                if (size > 0) decoder.feed(buffer.copyOf(size)).forEach { event ->
                    val at = nowMs()
                    when (event) {
                        is SimulatorWireEvent.Heartbeat -> {
                            control.observeHeartbeat(event.message, at)
                            if (event.message.vehicleType == 10 && event.message.autopilotType == 3) heartbeat = true
                        }
                        is SimulatorWireEvent.Ack ->
                            control.observeAck(event.systemId, event.componentId, event.command, event.result, at)
                    }
                }
                control.tick(nowMs())
                return heartbeat
            }
            fun await(label: String, predicate: () -> Boolean) {
                val deadline = nowMs() + 8_000
                while (nowMs() < deadline) {
                    pump()
                    if (predicate()) return
                }
                throw AssertionError("Local SITL $label timed out; controller=${control.status}")
            }
            val heartbeatDeadline = nowMs() + 8_000
            var seenHeartbeat = false
            while (!seenHeartbeat && nowMs() < heartbeatDeadline) seenHeartbeat = pump()
            assertTrue("Local SITL heartbeat timed out", seenHeartbeat)
            assertTrue("SITL must start disarmed", control.prepareHold(nowMs()))
            await("HOLD bootstrap") { control.status == SimControlStatus.STOP_CONFIRMED }
            assertTrue(control.acquire(7, nowMs()))
            try {
                assertTrue(control.requestGuided(7, nowMs()))
                await("GUIDED") { control.status == SimControlStatus.GUIDED }
            } finally {
                control.release(7, nowMs())
            }
            await("return to HOLD") { control.status == SimControlStatus.STOP_CONFIRMED }
            assertEquals(SimControlStatus.STOP_CONFIRMED, control.status)
        }
    }

    private fun nowMs(): Long = System.nanoTime() / 1_000_000
}
