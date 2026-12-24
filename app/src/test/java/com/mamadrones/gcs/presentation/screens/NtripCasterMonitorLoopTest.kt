package com.mamadrones.gcs.presentation.screens

import com.mamadrones.gcs.data.rtk.NmeaGga
import com.mamadrones.gcs.data.rtk.NtripCasterClient
import com.mamadrones.gcs.data.rtk.NtripScheme
import com.mamadrones.gcs.data.rtk.NtripSettings
import com.mamadrones.gcs.data.rtk.NtripStreamSnapshot
import com.mamadrones.gcs.data.rtk.Rtcm3Framer
import java.net.InetAddress
import java.net.ServerSocket
import java.time.LocalTime
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

    @Test fun sendsTheRoverPositionAndForwardsOnlyValidFrames() = runBlocking {
        val valid = correction(12)
        val invalid = valid.copyOf().also { it[7] = (it[7].toInt() xor 1).toByte() }
        val sentence = NmeaGga.fromRover(19.0, 75.0, 1, LocalTime.of(1, 2, 3))!!
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
            val pool = Executors.newSingleThreadExecutor()
            try {
                // Like a NEAR mountpoint: nothing is sent back until a position arrives.
                val position = pool.submit<String> {
                    server.accept().use { socket ->
                        socket.soTimeout = 2_000
                        val input = socket.getInputStream()
                        fun until(end: String): String {
                            val text = StringBuilder()
                            while (!text.endsWith(end)) {
                                val next = input.read()
                                if (next < 0 || text.length > 4096) error("Incomplete")
                                text.append(next.toChar())
                            }
                            return text.toString()
                        }
                        until("\r\n\r\n")
                        socket.getOutputStream().write("ICY 200 OK\r\n".toByteArray(Charsets.US_ASCII))
                        val line = until("\r\n")
                        socket.getOutputStream().write(valid + invalid)
                        socket.getOutputStream().flush()
                        line
                    }
                }
                val client = NtripCasterClient(NtripSettings(NtripScheme.HTTP, "127.0.0.1", server.localPort,
                    "MOUNT", "", ""), true)
                val forwarded = mutableListOf<ByteArray>()
                runCatching {
                    NtripCasterMonitorLoop(client, System::currentTimeMillis, onAccepted = {},
                        onSample = { _, _ -> }, position = { sentence },
                        forward = { forwarded.add(it) }).run()
                }
                assertEquals(sentence, position.get(5, TimeUnit.SECONDS))
                assertEquals(1, forwarded.size)
                assertTrue(forwarded.single().contentEquals(valid))
            } finally { pool.shutdownNow() }
        }
    }

    @Test fun noPositionSentenceWithoutARoverFix() {
        val now = LocalTime.NOON
        assertNull(NmeaGga.fromRover(19.0, 75.0, 0, now))
        assertNull(NmeaGga.fromRover(0.0, 0.0, 1, now))
        assertNull(NmeaGga.fromRover(Double.NaN, 75.0, 1, now))
        assertTrue(NmeaGga.fromRover(19.0, 75.0, 2, now)!!.startsWith("\$GPGGA,120000.00,1900.0000,N,07500.0000,E,5,"))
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
