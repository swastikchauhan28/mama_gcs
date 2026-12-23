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
import java.util.concurrent.ArrayBlockingQueue
import javax.net.ssl.SSLServerSocket
import kotlin.concurrent.thread
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoverWatchdogStatusProtocolTest {
    private val stopped = """{"ack":"stack_status","ok":true,"status":"STOPPED","pid":null,"uptime_s":0.0,"auto_restart":true,"restart_count":0,"last_exit_code":null,"args":[]}"""
    private val running = """{"ack":"stack_status","ok":true,"status":"RUNNING","pid":12345,"uptime_s":3.2,"auto_restart":true,"restart_count":1,"last_exit_code":null,"args":[]}"""
    private val requestId = ThreadLocal<String>()

    private fun withFakePeer(reply: (Socket) -> Unit, expectHandshakeFailure: Boolean = false,
        check: (Int) -> Unit) {
        (SyntheticTlsFixture.server().sslContext().serverSocketFactory
            .createServerSocket(0, 1, InetAddress.getByName("127.0.0.1")) as SSLServerSocket).use { server ->
            server.needClientAuth = true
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
                        val requestJson = JSONObject(line!!)
                        assertEquals("stack_status", requestJson.getString("cmd"))
                        assertEquals("synthetic-token", requestJson.getString("token"))
                        requestId.set(requestJson.getString("req_id"))
                        assertTrue(requestId.get().isNotBlank())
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
                if (!expectHandshakeFailure) peerFailure?.let { throw AssertionError("Fake peer failed", it) }
            }
        }
    }

    private fun sendLine(socket: Socket, line: String) {
        val correlated = runCatching {
            JSONObject(line).apply { if (!has("req_id")) put("req_id", requestId.get()) }.toString()
        }
            .getOrElse { line }
        socket.getOutputStream().write((correlated + "\n").toByteArray(StandardCharsets.UTF_8))
        socket.getOutputStream().flush()
    }

    @Test fun acceptsOnlyTypedStoppedAndRunningReplies() {
        withFakePeer({ sendLine(it, stopped) }) { port ->
            val result = RoverWatchdogStatusProtocol.query("127.0.0.1", SyntheticTlsFixture.client(), "synthetic-token", port)
            assertFalse(result.running)
            assertEquals(0.0, result.uptimeSeconds, 0.001)
            assertTrue(result.autoRestart)
            assertEquals(0, result.restartCount)
        }
        withFakePeer({ sendLine(it, running) }) { port ->
            val result = RoverWatchdogStatusProtocol.query("127.0.0.1", SyntheticTlsFixture.client(), "synthetic-token", port)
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
                assertThrows(IOException::class.java) { RoverWatchdogStatusProtocol.query("127.0.0.1", SyntheticTlsFixture.client(), "synthetic-token", port) }
            }
        }
    }

    @Test fun failsClosedOnSilenceEofAndOversizedReply() {
        withFakePeer({ Thread.sleep(3300) }) { port ->
            assertThrows(SocketTimeoutException::class.java) {
                RoverWatchdogStatusProtocol.query("127.0.0.1", SyntheticTlsFixture.client(), "synthetic-token", port)
            }
        }
        withFakePeer({ /* close without a reply */ }) { port ->
            assertThrows(IOException::class.java) { RoverWatchdogStatusProtocol.query("127.0.0.1", SyntheticTlsFixture.client(), "synthetic-token", port) }
        }
        withFakePeer({ runCatching { sendLine(it, "x".repeat(4097)) } }) { port ->
            assertThrows(IOException::class.java) { RoverWatchdogStatusProtocol.query("127.0.0.1", SyntheticTlsFixture.client(), "synthetic-token", port) }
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
                RoverWatchdogStatusProtocol.query("127.0.0.1", SyntheticTlsFixture.client(), "synthetic-token", port)
            }
            assertTrue("Total deadline exceeded", (System.nanoTime() - started) / 1_000_000 < 3600)
        }
    }

    @Test fun rejectsPublicDestinationBeforeOpeningSocket() {
        assertThrows(IllegalArgumentException::class.java) {
            RoverWatchdogStatusProtocol.query("8.8.8.8", SyntheticTlsFixture.client(), "synthetic-token")
        }
    }

    @Test fun cancellationPreventsSocketConnect() {
        assertThrows(IOException::class.java) {
            RoverWatchdogStatusProtocol.query("127.0.0.1", SyntheticTlsFixture.client(), "synthetic-token") { false }
        }
    }

    @Test fun rejectsMissingTokenAndWrongCorrelation() {
        assertThrows(IllegalArgumentException::class.java) {
            RoverWatchdogStatusProtocol.query("127.0.0.1", SyntheticTlsFixture.client(), "")
        }
        withFakePeer({ sendLine(it, JSONObject(stopped).put("req_id", "wrong").toString()) }) { port ->
            assertThrows(IOException::class.java) {
                RoverWatchdogStatusProtocol.query("127.0.0.1", SyntheticTlsFixture.client(), "synthetic-token", port)
            }
        }
    }

    @Test fun wrongCaAndMissingClientKeyFailClosed() {
        withFakePeer({ /* TLS fails before a request can be accepted. */ }, expectHandshakeFailure = true) { port ->
            assertThrows(IOException::class.java) {
                RoverWatchdogStatusProtocol.query("127.0.0.1", SyntheticTlsFixture.wrongCaClient(), "synthetic-token", port)
            }
        }
        val noKey = com.mamadrones.gcs.data.transport.RoverTlsMaterial(
            SyntheticTlsFixture.bytes("ca.crt"), SyntheticTlsFixture.bytes("client.crt"), byteArrayOf())
        assertThrows(IllegalArgumentException::class.java) {
            RoverWatchdogStatusProtocol.query("127.0.0.1", noKey, "synthetic-token")
        }
    }

    @Test fun plainPeerNeverReceivesAStatusRequest() {
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
            val firstByte = ArrayBlockingQueue<Int>(1)
            val peer = thread {
                server.accept().use { socket ->
                    socket.soTimeout = 2000
                    firstByte.offer(socket.getInputStream().read())
                    socket.getOutputStream().write((stopped + "\n").toByteArray(StandardCharsets.UTF_8))
                }
            }
            assertThrows(IOException::class.java) {
                RoverWatchdogStatusProtocol.query("127.0.0.1", SyntheticTlsFixture.client(), "synthetic-token", server.localPort)
            }
            peer.join(3000)
            assertFalse(peer.isAlive)
            assertEquals("TLS ClientHello must precede any application bytes", 0x16, firstByte.poll())
        }
    }
}
