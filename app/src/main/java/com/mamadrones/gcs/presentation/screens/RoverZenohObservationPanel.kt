package com.mamadrones.gcs.presentation.screens

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.mamadrones.gcs.data.transport.RoverZenohAge
import com.mamadrones.gcs.data.transport.roverZenohAge
import com.mamadrones.gcs.data.transport.RoverZenohTelemetry
import com.mamadrones.gcs.presentation.components.PanelSpec
import com.mamadrones.gcs.presentation.components.SubsystemCard
import com.mamadrones.gcs.presentation.map.ReportedZenohPosition
import java.util.Locale
import kotlinx.coroutines.delay

/** A receipt can arrive between clock ticks; compare it with the actual monotonic time. */
@Composable
internal fun rememberZenohDisplayNow(sessionOpen: Boolean): Long {
    val tick by produceState(SystemClock.elapsedRealtime(), sessionOpen) {
        while (sessionOpen) { value = SystemClock.elapsedRealtime(); delay(250) }
    }
    return maxOf(tick, SystemClock.elapsedRealtime())
}

internal fun currentZenohReport(state: RoverZenohUiState?, nowMs: Long): RoverZenohTelemetry? =
    state?.report?.takeIf {
        state.sessionOpen && roverZenohAge(nowMs, state.receivedAtMs) == RoverZenohAge.FRESH
    }

/** Only a fresh receipt and a reported fix can place this unverified point on the map. */
internal fun reportedZenohPosition(state: RoverZenohUiState?, nowMs: Long): ReportedZenohPosition? {
    val report = currentZenohReport(state, nowMs) ?: return null
    // Conflicting GPS reports must not place a marker, even when the base fix is nonzero.
    if (report.components?.values?.get("gps") in setOf("NO_FIX", "DISCONNECTED")) return null
    val base = report.base
    val lat = base.latitude
    val lon = base.longitude
    if (base.rtk == 0 || !lat.isFinite() || lat !in -90.0..90.0 ||
        !lon.isFinite() || lon !in -180.0..180.0 || (lat == 0.0 && lon == 0.0)) return null
    return ReportedZenohPosition(lat, lon)
}

internal fun reportedZenohSummary(state: RoverZenohUiState?, nowMs: Long): String {
    val report = currentZenohReport(state, nowMs) ?: return "No current Zenoh telemetry · Battery unavailable"
    val base = report.base
    val mode = when (base.mode) {
        0 -> "Disarmed"; 1 -> "Manual"; 2 -> "Auto GPS + depth"
        3 -> "Auto depth"; 4 -> "Guided"; else -> "E-stop"
    }
    val rtk = listOf("No fix", "Single", "Float", "Fixed")[base.rtk]
    return "Reported $mode · ${if (base.armed) "Armed" else "Disarmed"} · RTK $rtk · " +
        "%.2f m/s · Battery unavailable".format(Locale.ROOT, base.speedMps)
}

/** A display-only view of one bounded Zenoh report. Never use this as drive authority. */
internal fun zenohObservation(state: RoverZenohUiState, nowMs: Long, components: Boolean): PanelSpec {
    val age = if (state.sessionOpen) roverZenohAge(nowMs, state.receivedAtMs) else RoverZenohAge.LOST
    val report = currentZenohReport(state, nowMs)
    if (report == null) return PanelSpec(
        "Zenoh rover report",
        when (age) {
            RoverZenohAge.WAITING -> "WAITING FOR TELEMETRY"
            RoverZenohAge.STALE -> "STALE · VALUES HIDDEN"
            RoverZenohAge.FRESH -> "WAITING FOR VALID REPORT"
            RoverZenohAge.LOST -> "NO CURRENT TELEMETRY"
        }, emptyList(), "No retained value is presented as live. Rover commands stay locked without current telemetry.")

    val base = report.base
    val mode = when (base.mode) {
        0 -> "DISARMED"; 1 -> "MANUAL"; 2 -> "AUTO GPS + DEPTH"
        3 -> "AUTO DEPTH"; 4 -> "GUIDED"; else -> "ESTOP"
    }
    val rows = mutableListOf(
        "Mode (reported)" to mode,
        "Arming (reported)" to if (base.armed) "ARMED" else "DISARMED",
        "Stop (reported)" to if (base.estop) "ACTIVE" else "Not reported active",
        "RTK (reported)" to listOf("NO FIX", "SINGLE", "FLOAT", "FIXED")[base.rtk],
        "Speed (reported)" to "%.2f m/s".format(Locale.ROOT, base.speedMps),
        "Faults (reported)" to base.faults.ifEmpty { listOf("none reported") }.joinToString(),
        "Battery" to "UNAVAILABLE",
    )
    if (components) {
        report.components?.values?.forEach { (name, value) -> rows += "$name (reported)" to value }
    }
    return PanelSpec("Zenoh rover report", "RECENT · SOURCE UNVERIFIED", rows,
        "Mode source: ${report.modeSource}. Component values have no individual freshness timestamp. This is monitoring evidence, not a safety or control verdict.")
}

@Composable
internal fun RoverZenohObservationPanel(state: RoverZenohUiState, modifier: Modifier = Modifier,
    components: Boolean = false) {
    val now = rememberZenohDisplayNow(state.sessionOpen)
    SubsystemCard(zenohObservation(state, now, components),
        modifier.testTag("zenoh-observation"))
}
