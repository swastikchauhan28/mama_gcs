package com.mamadrones.gcs.data.transport

import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import java.util.UUID
import javax.net.ssl.SSLSocket
import org.json.JSONObject

/** One authenticated but still operationally unverified launcher report. */
data class RoverWatchdogStatus(
    val running: Boolean,
    val uptimeSeconds: Double,
    val autoRestart: Boolean,
    val restartCount: Int,
)

object RoverWatchdogStatusProtocol {
    const val PORT = 5766
    private const val MAX_LINE_BYTES = 4096
    private const val CONNECT_TIMEOUT_MS = 2000
    private const val REPLY_DEADLINE_MS = 3000L
    /** The only command on this path is stack_status; TLS and req_id are mandatory. */
    fun query(
        host: String,
        tls: RoverTlsMaterial,
        authToken: String,
        port: Int = PORT,
        registerSocket: (Socket) -> Boolean = { true },
    ): RoverWatchdogStatus {
        require(roverBridgeLocalHost(host)) { "Local IPv4 address required" }
        require(port == PORT || host == "127.0.0.1") { "Unexpected watchdog port" }
        require(authToken.isNotBlank() && authToken.length <= 256) { "Launcher token required" }
        val requestId = UUID.randomUUID().toString()
        val request = (JSONObject().put("cmd", "stack_status").put("token", authToken)
            .put("req_id", requestId).toString() + "\n").toByteArray(StandardCharsets.UTF_8)
        (tls.sslContext().socketFactory.createSocket() as SSLSocket).use { socket ->
            if (!registerSocket(socket)) throw IOException("Status check cancelled")
            socket.useClientMode = true
            socket.enabledProtocols = socket.supportedProtocols.filter {
                it == "TLSv1.3" || it == "TLSv1.2"
            }.toTypedArray()
            socket.sslParameters = socket.sslParameters.apply { endpointIdentificationAlgorithm = "HTTPS" }
            socket.connect(InetSocketAddress(host, port), CONNECT_TIMEOUT_MS)
            socket.soTimeout = CONNECT_TIMEOUT_MS
            socket.startHandshake()
            socket.getOutputStream().write(request)
            socket.getOutputStream().flush()

            val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(REPLY_DEADLINE_MS)
            val input = socket.getInputStream()
            val framer = RoverJsonLineFramer(MAX_LINE_BYTES)
            while (true) {
                val remaining = deadline - System.nanoTime()
                if (remaining <= 0) throw SocketTimeoutException("Watchdog status deadline expired")
                // Recheck the total deadline even if a peer trickles one byte per read timeout.
                socket.soTimeout = TimeUnit.NANOSECONDS.toMillis(remaining).coerceIn(1, 500).toInt()
                val value = try { input.read() } catch (_: SocketTimeoutException) { continue }
                if (value < 0) throw IOException("Watchdog closed before a status reply")
                val line = framer.offer(value) ?: continue
                return parse(line, requestId) ?: throw IOException("Invalid watchdog status reply")
            }
        }
    }

    fun parse(line: String, expectedRequestId: String): RoverWatchdogStatus? {
        return try {
            val json = JSONObject(line)
            if (json.opt("ack") != "stack_status" || json.opt("ok") != true ||
                json.opt("req_id") != expectedRequestId) return null
            val reportedState = json.opt("status") as? String ?: return null
            if (reportedState != "RUNNING" && reportedState != "STOPPED") return null
            if (!json.has("pid")) return null
            val pid = json.opt("pid")
            if (reportedState == "STOPPED" && pid != JSONObject.NULL) return null
            if (reportedState == "RUNNING" &&
                (pid !is Int && pid !is Long || (pid as Number).toLong() !in 1..Int.MAX_VALUE.toLong())) return null
            val uptime = (json.opt("uptime_s") as? Number)?.toDouble() ?: return null
            val autoRestart = json.opt("auto_restart") as? Boolean ?: return null
            val countValue = json.opt("restart_count")
            if (countValue !is Int && countValue !is Long) return null
            val count = (countValue as Number).toLong()
            if (!uptime.isFinite() || uptime < 0 || count !in 0..1_000_000) return null
            RoverWatchdogStatus(reportedState == "RUNNING", uptime, autoRestart, count.toInt())
        } catch (_: RuntimeException) {
            null
        } catch (_: org.json.JSONException) {
            null
        }
    }
}
