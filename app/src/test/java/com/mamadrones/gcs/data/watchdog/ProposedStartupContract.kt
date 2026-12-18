package com.mamadrones.gcs.data.watchdog

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

/** Test-source proposal only. None of these labels are deployed watchdog commands. */
internal enum class ProposalPhase { BLOCKED, WAITING_ACK, STARTING, READY, FAILED }

/** These booleans stand in for future independently verified evidence, not app telemetry. */
internal data class StartupPreflight(
    val peerAuthenticated: Boolean,
    val operatorRequested: Boolean,
    val disarmed: Boolean,
    val motorInhibited: Boolean,
)

internal class ProposedStartupGate(private val requestId: String) {
    init { require(validId(requestId)) }

    var phase = ProposalPhase.BLOCKED
        private set
    var bootId: String? = null
        private set

    fun begin(preflight: StartupPreflight): Boolean {
        if (phase != ProposalPhase.BLOCKED || !preflight.peerAuthenticated ||
            !preflight.operatorRequested || !preflight.disarmed || !preflight.motorInhibited) return false
        phase = ProposalPhase.WAITING_ACK
        return true
    }

    fun acceptStartAck(line: String): Boolean {
        val parts = line.split('|')
        val valid = phase == ProposalPhase.WAITING_ACK && parts.size == 7 &&
            parts[0] == "ACK" && parts[1] == "1" && parts[2] == requestId &&
            parts[3] == "STARTING" && validId(parts[4]) &&
            parts[5] == "DISARMED" && parts[6] == "INHIBITED"
        if (!valid) return fail()
        bootId = parts[4]
        phase = ProposalPhase.STARTING
        return true
    }

    fun acceptReadyStatus(line: String): Boolean {
        val parts = line.split('|')
        val valid = phase == ProposalPhase.STARTING && parts.size == 8 &&
            parts[0] == "STATE" && parts[1] == "1" && parts[2] == requestId &&
            parts[3] == bootId && parts[4] == "READY" &&
            parts[5] == "DISARMED" && parts[6] == "INHIBITED" && parts[7] == "CORE_READY"
        if (!valid) return fail()
        phase = ProposalPhase.READY
        return true
    }

    fun fail(): Boolean {
        phase = ProposalPhase.FAILED
        bootId = null
        return false
    }

    private fun validId(value: String): Boolean = value.length in 1..64 &&
        value.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '-' || it == '_' }
}

/** A deliberately incompatible fake wire protocol, confined to JVM tests and loopback. */
internal object ProposedLoopbackStartupClient {
    private const val CONNECT_TIMEOUT_MS = 250
    private const val REPLY_DEADLINE_MS = 650L
    private const val MAX_LINE_BYTES = 256

    fun run(port: Int, requestId: String, preflight: StartupPreflight): ProposalPhase {
        require(port in 1..65535)
        require(port != 5766) // Never target the deployed watchdog port, even on loopback.
        val gate = ProposedStartupGate(requestId)
        if (!gate.begin(preflight)) return gate.phase
        try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress("127.0.0.1", port), CONNECT_TIMEOUT_MS)
                val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(REPLY_DEADLINE_MS)
                val output = socket.getOutputStream()
                output.write("PROPOSAL_START|1|$requestId\n".toByteArray(StandardCharsets.US_ASCII))
                output.flush()
                if (!gate.acceptStartAck(readLine(socket, deadline))) return gate.phase
                output.write("PROPOSAL_STATUS|1|$requestId|${gate.bootId}\n".toByteArray(StandardCharsets.US_ASCII))
                output.flush()
                gate.acceptReadyStatus(readLine(socket, deadline))
            }
        } catch (_: IOException) {
            gate.fail()
        }
        return gate.phase
    }

    private fun readLine(socket: Socket, deadline: Long): String {
        val bytes = ByteArrayOutputStream()
        val input = socket.getInputStream()
        while (true) {
            val remaining = deadline - System.nanoTime()
            if (remaining <= 0) throw SocketTimeoutException("Proposal reply deadline")
            socket.soTimeout = TimeUnit.NANOSECONDS.toMillis(remaining).coerceIn(1, 100).toInt()
            val value = try { input.read() } catch (_: SocketTimeoutException) { continue }
            if (value < 0) throw IOException("Proposal peer closed")
            if (value == '\n'.code) return bytes.toString(StandardCharsets.US_ASCII.name())
            if (value !in 0x20..0x7e || bytes.size() >= MAX_LINE_BYTES) throw IOException("Invalid proposal line")
            bytes.write(value)
        }
    }
}
