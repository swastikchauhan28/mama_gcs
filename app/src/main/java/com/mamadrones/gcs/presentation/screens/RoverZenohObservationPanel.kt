package com.mamadrones.gcs.presentation.screens

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.mamadrones.gcs.data.transport.*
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

/** A display-only view of one bounded Zenoh report. Never use this as drive authority. */
internal fun zenohObservation(state: RoverZenohUiState, nowMs: Long, components: Boolean): PanelSpec {
    val age = if (state.sessionOpen) roverZenohAge(nowMs, state.receivedAtMs) else RoverZenohAge.LOST
    val report = currentZenohReport(state, nowMs)
    if (report == null) return PanelSpec(
        "Rover report",
        when (age) {
            RoverZenohAge.WAITING -> "Waiting for the first message"
            RoverZenohAge.STALE -> "Data delayed · values hidden"
            RoverZenohAge.FRESH -> "Waiting for a valid message"
            RoverZenohAge.LOST -> "No live data"
        }, emptyList(), "Old values are not shown. Drive stays locked without live data.")

    val base = report.base
    val rows = mutableListOf(
        "Mode" to roverModeName(base.mode),
        "Motors" to if (base.armed) "Armed" else "Disarmed",
        "E-stop" to if (base.estop) "Active" else "Not reported active",
        "GPS quality" to roverRtkName(base.rtk),
        "Speed" to "%.2f m/s".format(Locale.ROOT, base.speedMps),
        "Faults" to base.faults.joinToString { roverFaultHelp(it, report.faultMode).title }.ifEmpty { "None reported" },
        "Battery" to "Not reported",
    )
    if (components) {
        report.components?.values?.forEach { (name, value) -> rows += roverComponentName(name) to roverWords(value) }
    }
    return PanelSpec("Rover report", "Live · source not verified", rows,
        "Mode set by: ${roverSourceName(report.modeSource)}. The rover does not say how old each part's value is. Do not use this page to decide that the rover is safe. Message inspector shows the original codes.")
}

@Composable
internal fun RoverZenohObservationPanel(state: RoverZenohUiState, modifier: Modifier = Modifier,
    components: Boolean = false) {
    val now = rememberZenohDisplayNow(state.sessionOpen)
    SubsystemCard(zenohObservation(state, now, components),
        modifier.testTag("zenoh-observation"))
}
