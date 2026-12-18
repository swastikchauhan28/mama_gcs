package com.mamadrones.gcs

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mamadrones.gcs.data.transport.RoverZenohTelemetryParser
import com.mamadrones.gcs.presentation.screens.RoverZenohTelemetryViewModel
import io.zenoh.Config
import io.zenoh.Zenoh
import io.zenoh.keyexpr.KeyExpr
import java.nio.charset.StandardCharsets
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoverZenohTelemetryTest {
    private val sample = """{"ts":1797591655.585,"mode":0,"armed":false,"estop":false,"mode_source":"init","faults":["SBUS_UNAVAILABLE"],"gps":{"lat":0.0,"lon":0.0,"rtk":0},"vel_mps":0.0,"components":{"overall":"FAULT","imu":"DISCONNECTED","gps":"DISCONNECTED","sbus":"DISCONNECTED","esp32":"DISCONNECTED","depth_cam":"DISCONNECTED","ekf":"DISCONNECTED"}}"""

    @Test fun parsesBuilderShapeAndRejectsUnsafeVariants() {
        val parsed = RoverZenohTelemetryParser.parse(sample.toByteArray(StandardCharsets.UTF_8))
        assertNotNull(parsed)
        assertEquals("init", parsed!!.modeSource)
        assertEquals("FAULT", parsed.components!!.values["overall"])
        assertNull(RoverZenohTelemetryParser.parse(sample.replace("\"overall\":\"FAULT\"", "\"overall\":\"UNKNOWN\"").toByteArray()))
        assertNull(RoverZenohTelemetryParser.parse(sample.replace("\"mode_source\":\"init\"", "\"mode_source\":\"bad\"").toByteArray()))
        assertNull(RoverZenohTelemetryParser.parse(byteArrayOf(0xC3.toByte(), 0x28)))
        assertNull(RoverZenohTelemetryParser.parse(ByteArray(4097) { 'x'.code.toByte() }))
        val withoutHealth = sample.substringBefore("\"components\":") + "\"components\":{}}"
        assertNull(RoverZenohTelemetryParser.parse(withoutHealth.toByteArray())!!.components)
    }

    @Test(timeout = 30_000) fun fakeLoopbackPeerFeedsOnlyTheTelemetryScreen() {
        val port = 7468
        val listener = Config.fromJson("""{
            "mode":"peer", "listen":{"endpoints":["tcp/127.0.0.1:$port"]},
            "connect":{"endpoints":[]},
            "scouting":{"multicast":{"enabled":false},"gossip":{"enabled":false}}
        }""".trimIndent()).getOrThrow()
        val telemetryKey = KeyExpr.tryFrom("rover/v1/telemetry").getOrThrow()
        val commandKey = KeyExpr.tryFrom("rover/v1/cmd/**").getOrThrow()
        Zenoh.open(listener).getOrThrow().use { peer ->
            val commands = ArrayBlockingQueue<String>(2)
            peer.declareSubscriber(commandKey, callback = { message ->
                commands.offer(message.payload.toString()); Unit
            }).getOrThrow().use {
                val model = RoverZenohTelemetryViewModel()
                try {
                    model.setHost("127.0.0.1")
                    model.connect(port)
                    await { model.state.value.sessionOpen }
                    repeat(8) {
                        if (model.state.value.accepted == 0L) {
                            peer.put(telemetryKey, sample).getOrThrow()
                            Thread.sleep(100)
                        }
                    }
                    await { model.state.value.accepted >= 1 }
                    assertEquals("FAULT", model.state.value.report!!.components!!.values["overall"])
                    assertNull(commands.poll(300, TimeUnit.MILLISECONDS))
                } finally {
                    model.disconnect()
                    assertNull(model.state.value.report)
                }
            }
        }
    }

    private fun await(ready: () -> Boolean) {
        val end = System.nanoTime() + TimeUnit.SECONDS.toNanos(8)
        while (!ready() && System.nanoTime() < end) Thread.sleep(50)
        assertTrue("Timed out waiting for synthetic Zenoh telemetry", ready())
    }
}
