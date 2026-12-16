package com.mamadrones.gcs.data.mavlink

import com.mamadrones.gcs.data.repository.VehicleRepositoryImpl
import com.mamadrones.gcs.data.transport.VehicleTransport
import com.mamadrones.gcs.domain.model.ConnectionState
import com.mamadrones.gcs.domain.model.TransportStatus
import com.mamadrones.gcs.domain.model.VehicleConnectionState
import com.mamadrones.gcs.domain.model.TelemetryLinkKind
import com.mamadrones.gcs.domain.model.ClassicConnectionCheck
import com.mamadrones.gcs.domain.model.ClassicCheckStage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.concurrent.Executors
import kotlin.coroutines.ContinuationInterceptor
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.advanceTimeBy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class MavlinkSessionTest {
    @Test fun `production session retains owner cancellation and decodes off owner dispatcher`() = runBlocking {
        val ownerDispatcher = Executors.newSingleThreadExecutor { task -> Thread(task, "test-ui-owner") }
            .asCoroutineDispatcher()
        val ownerJob = SupervisorJob()
        val ownerScope = CoroutineScope(ownerJob + ownerDispatcher)
        val transport = FakeTransport(TelemetryLinkKind.TCP)
        val repository = VehicleRepositoryImpl()
        val factory = DefaultMavlinkSessionFactory(MavlinkMessageRouter(repository), repository)
        val factorySession = factory.create(transport, ownerScope)
        val scopeField = factorySession.javaClass.getDeclaredField("scope").apply { isAccessible = true }
        val workerScope = scopeField.get(factorySession) as CoroutineScope
        try {
            assertSame(ownerJob, workerScope.coroutineContext[Job])
            assertFalse(workerScope.coroutineContext[ContinuationInterceptor] === ownerDispatcher)

            // Supply the JVM clock while exercising the same production worker scope and hot flow.
            val session = MavlinkSession(transport, MavlinkParser(), MavlinkMessageRouter(repository), repository,
                scope = workerScope, elapsedClock = { System.nanoTime() / 1_000_000 })
            try {
                withContext(ownerDispatcher) { session.start() }
                val flood = launch(Dispatchers.Default) {
                    transport.emit(heartbeatFrame())
                    repeat(500) { transport.emit(ByteArray(512) { 0x55 }) }
                }
                withTimeout(2_000) { withContext(ownerDispatcher) { assertTrue(ownerJob.isActive) } }
                flood.join()
                waitUntil { repository.vehicleState.value.mavlinkDiagnostics.receivedChunks == 501L }
                assertEquals(VehicleConnectionState.CONNECTED, repository.vehicleState.value.connectionStatus)
                assertFalse(transport.lastCollectorThread.orEmpty().contains("test-ui-owner"))
                withContext(ownerDispatcher) { session.stop() }
                assertEquals(VehicleConnectionState.DISCONNECTED, repository.vehicleState.value.connectionStatus)
            } finally { session.close() }
        } finally {
            factorySession.close()
            ownerJob.cancel()
            ownerDispatcher.close()
        }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test fun `recent completed heartbeat gap history is capped at three`() = runTest {
        val transport = FakeTransport(TelemetryLinkKind.TCP)
        val repository = VehicleRepositoryImpl()
        val session = MavlinkSession(transport, MavlinkParser(), MavlinkMessageRouter(repository), repository,
            scope = this, elapsedClock = { testScheduler.currentTime }, epochClock = { 1_000_000L + testScheduler.currentTime })
        try {
            session.start(); transport.emit(heartbeatFrame()); runCurrent()
            repeat(4) {
                advanceTimeBy(6_000); runCurrent()
                transport.emit(heartbeatFrame()); runCurrent()
            }
            val gaps = repository.vehicleState.value.mavlinkDiagnostics.recentHeartbeatGaps
            assertEquals(4L, repository.vehicleState.value.mavlinkDiagnostics.completedHeartbeatGapsOverFiveSeconds)
            assertEquals(3, gaps.size)
            assertEquals(listOf(6_000L, 12_000L, 18_000L), gaps.map { it.startedAtElapsedMillis })
        } finally { session.stop(); session.close() }
    }
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test fun `TCP heartbeat timing separates active and completed gaps from incoming bytes`() = runTest {
        val transport = FakeTransport(TelemetryLinkKind.TCP)
        val repository = VehicleRepositoryImpl()
        val session = MavlinkSession(transport, MavlinkParser(), MavlinkMessageRouter(repository), repository,
            scope = this, elapsedClock = { testScheduler.currentTime }, epochClock = { 1_000_000L + testScheduler.currentTime })
        try {
            session.start()
            transport.emit(heartbeatFrame(systemId = 42)); runCurrent()
            advanceTimeBy(5_000); runCurrent()
            transport.emit(heartbeatFrame(systemId = 42)); runCurrent()
            assertEquals(0L, repository.vehicleState.value.mavlinkDiagnostics.completedHeartbeatGapsOverFiveSeconds)
            advanceTimeBy(5_001); runCurrent()
            transport.emit(byteArrayOf(0)); runCurrent()
            transport.emit(heartbeatFrame(systemId = 99)); runCurrent()
            transport.emit(globalPositionFrame(42, -353_632_621)); runCurrent()
            val during = repository.vehicleState.value.mavlinkDiagnostics
            assertEquals(0L, during.completedHeartbeatGapsOverFiveSeconds)
            val panel = com.mamadrones.gcs.presentation.dashboard.ConsolePanels.heartbeatTiming(during, testScheduler.currentTime, TransportStatus.OPEN)
            assertEquals("HEARTBEAT GAP IN PROGRESS", panel.status)
            assertEquals("OPEN", panel.rows.toMap()["TCP socket"])
            assertEquals("OBSERVED", panel.rows.toMap()["Input after 5 seconds in current gap"])
            assertEquals("OBSERVED", panel.rows.toMap()["Selected position after 5 seconds in current gap"])
            advanceTimeBy(999); runCurrent()
            transport.emit(heartbeatFrame(systemId = 42)); runCurrent()
            val recovered = repository.vehicleState.value.mavlinkDiagnostics
            assertEquals(1L, recovered.completedHeartbeatGapsOverFiveSeconds)
            assertEquals(1L, recovered.completedGapsWithInputBeforeRecovery)
            assertEquals(6_000L, recovered.longestCompletedHeartbeatIntervalMillis)
            assertEquals(6_000L, recovered.lastCompletedHeartbeatIntervalMillis)
            assertEquals(1, recovered.recentHeartbeatGaps.size)
            assertTrue(recovered.recentHeartbeatGaps.single().inputAfterFiveSeconds)
            assertTrue(recovered.recentHeartbeatGaps.single().selectedPositionAfterFiveSeconds)
            assertEquals(5_000L, recovered.recentHeartbeatGaps.single().startedAtElapsedMillis)
            assertEquals(11_000L, recovered.recentHeartbeatGaps.single().recoveredAtElapsedMillis)
            assertTrue(repository.vehicleState.value.connected)
            session.stop(); session.start()
            assertEquals(0L, repository.vehicleState.value.mavlinkDiagnostics.completedHeartbeatGapsOverFiveSeconds)
            assertNull(repository.vehicleState.value.mavlinkDiagnostics.timingHeartbeatAtElapsedMillis)
            assertTrue(repository.vehicleState.value.mavlinkDiagnostics.recentHeartbeatGaps.isEmpty())
        } finally { session.stop(); session.close() }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test fun `recovery chunk alone is not evidence of earlier input during gap`() = runTest {
        val transport = FakeTransport(TelemetryLinkKind.TCP)
        val repository = VehicleRepositoryImpl()
        val session = MavlinkSession(transport, MavlinkParser(), MavlinkMessageRouter(repository), repository,
            scope = this, elapsedClock = { testScheduler.currentTime }, epochClock = { 1_000_000L + testScheduler.currentTime })
        try {
            session.start(); transport.emit(heartbeatFrame()); runCurrent()
            advanceTimeBy(6_000); runCurrent()
            transport.emit(heartbeatFrame()); runCurrent()
            val d = repository.vehicleState.value.mavlinkDiagnostics
            assertEquals(1L, d.completedHeartbeatGapsOverFiveSeconds)
            assertEquals(0L, d.completedGapsWithInputBeforeRecovery)
            assertEquals(false, d.lastLongGapHadInputBeforeRecovery)
            assertEquals(false, d.recentHeartbeatGaps.single().inputAfterFiveSeconds)
            assertEquals(false, d.recentHeartbeatGaps.single().selectedPositionAfterFiveSeconds)
        } finally { session.stop(); session.close() }
    }
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test fun `recovered heartbeat refreshes liveness but genuine timeout remains degraded`() = runTest {
        val transport = FakeTransport(TelemetryLinkKind.TCP)
        val repository = VehicleRepositoryImpl()
        val session = MavlinkSession(transport, MavlinkParser(), MavlinkMessageRouter(repository), repository,
            heartbeatTimeoutMillis = 100, heartbeatCheckIntervalMillis = 10, scope = this,
            elapsedClock = { testScheduler.currentTime }, epochClock = { 1_000_000L + testScheduler.currentTime })
        try {
            session.start()
            transport.emit(heartbeatFrame()); runCurrent()
            assertTrue(repository.vehicleState.value.connected)
            advanceTimeBy(80); runCurrent()
            val falseHeader = byteArrayOf(0xFD.toByte(), 25, 2, 0, 0, 1, 1, 0, 0, 0)
            val stream = mavlinkTestFrame(200, falseHeader, 0) + heartbeatFrame() + ByteArray(4)
            transport.emit(stream.copyOfRange(0, 15)); runCurrent()
            transport.emit(stream.copyOfRange(15, stream.size)); runCurrent()
            assertEquals(80L, repository.vehicleState.value.lastHeartbeatAtElapsedMillis)
            advanceTimeBy(30); runCurrent()
            assertTrue("Recovered heartbeat must refresh liveness", repository.vehicleState.value.connected)
            advanceTimeBy(80); runCurrent()
            assertEquals(VehicleConnectionState.DEGRADED, repository.vehicleState.value.connectionStatus)
        } finally { session.stop(); session.close() }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test fun `calendar clock jumps do not alter elapsed heartbeat timeout or position receipt`() = runTest {
        val transport = FakeTransport()
        val repository = VehicleRepositoryImpl()
        var wallTime = 1_000_000L
        val session = MavlinkSession(transport, MavlinkParser(), MavlinkMessageRouter(repository), repository,
            heartbeatTimeoutMillis = 100, heartbeatCheckIntervalMillis = 10, scope = this,
            elapsedClock = { testScheduler.currentTime }, epochClock = { wallTime })
        try {
            session.start()
            transport.emit(heartbeatFrame(systemId = 42) + globalPositionFrame(42, -353_632_621))
            runCurrent()
            assertTrue(repository.vehicleState.value.connected)
            assertEquals(1_000_000L, repository.vehicleState.value.position.lastUpdatedAtEpochMillis)
            assertEquals(0L, repository.vehicleState.value.position.lastUpdatedAtElapsedMillis)
            assertEquals(0L, repository.vehicleState.value.lastHeartbeatAtElapsedMillis)
            val diagnostics = repository.vehicleState.value.mavlinkDiagnostics
            assertEquals(0L, diagnostics.startedAtElapsedMillis)
            assertEquals(0L, diagnostics.lastBytesAtElapsedMillis)
            val heartbeat = diagnostics.messageObservations.first { it.type.messageId == 0 }
            assertEquals(0L, heartbeat.lastDecodedAtElapsedMillis)
            assertEquals(0L, heartbeat.lastAcceptedAtElapsedMillis)
            wallTime = 1L
            advanceTimeBy(90); runCurrent()
            assertTrue("backward calendar jump must not expire heartbeat", repository.vehicleState.value.connected)
            wallTime = 9_000_000L
            runCurrent()
            assertTrue("forward calendar jump must not expire heartbeat", repository.vehicleState.value.connected)
            advanceTimeBy(20); runCurrent()
            assertEquals(VehicleConnectionState.DEGRADED, repository.vehicleState.value.connectionStatus)
            transport.emit(heartbeatFrame(systemId = 42) + globalPositionFrame(42, -353_632_621))
            runCurrent()
            assertTrue(repository.vehicleState.value.connected)
            assertEquals(9_000_000L, repository.vehicleState.value.position.lastUpdatedAtEpochMillis)
            assertEquals(110L, repository.vehicleState.value.position.lastUpdatedAtElapsedMillis)
            assertEquals(110L, repository.vehicleState.value.lastHeartbeatAtElapsedMillis)
            assertEquals(110L, repository.vehicleState.value.mavlinkDiagnostics.lastBytesAtElapsedMillis)
            session.stop()
            session.start()
            assertNull("new session must clear previous elapsed position", repository.vehicleState.value.position.lastUpdatedAtElapsedMillis)
            assertNull(repository.vehicleState.value.lastHeartbeatAtElapsedMillis)
            assertNull(repository.vehicleState.value.mavlinkDiagnostics.lastBytesAtElapsedMillis)
            assertTrue(repository.vehicleState.value.mavlinkDiagnostics.messageObservations.isEmpty())
        } finally { session.stop(); session.close() }
    }
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test fun `attitude elapsed receipt belongs to selected source and clears on reconnect`() = runTest {
        val transport = FakeTransport()
        val repository = VehicleRepositoryImpl()
        val session = MavlinkSession(transport, MavlinkParser(), MavlinkMessageRouter(repository), repository,
            scope = this, elapsedClock = { testScheduler.currentTime }, epochClock = { 1_000_000L })
        fun attitude(system: Int) = mavlinkTestFrame(30, ByteArray(28), 39, system, 1)
        try {
            session.start()
            transport.emit(attitude(42) + heartbeatFrame(systemId = 42) + attitude(42))
            runCurrent()
            val first = repository.vehicleState.value
            assertEquals(0L, first.attitude.lastUpdatedAtElapsedMillis)
            val observation = first.mavlinkDiagnostics.messageObservations.first { it.type.messageId == 30 }
            assertEquals(1L, observation.accepted)
            assertEquals(1L, observation.beforeHeartbeat)
            assertEquals(first.attitude.lastUpdatedAtElapsedMillis, observation.lastAcceptedAtElapsedMillis)
            advanceTimeBy(10); runCurrent()
            transport.emit(attitude(99)); runCurrent()
            assertEquals(0L, repository.vehicleState.value.attitude.lastUpdatedAtElapsedMillis)
            assertEquals(1L, repository.vehicleState.value.mavlinkDiagnostics.messageObservations.first { it.type.messageId == 30 }.otherSource)
            session.stop(); session.start()
            assertNull(repository.vehicleState.value.attitude.lastUpdatedAtElapsedMillis)
        } finally { session.stop(); session.close() }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test fun `gps elapsed receipt belongs to selected source and clears on reconnect`() = runTest {
        val transport = FakeTransport()
        val repository = VehicleRepositoryImpl()
        val session = MavlinkSession(transport, MavlinkParser(), MavlinkMessageRouter(repository), repository,
            scope = this, elapsedClock = { testScheduler.currentTime }, epochClock = { 1_000_000L })
        fun gps(system: Int) = mavlinkTestFrame(24, ByteArray(30), 24, system, 1)
        try {
            session.start()
            transport.emit(gps(42) + heartbeatFrame(systemId = 42) + gps(42))
            runCurrent()
            val first = repository.vehicleState.value
            assertEquals(0L, first.gps.lastUpdatedAtElapsedMillis)
            val observation = first.mavlinkDiagnostics.messageObservations.first { it.type.messageId == 24 }
            assertEquals(1L, observation.accepted)
            assertEquals(1L, observation.beforeHeartbeat)
            assertEquals(first.gps.lastUpdatedAtElapsedMillis, observation.lastAcceptedAtElapsedMillis)
            advanceTimeBy(10); runCurrent()
            transport.emit(gps(99)); runCurrent()
            assertEquals(0L, repository.vehicleState.value.gps.lastUpdatedAtElapsedMillis)
            assertEquals(1L, repository.vehicleState.value.mavlinkDiagnostics.messageObservations.first { it.type.messageId == 24 }.otherSource)
            session.stop(); session.start()
            assertNull(repository.vehicleState.value.gps.lastUpdatedAtElapsedMillis)
        } finally { session.stop(); session.close() }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test fun `receiver RTK reports require the selected autopilot and reset with session`() = runTest {
        val transport = FakeTransport(TelemetryLinkKind.CLASSIC)
        val repository = VehicleRepositoryImpl()
        val session = MavlinkSession(transport, MavlinkParser(), MavlinkMessageRouter(repository), repository,
            scope = this, elapsedClock = { testScheduler.currentTime }, epochClock = { 1_000_000L })
        fun rtk(id: Int, system: Int, component: Int = 1): ByteArray {
            val payload = ByteArray(35).apply {
                this[30] = 1
                this[31] = 9
                this[32] = 2
                this[33] = 18
            }
            return if (id == 127) mavlinkTestFrame(id, payload, 25, system, component)
                else mavlink1TestFrame(id, payload, 226, system, component)
        }
        try {
            session.start()
            transport.emit(rtk(127, 42) + heartbeatFrame(systemId = 42) +
                rtk(127, 42) + rtk(128, 42) + rtk(127, 99) + rtk(128, 42, 2))
            runCurrent()
            val first = repository.vehicleState.value
            assertEquals(1L, first.gpsRtk?.reportsReceived)
            assertEquals(1L, first.gps2Rtk?.reportsReceived)
            assertEquals(0L, first.gpsRtk?.lastUpdatedAtElapsedMillis)
            assertEquals(2, first.gps2Rtk?.baselineRateHz)
            val observed = first.mavlinkDiagnostics.messageObservations.associateBy { it.type.messageId }
            assertEquals(1L, observed.getValue(127).beforeHeartbeat)
            assertEquals(1L, observed.getValue(127).otherSource)
            assertEquals(1L, observed.getValue(128).otherSource)
            assertEquals(1L, observed.getValue(127).accepted)
            assertEquals(1L, observed.getValue(128).accepted)
            session.stop()
            assertNull(repository.vehicleState.value.gpsRtk)
            assertNull(repository.vehicleState.value.gps2Rtk)
            session.start()
            assertNull(repository.vehicleState.value.gpsRtk)
            assertNull(repository.vehicleState.value.gps2Rtk)
        } finally { session.stop(); session.close() }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test fun `hud elapsed receipt belongs to selected source and clears on reconnect`() = runTest {
        val transport = FakeTransport()
        val repository = VehicleRepositoryImpl()
        val session = MavlinkSession(transport, MavlinkParser(), MavlinkMessageRouter(repository), repository,
            scope = this, elapsedClock = { testScheduler.currentTime }, epochClock = { 1_000_000L })
        fun hud(system: Int) = mavlinkTestFrame(74, ByteArray(20), 20, system, 1)
        try {
            session.start()
            transport.emit(hud(42) + heartbeatFrame(systemId = 42) + hud(42))
            runCurrent()
            val first = repository.vehicleState.value
            assertEquals(0L, first.roverHud.lastUpdatedAtElapsedMillis)
            val observation = first.mavlinkDiagnostics.messageObservations.first { it.type.messageId == 74 }
            assertEquals(1L, observation.accepted)
            assertEquals(1L, observation.beforeHeartbeat)
            assertEquals(first.roverHud.lastUpdatedAtElapsedMillis, observation.lastAcceptedAtElapsedMillis)
            advanceTimeBy(10); runCurrent()
            transport.emit(hud(99)); runCurrent()
            assertEquals(0L, repository.vehicleState.value.roverHud.lastUpdatedAtElapsedMillis)
            assertEquals(1L, repository.vehicleState.value.mavlinkDiagnostics.messageObservations.first { it.type.messageId == 74 }.otherSource)
            session.stop(); session.start()
            assertNull(repository.vehicleState.value.roverHud.lastUpdatedAtElapsedMillis)
        } finally { session.stop(); session.close() }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test fun `system status elapsed receipt belongs to selected source and clears on reconnect`() = runTest {
        val transport = FakeTransport()
        val repository = VehicleRepositoryImpl()
        val session = MavlinkSession(transport, MavlinkParser(), MavlinkMessageRouter(repository), repository,
            scope = this, elapsedClock = { testScheduler.currentTime }, epochClock = { 1_000_000L })
        fun system(system: Int) = mavlinkTestFrame(1, ByteArray(31), 124, system, 1)
        try {
            session.start()
            transport.emit(system(42) + heartbeatFrame(systemId = 42) + system(42))
            runCurrent()
            val first = repository.vehicleState.value
            assertEquals(0L, first.systemStatus.lastUpdatedAtElapsedMillis)
            val observation = first.mavlinkDiagnostics.messageObservations.first { it.type.messageId == 1 }
            assertEquals(1L, observation.accepted)
            assertEquals(1L, observation.beforeHeartbeat)
            assertEquals(first.systemStatus.lastUpdatedAtElapsedMillis, observation.lastAcceptedAtElapsedMillis)
            advanceTimeBy(10); runCurrent()
            transport.emit(system(99)); runCurrent()
            assertEquals(0L, repository.vehicleState.value.systemStatus.lastUpdatedAtElapsedMillis)
            assertEquals(1L, repository.vehicleState.value.mavlinkDiagnostics.messageObservations.first { it.type.messageId == 1 }.otherSource)
            session.stop(); session.start()
            assertNull(repository.vehicleState.value.systemStatus.lastUpdatedAtElapsedMillis)
        } finally { session.stop(); session.close() }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test fun `classic frames feed complete current session evidence and expire independently`() = runTest {
        val transport = FakeTransport(TelemetryLinkKind.CLASSIC)
        val repository = VehicleRepositoryImpl()
        val session = MavlinkSession(transport, MavlinkParser(), MavlinkMessageRouter(repository), repository,
            heartbeatTimeoutMillis = 30_000, scope = this, elapsedClock = { testScheduler.currentTime }, epochClock = { 1_000_000L })
        var link = ConnectionState(TransportStatus.OPEN, connectedAtEpochMillis = 1_000_000L, connectedAtElapsedMillis = 0)
        fun frame(id: Int, length: Int, crc: Int, system: Int = 42, payload: ByteArray = ByteArray(length)) =
            mavlinkTestFrame(id, payload, crc, system, 1)
        fun assessment() = ClassicConnectionCheck.assess(true, link, repository.vehicleState.value, 1_000_000L, testScheduler.currentTime)
        try {
            session.start()
            val bad = heartbeatFrame(systemId = 42).also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() }
            transport.emit(bad); runCurrent()
            assertEquals(ClassicCheckStage.WAITING_MAVLINK, assessment().stage)
            val heartbeat = heartbeatFrame(systemId = 42)
            transport.emit(heartbeat.copyOfRange(0, 5)); runCurrent()
            assertEquals(ClassicCheckStage.WAITING_MAVLINK, assessment().stage)
            transport.emit(heartbeat.copyOfRange(5, heartbeat.size)); runCurrent()
            assertEquals(ClassicCheckStage.WAITING_MEASUREMENTS, assessment().stage)
            transport.emit(frame(24, 30, 24, 99)); runCurrent()
            assertEquals(ClassicCheckStage.WAITING_MEASUREMENTS, assessment().stage)
            assertEquals(1L, repository.vehicleState.value.mavlinkDiagnostics.ignoredOtherSource)
            val rc = ByteArray(42).apply { putUInt16(4, 1500); this[40] = 1; this[41] = 255.toByte() }
            transport.emit(frame(24,30,24) + frame(33,28,104) + frame(30,28,39) + frame(74,20,20) +
                frame(1,31,124) + frame(65,42,118,payload = rc)); runCurrent()
            assertEquals(listOf("GPS", "Position", "Attitude", "Battery", "Rover HUD", "System status", "RC input"), assessment().measurementMessages)
            assertTrue(assessment().freshRcChannels)
            advanceTimeBy(5_001); runCurrent()
            transport.emit(heartbeatFrame(systemId = 42)); runCurrent()
            assertEquals(ClassicCheckStage.WAITING_MEASUREMENTS, assessment().stage)
            assertTrue(assessment().measurementMessages.isEmpty())
            transport.emit(frame(1,31,124) + frame(65,42,118,payload = rc)); runCurrent()
            assertEquals(listOf("Battery", "System status", "RC input"), assessment().measurementMessages)
            session.stop(); session.start()
            link = link.copy(connectedAtElapsedMillis = testScheduler.currentTime)
            assertEquals(ClassicCheckStage.WAITING_BYTES, assessment().stage)
            assertTrue(repository.vehicleState.value.mavlinkDiagnostics.messageObservations.isEmpty())
        } finally { session.stop(); session.close() }
    }

    @Test fun `radio status is observed without selecting autopilot or refreshing heartbeat and resets next session`() = runBlocking {
        val transport = FakeTransport()
        val repository = VehicleRepositoryImpl()
        val session = MavlinkSession(transport, MavlinkParser(), MavlinkMessageRouter(repository), repository, scope = this, elapsedClock = { System.nanoTime() / 1_000_000 })
        val radio = mavlink1TestFrame(109, ByteArray(9).apply {
            putUInt16(0, 3); putUInt16(2, 4); this[4] = 95.toByte()
        }, 185, systemId = 68, componentId = 68)
        try {
            session.start()
            transport.emit(radio)
            waitUntil { repository.vehicleState.value.mavlinkDiagnostics.validatedRadioStatusFrames == 1L }
            val state = repository.vehicleState.value
            assertEquals(0L, state.mavlinkDiagnostics.decodedMessages)
            assertEquals(0L, state.mavlinkDiagnostics.acceptedMessages)
            assertTrue(state.mavlinkDiagnostics.messageObservations.isEmpty())
            assertNull(state.lastHeartbeatAtEpochMillis)
            assertNull(state.rcInput.lastUpdatedAtEpochMillis)
            assertEquals(68, state.mavlinkDiagnostics.latestRadioStatus?.componentId)
            transport.emit(heartbeatFrame(systemId = 42, componentId = 1))
            waitUntil { repository.vehicleState.value.mavlinkDiagnostics.acceptedMessages == 1L }
            assertEquals(42, repository.vehicleState.value.systemId)
            assertEquals(1L, repository.vehicleState.value.mavlinkDiagnostics.validatedRadioStatusFrames)
            session.stop()
            session.start()
            assertEquals(0L, repository.vehicleState.value.mavlinkDiagnostics.validatedRadioStatusFrames)
            assertNull(repository.vehicleState.value.mavlinkDiagnostics.latestRadioStatus)
        } finally { session.stop(); session.close() }
    }

    @Test fun `home is selected source only resets on reconnect and never transmits`() = runBlocking {
        val base = FakeTransport()
        var sends = 0
        val transport = object : VehicleTransport by base {
            override suspend fun send(data: ByteArray) { sends++ }
        }
        val repository = VehicleRepositoryImpl()
        val session = MavlinkSession(transport, MavlinkParser(), MavlinkMessageRouter(repository), repository, scope = this, elapsedClock = { System.nanoTime() / 1_000_000 })
        fun home(system: Int = 42, component: Int = 1, lat: Long = -353632621) =
            mavlinkTestFrame(242, ByteArray(52).apply { putUInt32(0, lat); putUInt32(4, 1491652374) }, 104, system, component)
        try {
            session.start()
            base.emit(home() + heartbeatFrame(systemId = 42) + home() + home(99, lat = 1) + home(component = 2, lat = 2))
            waitUntil { repository.vehicleState.value.mavlinkDiagnostics.decodedMessages == 5L }
            val state = repository.vehicleState.value
            assertEquals(-35.3632621, state.homePosition!!.latitude!!, 0.00000001)
            assertEquals(1L, state.mavlinkDiagnostics.ignoredBeforeHeartbeat)
            assertEquals(2L, state.mavlinkDiagnostics.ignoredOtherSource)
            assertEquals(2L, state.mavlinkDiagnostics.acceptedMessages)
            val observation = state.mavlinkDiagnostics.messageObservations.single { it.type.messageId == 242 }
            assertEquals(1L, observation.accepted)
            session.stop()
            assertEquals(state.homePosition, repository.vehicleState.value.homePosition)
            session.start()
            assertNull(repository.vehicleState.value.homePosition)
            assertEquals(0, sends)
        } finally { session.stop(); session.close() }
    }

    @Test fun `firmware is selected source only resets on reconnect and never transmits`() = runBlocking {
        val base = FakeTransport()
        var sends = 0
        val transport = object : VehicleTransport by base {
            override suspend fun send(data: ByteArray) { sends++ }
        }
        val repository = VehicleRepositoryImpl()
        val session = MavlinkSession(transport, MavlinkParser(), MavlinkMessageRouter(repository), repository, scope = this, elapsedClock = { System.nanoTime() / 1_000_000 })
        fun version(system: Int = 42, component: Int = 1, value: Long = 0x040700FF) =
            mavlinkTestFrame(148, ByteArray(60).apply { putUInt32(16, value) }, 178, system, component)
        try {
            session.start()
            base.emit(version() + heartbeatFrame(systemId = 42) + version() + version(99, value = 1) + version(component = 2, value = 2))
            waitUntil { repository.vehicleState.value.mavlinkDiagnostics.decodedMessages == 5L }
            val state = repository.vehicleState.value
            assertEquals(0x040700FFL, state.autopilotVersion!!.firmwareVersion)
            assertEquals(1L, state.mavlinkDiagnostics.ignoredBeforeHeartbeat)
            assertEquals(2L, state.mavlinkDiagnostics.ignoredOtherSource)
            assertEquals(2L, state.mavlinkDiagnostics.acceptedMessages)
            session.stop()
            assertEquals(state.autopilotVersion, repository.vehicleState.value.autopilotVersion)
            session.start()
            assertNull(repository.vehicleState.value.autopilotVersion)
            assertEquals(0, sends)
        } finally { session.stop(); session.close() }
    }

    @Test fun `rc and pwm require selected heartbeat identity and never transmit`() = runBlocking {
        val base = FakeTransport()
        var sends = 0
        val transport = object : VehicleTransport by base {
            override suspend fun send(data: ByteArray) { sends++ }
        }
        val repository = VehicleRepositoryImpl()
        val session = MavlinkSession(transport, MavlinkParser(), MavlinkMessageRouter(repository), repository,
            scope = this, elapsedClock = { System.nanoTime() / 1_000_000 })
        fun rc(system: Int, component: Int = 1, value: Int = 1500): ByteArray {
            val payload = ByteArray(42).apply { putUInt16(4, value); this[40] = 1; this[41] = 255.toByte() }
            return mavlinkTestFrame(65, payload, 118, system, component)
        }
        fun pwm(system: Int, value: Int = 1500) = mavlink1TestFrame(36,
            ByteArray(21).apply { putUInt16(4, value) }, 222, systemId = system)
        try {
            session.start()
            base.emit(rc(42) + pwm(42) + heartbeatFrame(systemId = 42) +
                rc(42) + pwm(42) + rc(99, value = 2000) + pwm(99, 2000) + rc(42, component = 2))
            waitUntil { repository.vehicleState.value.mavlinkDiagnostics.decodedMessages == 8L }
            val state = repository.vehicleState.value
            assertEquals(1500, state.rcInput.channelsMicroseconds[0])
            assertEquals(1500, state.pwmOutputs.single().outputsMicroseconds[0])
            assertEquals(2L, state.mavlinkDiagnostics.ignoredBeforeHeartbeat)
            assertEquals(3L, state.mavlinkDiagnostics.ignoredOtherSource)
            assertEquals(3L, state.mavlinkDiagnostics.acceptedMessages)
            val observed = state.mavlinkDiagnostics.messageObservations.associateBy { it.type.messageId }
            assertEquals(1L, observed.getValue(0).accepted)
            assertEquals(1L, observed.getValue(65).accepted)
            assertTrue(state.rcInput.lastUpdatedAtElapsedMillis != null)
            assertEquals(state.rcInput.lastUpdatedAtElapsedMillis, observed.getValue(65).lastAcceptedAtElapsedMillis)
            assertEquals(1L, observed.getValue(65).beforeHeartbeat)
            assertEquals(2L, observed.getValue(65).otherSource)
            assertEquals(1L, observed.getValue(36).accepted)
            assertTrue(state.pwmOutputs.single().lastUpdatedAtElapsedMillis != null)
            assertEquals(state.pwmOutputs.single().lastUpdatedAtElapsedMillis, observed.getValue(36).lastAcceptedAtElapsedMillis)
            assertEquals(1L, observed.getValue(36).otherSource)
            session.stop()
            assertFalse(repository.vehicleState.value.mavlinkDiagnostics.active)
            assertEquals(state.mavlinkDiagnostics.messageObservations,
                repository.vehicleState.value.mavlinkDiagnostics.messageObservations)
            session.start()
            assertTrue(repository.vehicleState.value.mavlinkDiagnostics.messageObservations.isEmpty())
            assertNull(repository.vehicleState.value.rcInput.lastUpdatedAtElapsedMillis)
            assertEquals(0, sends)
        } finally { session.stop(); session.close() }
    }

    @Test fun `version1 heartbeat still expires`() = runBlocking {
        val transport = FakeTransport()
        val repository = VehicleRepositoryImpl()
        val session = newSession(transport, repository, timeoutMillis = 80, checkIntervalMillis = 5)
        try {
            session.start()
            transport.emit(heartbeat1Frame())
            waitUntil { repository.vehicleState.value.mavlinkDiagnostics.acceptedMessages == 1L }
            waitUntil { repository.vehicleState.value.connectionStatus == VehicleConnectionState.DEGRADED }
            assertEquals(TransportStatus.OPEN, transport.connectionState.value.status)
        } finally { session.stop(); session.close() }
    }
    @Test fun `version1 selects autopilot without loosening mixed version source filtering`() = runBlocking {
        val transport = FakeTransport()
        val repository = VehicleRepositoryImpl()
        val session = newSession(transport, repository)
        try {
            session.start()
            transport.emit(heartbeat1Frame(42, MavlinkMessage.MAV_AUTOPILOT_INVALID) +
                heartbeat1Frame(42) + heartbeatFrame(systemId = 99) +
                globalPositionFrame(42, 451_000_000) + heartbeat1Frame(99))
            waitUntil { repository.vehicleState.value.mavlinkDiagnostics.decodedMessages == 5L }
            val state = repository.vehicleState.value
            assertEquals(42, state.systemId)
            assertEquals(VehicleConnectionState.CONNECTED, state.connectionStatus)
            assertEquals(45.1, state.position.latitude!!, 0.000001)
            assertEquals(3L, state.mavlinkDiagnostics.decodedV1Messages)
            assertEquals(2L, state.mavlinkDiagnostics.decodedV2Messages)
            assertEquals(2L, state.mavlinkDiagnostics.acceptedMessages)
            assertEquals(1L, state.mavlinkDiagnostics.ignoredBeforeHeartbeat)
            assertEquals(2L, state.mavlinkDiagnostics.ignoredOtherSource)
            session.stop()
            assertFalse(repository.vehicleState.value.mavlinkDiagnostics.active)
            assertEquals(3L, repository.vehicleState.value.mavlinkDiagnostics.decodedV1Messages)
        } finally { session.close() }
    }
    @Test fun `cancelled closed startup cannot clear a replacement session`() = runBlocking {
        val repository = VehicleRepositoryImpl()
        val stalled = object : VehicleTransport by FakeTransport() {
            override suspend fun connect(): Unit = awaitCancellation()
        }
        val old = MavlinkSession(stalled, MavlinkParser(), MavlinkMessageRouter(repository), repository, scope = this, elapsedClock = { System.nanoTime() / 1_000_000 })
        val pending = launch(start = CoroutineStart.UNDISPATCHED) { old.start() }
        val replacement = MavlinkSession(FakeTransport(), MavlinkParser(), MavlinkMessageRouter(repository), repository, scope = this, elapsedClock = { System.nanoTime() / 1_000_000 })
        try {
            // Queue cancellation, then start the replacement before the old catch block runs.
            pending.cancel()
            old.close()
            replacement.start()
            pending.join()
            assertEquals(VehicleConnectionState.CONNECTING, repository.vehicleState.value.connectionStatus)
            assertTrue(repository.vehicleState.value.mavlinkDiagnostics.active)
            old.close()
            assertEquals(VehicleConnectionState.CONNECTING, repository.vehicleState.value.connectionStatus)
        } finally { pending.cancel(); old.close(); replacement.close() }
    }

    @Test fun `session counts parser outcomes and source filtering without admitting rejected data`() = runBlocking {
        val transport = FakeTransport()
        val repository = VehicleRepositoryImpl()
        val session = newSession(transport, repository)
        try {
            session.start()
            val corrupt = heartbeatFrame().also { it[5] = 9 }
            val signed = heartbeatFrame().also { it[2] = 1 } + ByteArray(13)
            val flags = heartbeatFrame().also { it[2] = 2 }
            val bytes = byteArrayOf(1, 2, 3) + globalPositionFrame(42, 451_000_000) +
                heartbeatFrame(autopilot = MavlinkMessage.MAV_AUTOPILOT_INVALID) + corrupt + signed + flags +
                mavlinkTestFrame(999, byteArrayOf(1), 0) + mavlinkTestFrame(74, ByteArray(21), 20) +
                heartbeatFrame(systemId = 42) + heartbeatFrame(systemId = 99) + globalPositionFrame(42, 451_000_000)
            transport.emit(bytes)
            waitUntil { repository.vehicleState.value.mavlinkDiagnostics.acceptedMessages == 2L }
            val d = repository.vehicleState.value.mavlinkDiagnostics
            assertEquals(TelemetryLinkKind.BLE, d.linkKind)
            assertEquals(1L, d.receivedChunks)
            assertEquals(bytes.size.toLong(), d.receivedBytes)
            assertEquals(5L, d.decodedMessages)
            assertEquals(2L, d.ignoredBeforeHeartbeat)
            assertEquals(1L, d.ignoredOtherSource)
            assertEquals(1L, d.checksumFailures)
            assertEquals(1L, d.malformedPayloads)
            assertEquals(1L, d.signedPacketsRejected)
            assertEquals(1L, d.unsupportedFlags)
            assertEquals(1L, d.unsupportedMessages)
            assertEquals(999, d.lastUnsupportedMessageId)
            assertEquals(42, repository.vehicleState.value.systemId)
            assertEquals(45.1, repository.vehicleState.value.position.latitude!!, 0.000001)
        } finally { session.stop(); session.close() }
    }

    @Test fun `fragment counters remain after close and reset on a new receive session`() = runBlocking {
        val transport = FakeTransport()
        val repository = VehicleRepositoryImpl()
        val session = newSession(transport, repository)
        try {
            session.start()
            val frame = heartbeatFrame()
            transport.emit(frame.copyOfRange(0, 5))
            waitUntil { repository.vehicleState.value.mavlinkDiagnostics.receivedChunks == 1L }
            assertEquals(0L, repository.vehicleState.value.mavlinkDiagnostics.decodedMessages)
            assertEquals(0L, repository.vehicleState.value.mavlinkDiagnostics.parserErrors)
            transport.emit(frame.copyOfRange(5, frame.size))
            waitUntil { repository.vehicleState.value.mavlinkDiagnostics.acceptedMessages == 1L }
            session.stop()
            val closed = repository.vehicleState.value.mavlinkDiagnostics
            assertTrue(!closed.active)
            assertEquals(2L, closed.receivedChunks)
            assertEquals(frame.size.toLong(), closed.receivedBytes)
            assertEquals(1L, closed.decodedMessages)
            session.start()
            val fresh = repository.vehicleState.value.mavlinkDiagnostics
            assertTrue(fresh.active)
            assertEquals(0L, fresh.receivedChunks)
            assertEquals(0L, fresh.acceptedMessages)
            assertNull(fresh.lastAcceptedAtEpochMillis)
        } finally { session.stop(); session.close() }
    }

    @Test fun `unframed noise is counted as bytes but never invented parser failures`() = runBlocking {
        val transport = FakeTransport()
        val repository = VehicleRepositoryImpl()
        val session = newSession(transport, repository)
        try {
            session.start()
            transport.emit("not mavlink".encodeToByteArray())
            waitUntil { repository.vehicleState.value.mavlinkDiagnostics.receivedBytes > 0L }
            val counters = repository.vehicleState.value.mavlinkDiagnostics
            assertEquals(0L, counters.decodedMessages)
            assertEquals(0L, counters.parserErrors)
            assertEquals(VehicleConnectionState.CONNECTING, repository.vehicleState.value.connectionStatus)
        } finally { session.stop(); session.close() }
    }

    @Test
    fun `socket open does not connect vehicle until an autopilot heartbeat arrives`() = runBlocking {
        val transport = FakeTransport()
        val repository = VehicleRepositoryImpl()
        val session = newSession(transport, repository)
        try {
            session.start()
            assertEquals(TransportStatus.OPEN, transport.connectionState.value.status)
            assertEquals(VehicleConnectionState.CONNECTING, repository.vehicleState.value.connectionStatus)

            transport.emit(heartbeat(systemId = 1, componentId = 1, autopilot = MavlinkMessage.MAV_AUTOPILOT_INVALID))
            delay(20)
            assertEquals(VehicleConnectionState.CONNECTING, repository.vehicleState.value.connectionStatus)

            transport.emit(heartbeat(systemId = 1, componentId = 1, autopilot = 3, customMode = 10, baseMode = 128))
            waitUntil { repository.vehicleState.value.connectionStatus == VehicleConnectionState.CONNECTED }
            assertEquals(1, repository.vehicleState.value.systemId)
            assertEquals(1, repository.vehicleState.value.componentId)
            assertEquals("AUTO", repository.vehicleState.value.mode)
            assertTrue(repository.vehicleState.value.armed == true)
        } finally {
            session.stop()
            session.close()
        }
    }

    @Test
    fun `ESP32 heartbeat first leaves ArduPilot telemetry selectable`() = runBlocking {
        val transport = FakeTransport()
        val repository = VehicleRepositoryImpl()
        val session = newSession(transport, repository)
        try {
            session.start()
            // The motor bridge shares system 1 but advertises an onboard component, not an autopilot.
            transport.emit(heartbeatFrame(systemId = 1, componentId = 200,
                autopilot = MavlinkMessage.MAV_AUTOPILOT_INVALID, type = 18, baseMode = 128))
            waitUntil { repository.vehicleState.value.mavlinkDiagnostics.decodedMessages == 1L }
            assertEquals(VehicleConnectionState.CONNECTING, repository.vehicleState.value.connectionStatus)
            assertEquals(1L, repository.vehicleState.value.mavlinkDiagnostics.ignoredBeforeHeartbeat)

            transport.emit(heartbeat(systemId = 1, componentId = 1, autopilot = 3) +
                globalPositionFrame(systemId = 1, latitudeE7 = 451_000_000) +
                heartbeatFrame(systemId = 1, componentId = 200,
                    autopilot = MavlinkMessage.MAV_AUTOPILOT_INVALID, type = 18))
            waitUntil { repository.vehicleState.value.mavlinkDiagnostics.decodedMessages == 4L }
            val state = repository.vehicleState.value
            assertEquals(1, state.systemId)
            assertEquals(1, state.componentId)
            assertEquals(VehicleConnectionState.CONNECTED, state.connectionStatus)
            assertEquals(45.1, state.position.latitude!!, 0.000001)
            assertEquals(2L, state.mavlinkDiagnostics.acceptedMessages)
            assertEquals(1L, state.mavlinkDiagnostics.ignoredOtherSource)
        } finally { session.stop(); session.close() }
    }

    @Test
    fun `session pins its first autopilot identity and ignores other systems`() = runBlocking {
        val transport = FakeTransport()
        val repository = VehicleRepositoryImpl()
        val session = newSession(transport, repository)
        try {
            session.start()
            transport.emit(heartbeat(systemId = 42, componentId = 17, autopilot = 3, customMode = 4))
            waitUntil { repository.vehicleState.value.connectionStatus == VehicleConnectionState.CONNECTED }

            transport.emit(heartbeat(systemId = 99, componentId = 1, autopilot = 3, customMode = 10, baseMode = 128))
            delay(20)

            assertEquals(42, repository.vehicleState.value.systemId)
            assertEquals(17, repository.vehicleState.value.componentId)
            assertEquals("HOLD", repository.vehicleState.value.mode)
            assertEquals(false, repository.vehicleState.value.armed)
        } finally {
            session.stop()
            session.close()
        }
    }

    @Test
    fun `only selected autopilot telemetry is routed after its heartbeat`() = runBlocking {
        val transport = FakeTransport()
        val repository = VehicleRepositoryImpl()
        val session = newSession(transport, repository)
        try {
            session.start()
            val positionBeforeHeartbeat = globalPositionFrame(systemId = 42, latitudeE7 = 451_000_000)
            transport.emit(positionBeforeHeartbeat)
            assertNull(repository.vehicleState.value.position.latitude)

            transport.emit(heartbeat(systemId = 42, componentId = 1, autopilot = 3))
            waitUntil { repository.vehicleState.value.connectionStatus == VehicleConnectionState.CONNECTED }
            transport.emit(globalPositionFrame(systemId = 99, latitudeE7 = 123_000_000))
            transport.emit(globalPositionFrame(systemId = 42, latitudeE7 = 451_000_000))

            waitUntil { repository.vehicleState.value.position.latitude != null }
            assertEquals(45.1, repository.vehicleState.value.position.latitude!!, 0.000001)
        } finally {
            session.stop()
            session.close()
        }
    }

    @Test
    fun `missing heartbeat degrades vehicle while socket remains open`() = runBlocking {
        val transport = FakeTransport()
        val repository = VehicleRepositoryImpl()
        val session = newSession(transport, repository, timeoutMillis = 30, checkIntervalMillis = 5)
        try {
            session.start()
            waitUntil { repository.vehicleState.value.connectionStatus == VehicleConnectionState.DEGRADED }
            assertEquals(TransportStatus.OPEN, transport.connectionState.value.status)
            assertNull(repository.vehicleState.value.armed)
        } finally {
            session.stop()
            session.close()
        }
    }

    private fun newSession(
        transport: VehicleTransport,
        repository: VehicleRepositoryImpl,
        timeoutMillis: Long = 5_000,
        checkIntervalMillis: Long = 10
    ) = MavlinkSession(
        transport = transport,
        parser = MavlinkParser(),
        router = MavlinkMessageRouter(repository),
        vehicleRepository = repository,
        heartbeatTimeoutMillis = timeoutMillis,
        heartbeatCheckIntervalMillis = checkIntervalMillis,
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
        elapsedClock = { System.nanoTime() / 1_000_000 }
    )

    private suspend fun waitUntil(predicate: () -> Boolean) {
        repeat(1_000) {
            if (predicate()) return
            delay(5)
        }
        assertTrue("Condition did not become true", predicate())
    }

    private fun heartbeat(
        systemId: Int,
        componentId: Int,
        autopilot: Int,
        customMode: Long = 0,
        baseMode: Int = 0
    ): ByteArray = heartbeatFrame(customMode, baseMode, systemId, componentId, autopilot)

    private fun globalPositionFrame(systemId: Int, latitudeE7: Int): ByteArray {
        val payload = ByteArray(28)
        payload.putInt32(4, latitudeE7)
        payload.putInt32(8, 1_512_000_000)
        payload.putInt16(20, 50)
        return mavlinkTestFrame(33, payload, 104, systemId = systemId, componentId = 1)
    }

    private class FakeTransport(override val linkKind: TelemetryLinkKind = TelemetryLinkKind.BLE) : VehicleTransport {
        override val connectionState = MutableStateFlow(ConnectionState())
        private val packets = MutableSharedFlow<ByteArray>(extraBufferCapacity = 8)
        @Volatile var lastCollectorThread: String? = null
        override suspend fun connect() {
            connectionState.value = ConnectionState(status = TransportStatus.OPEN)
        }
        override suspend fun disconnect() {
            connectionState.value = ConnectionState()
        }
        override suspend fun send(data: ByteArray) = Unit
        override fun receive(): Flow<ByteArray> = packets.asSharedFlow().onEach {
            lastCollectorThread = Thread.currentThread().name
        }
        suspend fun emit(bytes: ByteArray) { packets.emit(bytes) }
    }
}
