package com.mamadrones.gcs

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mamadrones.gcs.presentation.screens.RoverJsonBridgeViewModel
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoverJsonBridgeLoopbackTest {
    @Test fun receivesOnlySyntheticLineAndClearsOnDisconnect() {
        ServerSocket(5765, 1, InetAddress.getByName("127.0.0.1")).use { server ->
            server.soTimeout = 4000
            val sender = thread {
                server.accept().use { peer ->
                    peer.getOutputStream().write(("""{"ts":1700000000.123,"mode":1,"armed":false,"estop":false,"faults":[],"gps":{"lat":0,"lon":0,"rtk":2},"vel_mps":0.45}""" + "\n").toByteArray())
                    peer.getOutputStream().flush()
                    Thread.sleep(6500)
                }
            }
            val model = RoverJsonBridgeViewModel()
            model.setHost("127.0.0.1")
            model.connect()
            val deadline = System.currentTimeMillis() + 3500
            while (model.state.value.acceptedLines == 0L && System.currentTimeMillis() < deadline) Thread.sleep(25)
            assertEquals(1L, model.state.value.acceptedLines)
            assertNotNull(model.state.value.telemetry)
            val staleDeadline = System.currentTimeMillis() + 5000
            while (model.state.value.telemetry != null && System.currentTimeMillis() < staleDeadline) Thread.sleep(25)
            assertTrue("socket closed before stale reading expired", model.state.value.socketOpen)
            assertNull("stale reading remained visible", model.state.value.telemetry)
            model.disconnect()
            assertNull(model.state.value.telemetry)
            assertFalse(model.state.value.socketOpen)
            sender.join(7000)
        }
    }
}
