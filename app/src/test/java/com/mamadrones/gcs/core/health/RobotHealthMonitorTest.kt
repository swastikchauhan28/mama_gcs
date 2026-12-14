package com.mamadrones.gcs.core.health

import com.mamadrones.gcs.domain.model.*
import org.junit.Assert.*
import org.junit.Test

class RobotHealthMonitorTest {
    private fun live(now: Long = 1_000, session: Long = 1) = VehicleState(
        systemId = 1, componentId = 1, connectionStatus = VehicleConnectionState.CONNECTED,
        lastHeartbeatAtElapsedMillis = now,
        battery = BatteryState(percentage = 55, voltage = 24.0, lastUpdatedAtElapsedMillis = now),
        systemStatus = AutopilotSystemStatus(sensorsPresent = 3, sensorsEnabled = 1, sensorsHealthy = 1,
            lastUpdatedAtElapsedMillis = now),
        gps = GpsState(fix = GpsFix.RTK_FLOAT, lastUpdatedAtElapsedMillis = now),
        mavlinkDiagnostics = MavlinkDiagnostics(active = true, startedAtElapsedMillis = session))

    @Test fun missingIsUnknownAndQuiet() {
        val result = RobotHealthMonitor().sample(VehicleState(), 1_000, 1)
        assertFalse(result.live)
        assertTrue(result.readings.all { it.age == ReadingAge.UNAVAILABLE })
        assertTrue(result.events.isEmpty())
    }
    @Test fun agesExpireWithoutPacketsAndRecover() {
        val monitor = RobotHealthMonitor()
        val v = live()
        assertTrue(monitor.sample(v, 1_000, 1).live)
        val stale = monitor.sample(v, 12_000, 2)
        assertFalse(stale.live)
        assertTrue(stale.readings.all { it.age == ReadingAge.STALE })
        val recovered = monitor.sample(live(13_000), 13_000, 3)
        assertTrue(recovered.live)
        assertTrue(recovered.events.any { it.title == "Connection: fresh" })
    }
    @Test fun disconnectedCannotShowFreshAndFutureTimeUnavailable() {
        val v = live().copy(connectionStatus = VehicleConnectionState.DISCONNECTED)
        assertTrue(RobotHealthMonitor().sample(v, 1_000, 1).readings.all { it.age == ReadingAge.STALE })
        assertTrue(RobotHealthMonitor().sample(live(2_000), 1_000, 1).readings.all { it.age == ReadingAge.UNAVAILABLE })
    }
    @Test fun sensorFaultRequiresPresentEnabledAndFresh() {
        val v = live()
        assertFalse(RobotHealthMonitor().sample(v, 1_000, 1).readings.first { it.title == "Sensors & software" }.issue)
        val fault = v.copy(systemStatus = v.systemStatus.copy(sensorsHealthy = 0))
        assertTrue(RobotHealthMonitor().sample(fault, 1_000, 1).readings.first { it.title == "Sensors & software" }.issue)
        assertFalse(RobotHealthMonitor().sample(fault, 12_000, 1).readings.any { it.issue })
    }
    @Test fun repeatedWarningIsGroupedAndPrivateTextExcluded() {
        val monitor = RobotHealthMonitor()
        var result = monitor.sample(live(), 1_000, 1)
        repeat(4) { i -> result = monitor.sample(live().copy(statusTexts = listOf(VehicleStatusText(3, "private text", i.toLong()))), 1_000, i.toLong()) }
        assertEquals(4, result.events.first().count)
        assertFalse(result.events.any { "private" in it.title })
        val same = monitor.sample(live().copy(statusTexts = listOf(VehicleStatusText(3, "private text", 3))), 1_000, 5)
        assertEquals(result.events, same.events)
    }
    @Test fun ringIsBoundedAndNewSessionClearsHistoryAndRate() {
        val monitor = RobotHealthMonitor()
        var result = monitor.sample(live(), 1_000, 1)
        repeat(100) { i -> result = monitor.sample(live().copy(gps = live().gps.copy(fix = if (i % 2 == 0) GpsFix.RTK_FIXED else GpsFix.RTK_FLOAT)), 1_000, i.toLong()) }
        assertEquals(60, result.events.size)
        assertTrue(result.dropped > 0)
        val reset = monitor.sample(live(session = 2), 1_000, 200)
        assertEquals(0, reset.dropped)
        assertTrue(reset.events.size < 60)
        assertNull(reset.bytesPerSecond)
        assertNotEquals(result.observations.first().sessionToken, reset.observations.first().sessionToken)
    }
    @Test fun inputRateUsesElapsedTimeAndHandlesCounterReset() {
        val monitor = RobotHealthMonitor()
        monitor.sample(live(), 1_000, 100)
        val v = live(2_000).copy(mavlinkDiagnostics = live().mavlinkDiagnostics.copy(receivedBytes = 240))
        assertEquals(240L, monitor.sample(v, 2_000, 1).bytesPerSecond)
        assertNull(monitor.sample(live(3_000), 3_000, 2).bytesPerSecond)
    }

    @Test fun savedObservationsUseOnlyFixedCategoriesAndStates() {
        val result = RobotHealthMonitor().sample(live().copy(statusTexts = listOf(
            VehicleStatusText(3, "private rover location", 123))), 1_000, 2_000)
        assertTrue(result.observations.any { it.kind == HealthKind.GPS && it.status == HealthStatus.RTK_FLOAT })
        assertTrue(result.observations.any { it.kind == HealthKind.CUBE_WARNING &&
            it.status == HealthStatus.WARNING_REPORTED })
        assertFalse(result.observations.toString().contains("private rover location"))
    }
}
