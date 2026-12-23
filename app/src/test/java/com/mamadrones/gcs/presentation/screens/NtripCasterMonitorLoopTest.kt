package com.mamadrones.gcs.presentation.screens

import com.mamadrones.gcs.data.rtk.NtripCasterClient
import com.mamadrones.gcs.data.rtk.NtripScheme
import com.mamadrones.gcs.data.rtk.NtripSettings
import com.mamadrones.gcs.data.rtk.NtripStreamSnapshot
import com.mamadrones.gcs.data.rtk.Rtcm3Framer
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NtripCasterMonitorLoopTest {
    @Test fun acceptedCasterCountsValidatedAndRejectedFramesWithoutRoverDelivery() = runBlocking {
        val valid = correction(12)
        val invalid = valid.copyOf().also { it[7] = (it[7].toInt() xor 1).toByte() }
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
            val pool = Executors.newSingleThreadExecutor()
            try {
                val request = pool.submit<String> {
                    server.accept().use { socket ->
                        socket.soTimeout = 2_000
                        val received = StringBuilder()
                        while (!received.endsWith("\r\n\r\n")) {
                            val next = socket.getInputStream().read()
                            if (next < 0 || received.length > 4096) error("Incomplete request")
                            received.append(next.toChar())
                        }
                        socket.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Type: gnss/data\r\n\r\n"
                            .toByteArray(Charsets.US_ASCII) + valid + invalid)
                        socket.getOutputStream().flush()
                        received.toString()
                    }
                }
                val settings = NtripSettings(NtripScheme.HTTP, "127.0.0.1", server.localPort,
                    "MOUNT", "", "")
                var accepted: NtripStreamSnapshot? = null
                var sampled: NtripStreamSnapshot? = null
                var rejected = -1L
                val client = NtripCasterClient(settings, true)
                val outcome = runCatching {
                    NtripCasterMonitorLoop(client, System::currentTimeMillis,
                        onAccepted = { accepted = it },
                        onSample = { snapshot, rejects -> sampled = snapshot; rejected = rejects }).run()
                }
                assertNotNull(outcome.exceptionOrNull()) // Synthetic caster closes after its two frames.
                assertNotNull(accepted)
                assertEquals(0L, accepted!!.casterBytesTotal)
                assertEquals((valid.size + invalid.size).toLong(), sampled!!.casterBytesTotal)
                assertEquals(1L, sampled!!.validatedFrames)
                assertEquals(0L, sampled!!.forwardedFrames)
                assertEquals(1L, rejected)
                assertTrue(request.get(5, TimeUnit.SECONDS).startsWith("GET /MOUNT HTTP/1.1"))
            } finally { pool.shutdownNow() }
        }
    }

    private fun correction(payloadSize: Int): ByteArray {
        val frame = ByteArray(payloadSize + 6)
        frame[0] = 0xd3.toByte()
        frame[2] = payloadSize.toByte()
        for (index in 0 until payloadSize) frame[index + 3] = (index * 13).toByte()
        val crc = Rtcm3Framer.crc24q(frame, frame.size - 3)
        frame[frame.size - 3] = (crc shr 16).toByte()
        frame[frame.size - 2] = (crc shr 8).toByte()
        frame[frame.size - 1] = crc.toByte()
        return frame
    }
}
