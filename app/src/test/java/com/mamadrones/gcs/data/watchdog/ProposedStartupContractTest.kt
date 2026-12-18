package com.mamadrones.gcs.data.watchdog

import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.nio.charset.StandardCharsets
import kotlin.concurrent.thread
import org.junit.Assert.*
import org.junit.Test

class ProposedStartupContractTest {
    private val safe = StartupPreflight(
        peerAuthenticated = true,
        operatorRequested = true,
        disarmed = true,
        motorInhibited = true,
    )
    private val ack = "ACK|1|req-1|STARTING|boot-7|DISARMED|INHIBITED"
    private val ready = "STATE|1|req-1|boot-7|READY|DISARMED|INHIBITED|CORE_READY"

    private fun withPeer(script: (Socket) -> Unit, check: (Int) -> Unit) {
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
            server.soTimeout = 2000
            var failure: Throwable? = null
            val worker = thread(name = "proposal-only-fake-watchdog") {
                try {
                    server.accept().use { peer ->
                        peer.soTimeout = 1000
                        script(peer)
                    }
                } catch (error: Throwable) {
                    failure = error
                }
            }
            try {
                check(server.localPort)
            } finally {
                worker.join(3000)
                assertFalse("Fake peer did not finish", worker.isAlive)
                failure?.let { throw AssertionError("Fake peer failed", it) }
            }
        }
    }

    private fun request(peer: Socket): String = peer.getInputStream().bufferedReader(StandardCharsets.US_ASCII).readLine()

    private fun reply(peer: Socket, line: String) {
        peer.getOutputStream().write((line + "\n").toByteArray(StandardCharsets.US_ASCII))
        peer.getOutputStream().flush()
    }

    @Test fun reachesReadyOnlyAfterMatchedStartingAndReadyReports() {
        withPeer({ peer ->
            assertEquals("PROPOSAL_START|1|req-1", request(peer))
            reply(peer, ack)
            assertEquals("PROPOSAL_STATUS|1|req-1|boot-7", request(peer))
            reply(peer, ready)
        }) { port ->
            assertEquals(ProposalPhase.READY, ProposedLoopbackStartupClient.run(port, "req-1", safe))
        }
    }

    @Test fun missingAnyPreflightEvidenceBlocksBeforeSocketConnect() {
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
            server.soTimeout = 200
            listOf(
                safe.copy(peerAuthenticated = false),
                safe.copy(operatorRequested = false),
                safe.copy(disarmed = false),
                safe.copy(motorInhibited = false),
            ).forEach { evidence ->
                assertEquals(ProposalPhase.BLOCKED,
                    ProposedLoopbackStartupClient.run(server.localPort, "req-1", evidence))
            }
            assertThrows(SocketTimeoutException::class.java) { server.accept() }
        }
    }

    @Test fun startingAcknowledgementAloneNeverMeansReadyAndCannotBeReplayed() {
        val gate = ProposedStartupGate("req-1")
        assertTrue(gate.begin(safe))
        assertTrue(gate.acceptStartAck(ack))
        assertEquals(ProposalPhase.STARTING, gate.phase)
        assertFalse(gate.acceptStartAck(ack))
        assertEquals(ProposalPhase.FAILED, gate.phase)
        assertFalse(gate.acceptReadyStatus(ready))
    }

    @Test fun mismatchedOrUnsafeAcknowledgementsFailClosed() {
        listOf(
            ack.replace("req-1", "old-request"),
            ack.replace("STARTING", "RUNNING"),
            ack.replace("DISARMED", "ARMED"),
            ack.replace("INHIBITED", "DRIVE_ALLOWED"),
            ack.replace("|1|", "|2|"),
            "ACK|1|req-1|STARTING|boot-7",
        ).forEach { invalid ->
            withPeer({ peer ->
                assertEquals("PROPOSAL_START|1|req-1", request(peer))
                reply(peer, invalid)
            }) { port ->
                assertEquals(ProposalPhase.FAILED, ProposedLoopbackStartupClient.run(port, "req-1", safe))
            }
        }
    }

    @Test fun runningOnlyWrongBootOrLostInhibitionNeverBecomeReady() {
        listOf(
            ready.replace("|READY|", "|RUNNING|"),
            ready.replace("|boot-7|", "|old-boot|"),
            ready.replace("|req-1|", "|old-request|"),
            ready.replace("|DISARMED|", "|ARMED|"),
            ready.replace("|INHIBITED|", "|DRIVE_ALLOWED|"),
            ready.replace("|CORE_READY", "|CORE_PENDING"),
        ).forEach { invalid ->
            withPeer({ peer ->
                assertEquals("PROPOSAL_START|1|req-1", request(peer))
                reply(peer, ack)
                assertEquals("PROPOSAL_STATUS|1|req-1|boot-7", request(peer))
                reply(peer, invalid)
            }) { port ->
                assertEquals(ProposalPhase.FAILED, ProposedLoopbackStartupClient.run(port, "req-1", safe))
            }
        }
    }

    @Test fun malformedOversizedClosedAndSilentPeersFailClosed() {
        listOf("not-a-frame", "x".repeat(257)).forEach { invalid ->
            withPeer({ peer ->
                request(peer)
                reply(peer, invalid)
            }) { port ->
                assertEquals(ProposalPhase.FAILED, ProposedLoopbackStartupClient.run(port, "req-1", safe))
            }
        }
        withPeer({ peer -> request(peer) }) { port ->
            assertEquals(ProposalPhase.FAILED, ProposedLoopbackStartupClient.run(port, "req-1", safe))
        }
        withPeer({ peer -> request(peer); Thread.sleep(800) }) { port ->
            assertEquals(ProposalPhase.FAILED, ProposedLoopbackStartupClient.run(port, "req-1", safe))
        }
    }

    @Test fun invalidRequestIdsCannotEnterTheProtocol() {
        listOf("", "a|b", "x".repeat(65), "réq").forEach { invalid ->
            assertThrows(IllegalArgumentException::class.java) { ProposedStartupGate(invalid) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            ProposedLoopbackStartupClient.run(5766, "req-1", safe)
        }
    }
}
