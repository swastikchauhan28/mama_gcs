package com.mamadrones.gcs

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mamadrones.gcs.data.transport.RoverJsonLineFramer
import com.mamadrones.gcs.data.transport.RoverWatchdogStatusProtocol
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.nio.charset.StandardCharsets
import kotlin.concurrent.thread
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoverWatchdogStatusProtocolTest {
    private val stopped = """{"ack":"stack_status","ok":true,"status":"STOPPED","pid":null,"uptime_s":0.0,"auto_restart":true,"restart_count":0,"last_exit_code":null,"args":[]}"""
    private val running = """{"ack":"stack_status","ok":true,"status":"RUNNING","pid":12345,"uptime_s":3.2,"auto_restart":true,"restart_count":1,"last_exit_code":null,"args":[]}"""

    private fun withFakePeer(reply: (Socket) -> Unit, check: (Int) -> Unit) {
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
            server.soTimeout = 3000
            var peerFailure: Throwable? = null
            val peer = thread(name = "fake-watchdog-5766") {
                try {
                    server.accept().use { socket ->
                        socket.soTimeout = 2000
                        val request = RoverJsonLineFramer(256)
                        val input = socket.getInputStream()
                        var line: String? = null
                        while (line == null) {
                            val value = input.read()
                            if (value < 0) throw IOException("Client closed before request")
                            line = request.offer(value)
                        }
                        assertEquals("""{"cmd":"stack_status"}""", line)
                        reply(socket)
                    }
                } catch (failure: Throwable) {
                    peerFailure = failure
                }
            }
            try {
                check(server.localPort)
            } finally {
                peer.join(4000)
                assertFalse("Fake peer did not finish", peer.isAlive)
                peerFailure?.let { throw AssertionError("Fake peer failed", it) }
            }
        }
    }

    private fun sendLine(socket: Socket, line: String) {
        socket.getOutputStream().write((line + "\n").toByteArray(StandardCharsets.UTF_8))
        socket.getOutputStream().flush()
    }

    @Test fun acceptsOnlyTypedStoppedAndRunningReplies() {
        withFakePeer({ sendLine(it, stopped) }) { port ->
            val result = RoverWatchdogStatusProtocol.query("127.0.0.1", port)
            assertFalse(result.running)
            assertEquals(0.0, result.uptimeSeconds, 0.001)
            assertTrue(result.autoRestart)
            assertEquals(0, result.restartCount)
        }
        withFakePeer({ sendLine(it, running) }) { port ->
            val result = RoverWatchdogStatusProtocol.query("127.0.0.1", port)
            assertTrue(result.running)
            assertEquals(3.2, result.uptimeSeconds, 0.001)
            assertEquals(1, result.restartCount)
        }
    }

    @Test fun rejectsWrongAcknowledgementAndMalformedStatus() {
        listOf(
            stopped.replace("stack_status", "stack_start"),
            stopped.replace("\"ok\":true", "\"ok\":\"true\""),
            stopped.replace("\"status\":\"STOPPED\"", "\"status\":\"RUNNING\""),
            "{broken",
        ).forEach { reply ->
            withFakePeer({ sendLine(it, reply) }) { port ->
                assertThrows(IOException::class.java) { RoverWatchdogStatusProtocol.query("127.0.0.1", port) }
            }
        }
    }

    @Test fun failsClosedOnSilenceEofAndOversizedReply() {
        withFakePeer({ Thread.sleep(3300) }) { port ->
            assertThrows(SocketTimeoutException::class.java) {
                RoverWatchdogStatusProtocol.query("127.0.0.1", port)
            }
        }
        withFakePeer({ /* close without a reply */ }) { port ->
            assertThrows(IOException::class.java) { RoverWatchdogStatusProtocol.query("127.0.0.1", port) }
        }
        withFakePeer({ runCatching { sendLine(it, "x".repeat(4097)) } }) { port ->
            assertThrows(IOException::class.java) { RoverWatchdogStatusProtocol.query("127.0.0.1", port) }
        }
    }

    @Test fun totalDeadlineStopsAByteTricklingPeer() {
        withFakePeer({ socket ->
            repeat(12) {
                runCatching {
                    socket.getOutputStream().write('x'.code)
                    socket.getOutputStream().flush()
                }
                Thread.sleep(300)
            }
        }) { port ->
            val started = System.nanoTime()
            assertThrows(SocketTimeoutException::class.java) {
                RoverWatchdogStatusProtocol.query("127.0.0.1", port)
            }
            assertTrue("Total deadline exceeded", (System.nanoTime() - started) / 1_000_000 < 3600)
        }
    }

    @Test fun rejectsPublicDestinationBeforeOpeningSocket() {
        assertThrows(IllegalArgumentException::class.java) {
            RoverWatchdogStatusProtocol.query("8.8.8.8")
        }
    }

    @Test fun cancellationPreventsSocketConnect() {
        assertThrows(IOException::class.java) {
            RoverWatchdogStatusProtocol.query("127.0.0.1") { false }
        }
    }
}
