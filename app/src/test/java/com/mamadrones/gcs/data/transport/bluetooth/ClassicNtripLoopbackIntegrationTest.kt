package com.mamadrones.gcs.data.transport.bluetooth

import com.mamadrones.gcs.data.mavlink.MavlinkMessageRouter
import com.mamadrones.gcs.data.mavlink.MavlinkParser
import com.mamadrones.gcs.data.mavlink.MavlinkSession
import com.mamadrones.gcs.data.mavlink.MavlinkSessionFactory
import com.mamadrones.gcs.data.mavlink.heartbeatFrame
import com.mamadrones.gcs.data.repository.VehicleRepositoryImpl
import com.mamadrones.gcs.data.rtk.NmeaGga
import com.mamadrones.gcs.data.rtk.NtripCasterClient
import com.mamadrones.gcs.data.rtk.NtripScheme
import com.mamadrones.gcs.data.rtk.NtripSettings
import com.mamadrones.gcs.data.rtk.NtripStreamSnapshot
import com.mamadrones.gcs.data.rtk.Rtcm3Framer
import com.mamadrones.gcs.data.rtk.RtkLogEvent
import com.mamadrones.gcs.data.rtk.RtkSessionLog
import com.mamadrones.gcs.data.transport.TelemetryLinkGate
import com.mamadrones.gcs.domain.model.GpsFix
import com.mamadrones.gcs.domain.model.GpsState
import com.mamadrones.gcs.domain.model.TransportStatus
import com.mamadrones.gcs.presentation.screens.ClassicNtripWorker
import com.mamadrones.gcs.presentation.screens.ClassicNtripWorkerUpdate
import com.mamadrones.gcs.presentation.screens.freshClassicCorrectionSource
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.time.LocalTime
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test

/** Loopback caster and fake Classic socket exercise the production session worker, not a copied pump. */
class ClassicNtripLoopbackIntegrationTest {
    @Test fun ggaReleasesOnlyValidatedCorrectionsAndCloseIsLogged() = runBlocking {
        val first = rtcm(1005, 400)
        val corrupt = rtcm(1075, 40).also { it[12] = (it[12].toInt() xor 1).toByte() }
        val second = rtcm(1075, 40)
        withClassic(this) { socket, controller, repository ->
            val gps = syntheticGps()
            val gga = gga(gps)
            withGgaCaster(listOf(first.copyOfRange(0, 11), first.copyOfRange(11, first.size),
                corrupt, second)) { client, receivedGga ->
                val updates = runWorker(client, controller, repository, gps, gga)
                assertEquals(gga, receivedGga.get(5, TimeUnit.SECONDS))
                val stream = updates.mapNotNull { it.stream }.last()
                val terminal = updates.mapNotNull { it.logEntries?.latest }.last()
                assertEquals("NTRIP caster closed the stream.", updates.mapNotNull { it.status }.last())
                assertEquals((first.size + corrupt.size + second.size).toLong(), stream.casterBytesTotal)
                assertEquals(2L, stream.validatedFrames)
                assertEquals(2L, stream.forwardedFrames)
                assertEquals(1L, updates.mapNotNull { it.rejected }.last())
                assertEquals(2L, updates.sumOf { it.sentIncrement })
                assertEquals(1L, stream.typeCounts[1005])
                assertEquals(1L, stream.typeCounts[1075])
                assertTrue(stream.sessionEnded)
                assertEquals(RtkLogEvent.CASTER_CLOSED, terminal.event)
                assertEquals(1L, terminal.rejectedFrames)
                assertEquals(1, terminal.ggaWrites)
                assertTrue(updates.mapNotNull { it.logEntries }.flatMap { it.events }
                    .any { it.event == RtkLogEvent.FIRST_RTCM_FORWARDED })
            }
            val packets = synchronized(socket.writes) { socket.writes.map { it.copyOf() } }
            assertEquals(4, packets.size) // A 400-byte frame needs three packets; a 40-byte frame needs one.
            assertOnlyRtcmDataPackets(packets)
            assertArrayEquals(first, payload(packets.take(3)))
            assertArrayEquals(second, payload(packets.drop(3)))
        }
    }

    @Test fun lostSelectedHeartbeatStopsBeforeSecondCorrection() = runBlocking {
        val first = rtcm(1075, 40)
        val second = rtcm(1085, 40)
        withClassic(this) { socket, controller, repository ->
            val gps = syntheticGps()
            val gga = gga(gps)
            val heartbeatAvailable = AtomicBoolean(true)
            withGgaCaster(listOf(first + second)) { client, receivedGga ->
                val updates = runWorker(client, controller, repository, gps, gga,
                    fresh = { heartbeatAvailable.get() },
                    onUpdate = { if (it.sentIncrement == 1L) heartbeatAvailable.set(false) })
                assertEquals(gga, receivedGga.get(5, TimeUnit.SECONDS))
                assertEquals(1L, updates.sumOf { it.sentIncrement })
                assertEquals("Cube heartbeat or Bluetooth link lost.", updates.mapNotNull { it.status }.last())
                assertEquals(RtkLogEvent.LINK_LOST, updates.mapNotNull { it.logEntries?.latest }.last().event)
                assertTrue(updates.mapNotNull { it.stream }.last().sessionEnded)
            }
            val packets = synchronized(socket.writes) { socket.writes.map { it.copyOf() } }
            assertEquals(1, packets.size)
            assertOnlyRtcmDataPackets(packets)
            assertArrayEquals(first, payload(packets))
        }
    }

    @Test fun repeatedGgaAtTenSecondsReleasesCorrection() = runBlocking {
        val frame = rtcm(1075, 40)
        withClassic(this) { socket, controller, repository ->
            val gps = syntheticGps()
            val gga = gga(gps)
            val accepted = AtomicBoolean(false)
            val readsAfterAccept = AtomicInteger()
            // The first post-accept clock read starts the cadence window; the next is its first check.
            val clock = {
                val now = elapsedNow()
                if (accepted.get() && readsAfterAccept.incrementAndGet() >= 2) now + 10_000 else now
            }
            withScriptedCaster({ caster ->
                val input = caster.getInputStream()
                val initial = readUntil(input, "\r\n", 160)
                val repeated = readUntil(input, "\r\n", 160)
                caster.getOutputStream().write(frame)
                caster.getOutputStream().flush()
                initial to repeated
            }) { client, observed ->
                val updates = runWorker(client, controller, repository, gps, gga, clock = clock,
                    onUpdate = {
                        if (it.status == "Caster connected; waiting for validated RTCM")
                            accepted.set(true)
                    })
                val sentGga = observed.get(5, TimeUnit.SECONDS)
                assertEquals(gga, sentGga.first)
                assertEquals(gga, sentGga.second)
                assertEquals(2, updates.mapNotNull { it.logEntries?.latest }.last().ggaWrites)
                assertEquals(1L, updates.sumOf { it.sentIncrement })
                assertEquals(RtkLogEvent.CASTER_CLOSED, updates.mapNotNull { it.logEntries?.latest }.last().event)
            }
            val packets = synchronized(socket.writes) { socket.writes.map { it.copyOf() } }
            assertEquals(1, packets.size)
            assertOnlyRtcmDataPackets(packets)
            assertArrayEquals(frame, payload(packets))
        }
    }

    @Test fun staleGgaPositionStopsBeforeSecondCorrection() = runBlocking {
        val first = rtcm(1075, 40)
        val second = rtcm(1085, 40)
        withClassic(this) { socket, controller, repository ->
            val gps = syntheticGps()
            val gga = gga(gps)
            val positionAvailable = AtomicBoolean(true)
            withGgaCaster(listOf(first + second)) { client, receivedGga ->
                val updates = runWorker(client, controller, repository, gps, gga,
                    currentGga = { if (positionAvailable.get()) gga else null },
                    onUpdate = { if (it.sentIncrement == 1L) positionAvailable.set(false) })
                assertEquals(gga, receivedGga.get(5, TimeUnit.SECONDS))
                assertEquals(1L, updates.sumOf { it.sentIncrement })
                assertEquals("Fresh Cube GPS position unavailable for VRS GGA.",
                    updates.mapNotNull { it.status }.last())
                assertEquals(RtkLogEvent.GPS_UNAVAILABLE,
                    updates.mapNotNull { it.logEntries?.latest }.last().event)
                assertEquals(2L, updates.mapNotNull { it.stream }.last().validatedFrames)
                assertEquals(1L, updates.mapNotNull { it.stream }.last().forwardedFrames)
            }
            val packets = synchronized(socket.writes) { socket.writes.map { it.copyOf() } }
            assertEquals(1, packets.size)
            assertOnlyRtcmDataPackets(packets)
            assertArrayEquals(first, payload(packets))
        }
    }

    @Test fun casterInputOverBudgetStopsBeforeViolatingFrame() = runBlocking {
        val frame = rtcm(1075, 40)
        withClassic(this) { socket, controller, repository ->
            val gps = syntheticGps()
            val gga = gga(gps)
            withGgaCaster(listOf(ByteArray(256 * 1024), frame)) { client, receivedGga ->
                val updates = runWorker(client, controller, repository, gps, gga)
                assertEquals(gga, receivedGga.get(5, TimeUnit.SECONDS))
                assertEquals("NTRIP stream exceeded the 256 KiB/min safety limit.",
                    updates.mapNotNull { it.status }.last())
                assertEquals(RtkLogEvent.INPUT_LIMIT,
                    updates.mapNotNull { it.logEntries?.latest }.last().event)
                assertTrue(updates.mapNotNull { it.stream }.last().casterBytesTotal > 256L * 1024)
                assertEquals(0L, updates.mapNotNull { it.stream }.last().forwardedFrames)
                assertEquals(0L, updates.sumOf { it.sentIncrement })
            }
            assertTrue(synchronized(socket.writes) { socket.writes.isEmpty() })
        }
    }

    @Test fun cancellationClosesCasterBeforeAnyCorrectionWrite() = runBlocking {
        withClassic(this) { socket, controller, repository ->
            val gps = syntheticGps()
            val gga = gga(gps)
            withScriptedCaster({ caster ->
                val input = caster.getInputStream()
                val initial = readUntil(input, "\r\n", 160)
                initial to (input.read() == -1)
            }) { client, observed ->
                val accepted = CountDownLatch(1)
                val cleanupComplete = AtomicBoolean(false)
                val updates = mutableListOf<ClassicNtripWorkerUpdate>()
                val started = elapsedNow()
                val log = RtkSessionLog(started)
                log.capture(RtkLogEvent.STARTED, NtripStreamSnapshot(), 0, gps,
                    started, System.currentTimeMillis())
                val worker = ClassicNtripWorker(
                    client = client, link = controller.currentCorrectionLink()!!,
                    initialGga = gga, sendGga = true, log = log,
                    currentAttempt = { true },
                    freshHeartbeat = {
                        freshClassicCorrectionSource(controller.state.value.active,
                            controller.state.value.connection, repository.vehicleState.value, elapsedNow())
                    },
                    currentGga = { gga },
                    gps = { gps },
                    elapsedNow = ::elapsedNow,
                    epochNow = { System.currentTimeMillis() },
                    publish = {
                        if (it.active == false)
                            assertTrue("Cleanup must precede terminal status", cleanupComplete.get())
                        updates += it
                        if (it.status == "Caster connected; waiting for validated RTCM") accepted.countDown()
                    },
                    beforeFinished = { cleanupComplete.set(true) },
                )
                val job = launch(Dispatchers.IO) { worker.run() }
                assertTrue("Caster was not accepted", accepted.await(5, TimeUnit.SECONDS))
                withTimeout(6_000) { job.cancelAndJoin() }
                assertTrue(cleanupComplete.get())
                assertEquals(false, updates.last().active)
                assertEquals(0L, updates.sumOf { it.sentIncrement })
                assertEquals(gga, observed.get(5, TimeUnit.SECONDS).first)
                assertTrue("Caster did not see socket close", observed.get(5, TimeUnit.SECONDS).second)
            }
            assertTrue(synchronized(socket.writes) { socket.writes.isEmpty() })
        }
    }

    @Test fun selectedLinkShutdownPreventsFurtherCorrectionWrites() = runBlocking {
        val first = rtcm(1075, 40)
        val second = rtcm(1085, 40)
        withClassic(this) { socket, controller, repository ->
            val gps = syntheticGps()
            val gga = gga(gps)
            val allowSecond = CountDownLatch(1)
            withScriptedCaster({ caster ->
                val initial = readUntil(caster.getInputStream(), "\r\n", 160)
                val output = caster.getOutputStream()
                output.write(first)
                output.flush()
                check(allowSecond.await(5, TimeUnit.SECONDS))
                // The client may have closed already; the second frame must never reach the radio.
                try { output.write(second); output.flush() } catch (_: IOException) { }
                initial
            }) { client, observed ->
                val updates = runWorker(client, controller, repository, gps, gga,
                    onUpdate = { update ->
                        if (update.sentIncrement == 1L) {
                            controller.disconnect()
                            allowSecond.countDown()
                        }
                    })
                assertEquals(gga, observed.get(5, TimeUnit.SECONDS))
                assertEquals(1L, updates.sumOf { it.sentIncrement })
                assertEquals(RtkLogEvent.LINK_LOST,
                    updates.mapNotNull { it.logEntries?.latest }.last().event)
                assertTrue(updates.mapNotNull { it.stream }.last().sessionEnded)
            }
            val packets = synchronized(socket.writes) { socket.writes.map { it.copyOf() } }
            assertEquals(1, packets.size)
            assertOnlyRtcmDataPackets(packets)
            assertArrayEquals(first, payload(packets))
            assertFalse(controller.state.value.active)
            assertEquals(1, socket.connects.get())
        }
    }

    private suspend fun withClassic(scope: CoroutineScope,
        check: suspend (FakeClassicSocket, ClassicTelemetryController, VehicleRepositoryImpl) -> Unit) {
        val socket = FakeClassicSocket()
        val repository = VehicleRepositoryImpl()
        val controller = ClassicTelemetryController(
            { BluetoothTransport({ socket }, elapsedClock = ::elapsedNow) },
            MavlinkSessionFactory { transport, sessionScope ->
                MavlinkSession(transport, MavlinkParser(), MavlinkMessageRouter(repository),
                    repository, scope = sessionScope, elapsedClock = ::elapsedNow)
            },
            scope, TelemetryLinkGate(),
        )
        try {
            controller.connect(ClassicBluetoothPeer("00:11:22:33:44:55", "HC-05"))
            awaitCondition { controller.state.value.connection.status == TransportStatus.OPEN }
            socket.offer(heartbeatFrame())
            awaitCondition { repository.vehicleState.value.connected }
            assertTrue(freshClassicCorrectionSource(controller.state.value.active,
                controller.state.value.connection, repository.vehicleState.value, elapsedNow()))
            check(socket, controller, repository)
        } finally { controller.close() }
    }

    private suspend fun withGgaCaster(body: List<ByteArray>,
        check: suspend (NtripCasterClient, Future<String>) -> Unit) {
        withScriptedCaster({ socket ->
            val received = readUntil(socket.getInputStream(), "\r\n", 160)
            body.forEach(socket.getOutputStream()::write)
            socket.getOutputStream().flush()
            received
        }, check)
    }

    private suspend fun <T> withScriptedCaster(script: (Socket) -> T,
        check: suspend (NtripCasterClient, Future<T>) -> Unit) {
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { listener ->
            val executor = Executors.newSingleThreadExecutor()
            try {
                val observed = executor.submit<T> {
                    listener.accept().use { socket ->
                        socket.soTimeout = 8_000
                        val request = readUntil(socket.getInputStream(), "\r\n\r\n", 8_192)
                        if (!request.startsWith("GET /MOUNT HTTP/1.1\r\n"))
                            throw IOException("Unexpected synthetic caster request")
                        val output = socket.getOutputStream()
                        output.write("HTTP/1.1 200 OK\r\nContent-Type: gnss/data\r\n\r\n".toByteArray())
                        output.flush()
                        script(socket)
                    }
                }
                val settings = NtripSettings(NtripScheme.HTTP, "127.0.0.1",
                    listener.localPort, "MOUNT", "demo", "sample")
                NtripCasterClient(settings, true).use { client -> check(client, observed) }
            } finally { executor.shutdownNow() }
        }
    }

    private suspend fun runWorker(client: NtripCasterClient, controller: ClassicTelemetryController,
        repository: VehicleRepositoryImpl, gps: GpsState, gga: String,
        fresh: () -> Boolean = { true },
        currentGga: () -> String? = { gga },
        clock: () -> Long = ::elapsedNow,
        onUpdate: (ClassicNtripWorkerUpdate) -> Unit = {}): List<ClassicNtripWorkerUpdate> {
        val started = elapsedNow()
        val log = RtkSessionLog(started)
        log.capture(RtkLogEvent.STARTED, NtripStreamSnapshot(), 0, gps, started, System.currentTimeMillis())
        val updates = mutableListOf<ClassicNtripWorkerUpdate>()
        val cleanupComplete = AtomicBoolean(false)
        ClassicNtripWorker(
            client = client, link = controller.currentCorrectionLink()!!,
            initialGga = gga, sendGga = true, log = log,
            currentAttempt = { true },
            freshHeartbeat = {
                fresh() && freshClassicCorrectionSource(controller.state.value.active,
                    controller.state.value.connection, repository.vehicleState.value, elapsedNow())
            },
            currentGga = currentGga,
            gps = { gps },
            elapsedNow = clock,
            epochNow = { System.currentTimeMillis() },
            publish = { update ->
                if (update.active == false) assertTrue("Cleanup must precede terminal status", cleanupComplete.get())
                updates += update; onUpdate(update)
            },
            beforeFinished = { cleanupComplete.set(true) },
        ).run()
        return updates
    }

    private fun syntheticGps(): GpsState = GpsState(fix = GpsFix.FIX_3D, satellites = 8, hdop = 0.9,
        latitude = 48.1173, longitude = 11.5166666667, altitudeMeters = 545.4,
        lastUpdatedAtElapsedMillis = elapsedNow())

    private fun gga(gps: GpsState): String =
        NmeaGga.fromCube(gps, elapsedNow(), LocalTime.of(12, 35, 19))!!

    private fun readUntil(input: InputStream, end: String, limit: Int): String {
        val result = StringBuilder()
        while (!result.endsWith(end)) {
            val next = input.read()
            if (next < 0 || result.length >= limit) throw IOException("Incomplete synthetic caster input")
            result.append(next.toChar())
        }
        return result.toString()
    }

    private fun rtcm(type: Int, payloadSize: Int): ByteArray {
        val bytes = ByteArray(payloadSize + 6)
        bytes[0] = 0xd3.toByte()
        bytes[1] = (payloadSize shr 8).toByte()
        bytes[2] = payloadSize.toByte()
        bytes[3] = (type shr 4).toByte()
        bytes[4] = ((type and 0x0f) shl 4).toByte()
        for (index in 5 until payloadSize + 3) bytes[index] = (index * 37).toByte()
        val crc = Rtcm3Framer.crc24q(bytes, bytes.size - 3)
        bytes[bytes.size - 3] = (crc shr 16).toByte()
        bytes[bytes.size - 2] = (crc shr 8).toByte()
        bytes[bytes.size - 1] = crc.toByte()
        return bytes
    }

    private fun assertOnlyRtcmDataPackets(packets: List<ByteArray>) {
        assertTrue(packets.all { packet ->
            packet[0].toInt() and 0xff == 0xfd &&
                packet[7].toInt() and 0xff == 233
        })
    }

    private fun payload(packets: List<ByteArray>): ByteArray = packets.flatMap { packet ->
        val length = packet[11].toInt() and 0xff
        packet.copyOfRange(12, 12 + length).toList()
    }.toByteArray()

    private fun elapsedNow(): Long = System.nanoTime() / 1_000_000
}
