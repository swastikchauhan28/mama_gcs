package com.mamadrones.gcs.presentation.screens

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.mamadrones.gcs.data.transport.RoverZenohAge
import com.mamadrones.gcs.data.transport.roverZenohAge
import com.mamadrones.gcs.presentation.components.PanelSpec
import com.mamadrones.gcs.presentation.components.SubsystemCard
import java.util.Locale

/** A display-only view of one bounded Zenoh report. Never use this as drive authority. */
internal fun zenohObservation(state: RoverZenohUiState, nowMs: Long, components: Boolean): PanelSpec {
    val age = if (state.sessionOpen) roverZenohAge(nowMs, state.receivedAtMs) else RoverZenohAge.LOST
    val report = if (age == RoverZenohAge.FRESH) state.report else null
    if (report == null) return PanelSpec(
        "Zenoh rover report",
        when (age) {
            RoverZenohAge.WAITING -> "WAITING FOR TELEMETRY"
            RoverZenohAge.STALE -> "STALE · VALUES HIDDEN"
            RoverZenohAge.FRESH -> "WAITING FOR VALID REPORT"
            RoverZenohAge.LOST -> "NO CURRENT TELEMETRY"
        }, emptyList(), "No retained value is presented as live. Rover commands remain locked.")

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
    SubsystemCard(zenohObservation(state, SystemClock.elapsedRealtime(), components),
        modifier.testTag("zenoh-observation"))
}
