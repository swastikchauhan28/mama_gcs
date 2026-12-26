package com.mamadrones.gcs.presentation.screens

import com.mamadrones.gcs.data.transport.RoverComponentReport
import com.mamadrones.gcs.data.transport.RoverJsonTelemetry
import com.mamadrones.gcs.data.transport.RoverProgress
import com.mamadrones.gcs.data.transport.RoverZenohTelemetry
import com.mamadrones.gcs.presentation.components.chartValueText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoverZenohObservationPanelTest {
    private val report = RoverZenohTelemetry(
        RoverJsonTelemetry(1.0, 1, true, false, listOf("IMU_STALE"), 2, 0.4,
            18.5204, 73.8567),
        "zenoh_remote", RoverComponentReport(mapOf("gps" to "RTK_FLOAT")))

    @Test fun freshReportShowsOnlyReportedStateAndUnavailableBattery() {
        val state = RoverZenohUiState(sessionOpen = true, report = report, receivedAtMs = 1_000)
        val panel = zenohObservation(state, 1_500, components = true)
        assertEquals("Live", panel.status)
        assertTrue(panel.rows.contains("Mode" to "Manual"))
        assertTrue(panel.rows.contains("GPS quality" to "RTK float"))
        assertTrue(panel.rows.contains("Battery" to "Not reported"))
        assertTrue(panel.rows.contains("GPS receiver" to "RTK float"))
        assertTrue(panel.rows.contains("Faults" to "Motion sensor not updating"))
    }

    @Test fun modeSourceNamesTheRemoteAndStandstillIsNeverNegativeZero() {
        listOf("sbus", "sbus_switch").forEach {
            assertTrue("Set by: Remote." in RoverStatus.mode(report.copy(modeSource = it)).detail)
        }
        assertEquals(listOf("0 m/s", "0 m/s", "-0.40 m/s", "3"),
            listOf(-0.0, -0.003, -0.4).map { chartValueText(it, "m/s") } + chartValueText(3.0, ""))
    }

    @Test fun staleAndDisconnectedReportsHideAllValues() {
        val state = RoverZenohUiState(sessionOpen = true, report = report, receivedAtMs = 1_000)
        assertEquals(emptyList<Pair<String, String>>(), zenohObservation(state, 2_001, true).rows)
        assertEquals(emptyList<Pair<String, String>>(), zenohObservation(state, 3_501, true).rows)
        assertEquals(emptyList<Pair<String, String>>(),
            zenohObservation(state.copy(sessionOpen = false), 1_100, true).rows)
    }

    @Test fun mapPointAndOperateReadingsRequireFreshReportedFix() {
        val state = RoverZenohUiState(sessionOpen = true, report = report, receivedAtMs = 1_000)
        assertEquals(18.5204, reportedZenohPosition(state, 1_500)!!.latitude, 0.0)
        val shown = RoverStatus.instruments(state, 1_500).associate { it.key to it.value }
        assertEquals(mapOf("link" to "Live", "mode" to "Manual", "arming" to "Armed", "gps" to "RTK float",
            "speed" to "--", "faults" to "1 active"), shown)
        // vel_mps is not the real speed; only the GPS measurement is shown.
        val measured = state.copy(report = report.copy(progress = RoverProgress(speedSetMps = 0.6, gpsSpeedMps = 0.38)))
        val speed = RoverStatus.instruments(measured, 1_500).single { it.key == "speed" }
        assertEquals("0.38 m/s", speed.value)
        assertEquals(true, "0.60 m/s" in speed.detail)
        assertEquals("Not reported", RoverStatus.components(report).single { it.key == "battery" }.value)
        assertEquals(null, reportedZenohPosition(state, 2_001))
        assertEquals(null, reportedZenohPosition(state.copy(sessionOpen = false), 1_500))
        assertEquals(null, reportedZenohPosition(state.copy(
            report = report.copy(base = report.base.copy(rtk = 0))), 1_500))
        assertEquals(null, reportedZenohPosition(state.copy(
            report = report.copy(components = RoverComponentReport(mapOf("gps" to "NO_FIX")))), 1_500))
        assertEquals(null, reportedZenohPosition(state.copy(
            report = report.copy(components = RoverComponentReport(mapOf("gps" to "DISCONNECTED")))), 1_500))
        assertEquals(null, reportedZenohPosition(state.copy(
            report = report.copy(base = report.base.copy(latitude = 0.0, longitude = 0.0))), 1_500))
    }
}
