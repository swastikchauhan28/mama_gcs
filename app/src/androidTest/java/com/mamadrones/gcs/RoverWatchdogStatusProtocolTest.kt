package com.mamadrones.gcs

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mamadrones.gcs.data.transport.RoverJsonLineFramer
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.nio.charset.StandardCharsets
import kotlin.concurrent.thread
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Test-only 5766 status exchange. Its destination is fixed to emulator loopback. */
private object LoopbackWatchdogStatusProbe {
    private val request = """{"cmd":"stack_status"}""".plus("\n").toByteArray(StandardCharsets.UTF_8)

    data class Status(val running: Boolean, val uptimeSeconds: Double, val autoRestart: Boolean, val restartCount: Int)

    fun query(port: Int, readTimeoutMs: Int = 500): Status {
        require(port in 1..65535 && readTimeoutMs in 1..2000)
        Socket().use { socket ->
            socket.connect(InetSocketAddress("127.0.0.1", port), 1000)
            socket.soTimeout = readTimeoutMs
            socket.getOutputStream().write(request)
            socket.getOutputStream().flush()
            val framer = RoverJsonLineFramer(4096)
            val input = socket.getInputStream()
            while (true) {
                val value = input.read()
                if (value < 0) throw IOException("Watchdog closed before status reply")
                val line = framer.offer(value) ?: continue
                return parse(line) ?: throw IOException("Invalid watchdog status reply")
            }
        }
    }

    private fun parse(line: String): Status? {
        return try {
            val json = JSONObject(line)
            if (json.opt("ack") != "stack_status" || json.opt("ok") != true) return null
            val state = json.opt("status") as? String ?: return null
            if (state != "RUNNING" && state != "STOPPED") return null
            val pid = json.opt("pid")
            if (state == "STOPPED" && pid != JSONObject.NULL) return null
            if (state == "RUNNING" && (pid !is Number ||
                    pid.toDouble() != pid.toLong().toDouble() || pid.toLong() <= 0)) return null
            val uptime = (json.opt("uptime_s") as? Number)?.toDouble() ?: return null
            val restartCount = json.opt("restart_count") as? Number ?: return null
            val count = restartCount.toInt()
            val autoRestart = json.opt("auto_restart") as? Boolean ?: return null
            if (!uptime.isFinite() || uptime < 0 ||
                restartCount.toDouble() != count.toDouble() || count < 0) return null
            Status(state == "RUNNING", uptime, autoRestart, count)
        } catch (_: RuntimeException) {
            null
        } catch (_: org.json.JSONException) {
            null
        }
    }
}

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
            val result = LoopbackWatchdogStatusProbe.query(port)
            assertFalse(result.running)
            assertEquals(0.0, result.uptimeSeconds, 0.001)
            assertTrue(result.autoRestart)
            assertEquals(0, result.restartCount)
        }
        withFakePeer({ sendLine(it, running) }) { port ->
            val result = LoopbackWatchdogStatusProbe.query(port)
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
                assertThrows(IOException::class.java) { LoopbackWatchdogStatusProbe.query(port) }
            }
        }
    }

    @Test fun failsClosedOnSilenceEofAndOversizedReply() {
        withFakePeer({ Thread.sleep(650) }) { port ->
            assertThrows(SocketTimeoutException::class.java) {
                LoopbackWatchdogStatusProbe.query(port, readTimeoutMs = 200)
            }
        }
        withFakePeer({ /* close without a reply */ }) { port ->
            assertThrows(IOException::class.java) { LoopbackWatchdogStatusProbe.query(port) }
        }
        withFakePeer({ runCatching { sendLine(it, "x".repeat(4097)) } }) { port ->
            assertThrows(IOException::class.java) { LoopbackWatchdogStatusProbe.query(port) }
        }
    }
}
