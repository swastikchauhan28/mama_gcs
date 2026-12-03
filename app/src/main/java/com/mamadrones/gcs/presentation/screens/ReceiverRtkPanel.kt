package com.mamadrones.gcs.presentation.screens

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.mamadrones.gcs.domain.model.ReceiverRtkState
import com.mamadrones.gcs.domain.model.TelemetryLinkKind
import com.mamadrones.gcs.domain.model.VehicleState
import kotlinx.coroutines.delay

/** Passive selected-Cube reports only. The app does not request or configure these messages. */
@Composable
fun ReceiverRtkPanel(vehicle: VehicleState, expectedLink: TelemetryLinkKind,
    modifier: Modifier = Modifier) {
    val now by produceState(SystemClock.elapsedRealtime()) {
        while (true) {
            delay(1_000L)
            value = SystemClock.elapsedRealtime()
        }
    }
    val selectedSession = vehicle.connected && vehicle.mavlinkDiagnostics.active &&
        vehicle.mavlinkDiagnostics.linkKind == expectedLink
    OutlinedCard(modifier.fillMaxWidth().testTag("rtk-receiver-panel")) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Cube receiver RTK telemetry", style = MaterialTheme.typography.titleMedium)
            when {
                !selectedSession -> Text("Connect this Cube link to observe receiver RTK reports.",
                    modifier = Modifier.testTag("rtk-receiver-empty"))
                vehicle.gpsRtk == null && vehicle.gps2Rtk == null ->
                    Text("RTK receiver telemetry not reported by selected Cube in this session.",
                        modifier = Modifier.testTag("rtk-receiver-empty"))
                else -> {
                    vehicle.gpsRtk?.let { ReceiverReport("GPS_RTK", "primary", it, now) }
                    vehicle.gps2Rtk?.let { ReceiverReport("GPS2_RTK", "secondary", it, now) }
                }
            }
            Text("Reports appear only if the Cube sends them. Health is a raw receiver code;" +
                " neither a report nor app-side RTCM output proves correction acceptance or field accuracy.",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ReceiverReport(name: String, tag: String, report: ReceiverRtkState, now: Long) {
    val age = report.ageMillis(now)
    val fresh = report.isFresh(now)
    Text("$name · ${report.reportsReceived} received · report age " +
        (age?.let { "${it / 1_000}s" } ?: "unknown") +
        if (fresh) " · fresh" else " · stale",
        modifier = Modifier.testTag("rtk-$tag-status"))
    Text("Last report: receiver ID ${report.receiverId} · health code ${report.healthCode}" +
        " (uninterpreted) · baseline rate ${report.baselineRateHz} Hz" +
        " · RTK satellites ${report.satellitesUsed}",
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.testTag("rtk-$tag-values"))
}
