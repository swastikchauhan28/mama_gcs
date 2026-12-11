package com.mamadrones.gcs.presentation.screens

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.mamadrones.gcs.data.rtk.RtkLogEntry
import com.mamadrones.gcs.data.rtk.RtkLogEvent
import com.mamadrones.gcs.data.rtk.RtkSessionLog
import com.mamadrones.gcs.data.rtk.RtkSessionSnapshot
import com.mamadrones.gcs.domain.model.GpsFix
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Session observations only; no URL, coordinate or raw packet reaches this panel. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RtkSessionLogPanel(log: RtkSessionSnapshot, modifier: Modifier = Modifier) {
    var showAllEvents by remember { mutableStateOf(false) }
    var showAllSamples by remember { mutableStateOf(false) }
    val maxSummaryItems = if (LocalDensity.current.fontScale >= 1.5f) 2 else 4
    OutlinedCard(modifier.fillMaxWidth().testTag("rtk-session-log")) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("RTK diagnosis · current session", style = MaterialTheme.typography.titleMedium)
            val latest = log.latest
            if (latest == null) {
                Text("Start NTRIP to collect timestamped diagnostics.")
            } else {
                Text("Live receiver and stream", style = MaterialTheme.typography.titleSmall)
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    maxItemsInEachRow = maxSummaryItems) {
                    SummaryMetric("Cube GPS ${fixLabel(latest.gpsFix)} for ${duration(log.currentFixDurationMillis)}" +
                        if (latest.gpsFresh) "" else " · stale/unavailable",
                        Modifier.weight(1f).widthIn(min = 152.dp), "rtk-summary-fix")
                    SummaryMetric("Caster ${latest.casterBitsPerSecond} bps · ${latest.casterBytesTotal} B total" +
                        " · RTCM output ${latest.forwardedBitsPerSecond} bps",
                        Modifier.weight(1f).widthIn(min = 152.dp), "rtk-summary-stream")
                    SummaryMetric("${latest.validatedFrames} validated · ${latest.forwardedFrames} forwarded" +
                        " · ${latest.rejectedFrames} rejected · GGA writes ${latest.ggaWrites}",
                        Modifier.weight(1f).widthIn(min = 152.dp), "rtk-summary-counts")
                    SummaryMetric("Satellites ${latest.satellites ?: "?"} · HDOP ${hdop(latest)}" +
                        " · GPS age ${latest.gpsAgeMillis?.let(::duration) ?: "?"}",
                        Modifier.weight(1f).widthIn(min = 152.dp), "rtk-summary-gps")
                }
                Text(guidance(log), style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.testTag("rtk-summary-guidance"))

                Column(Modifier.fillMaxWidth()
                    .heightIn(max = if (LocalDensity.current.fontScale >= 1.5f) 180.dp else 240.dp)
                    .verticalScroll(rememberScrollState()).testTag("rtk-details-scroll"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HorizontalDivider()
                Text("Important events · ${log.events.size}/${RtkSessionLog.MAX_EVENTS}" +
                    droppedText(log.droppedEvents), style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.testTag("rtk-event-count"))
                if (log.events.isEmpty()) Text("No events yet.")
                else {
                    TextButton(onClick = { showAllEvents = !showAllEvents },
                        modifier = Modifier.testTag("rtk-log-expand")) {
                        Text(if (showAllEvents) "Show recent events" else "Show all events")
                    }
                    (if (showAllEvents) log.events else log.events.takeLast(RECENT_ENTRIES))
                        .asReversed().forEachIndexed { index, entry ->
                            Text("${localTime(entry.atEpochMillis)} · +${duration(entry.elapsedMillis)}" +
                                " · ${entry.event.label()}",
                                modifier = Modifier.testTag("rtk-log-entry-$index"))
                            Text("Cube ${fixLabel(entry.gpsFix)} · caster ${entry.casterBitsPerSecond} bps" +
                                " · RTCM output ${entry.forwardedBitsPerSecond} bps",
                                style = MaterialTheme.typography.bodySmall)
                        }
                }

                HorizontalDivider()
                Text("Trend · ${log.samples.size}/${RtkSessionLog.MAX_SAMPLES}" +
                    droppedText(log.droppedSamples), style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.testTag("rtk-sample-count"))
                Text("One sample every 10 seconds, even when GGA writes occur.",
                    style = MaterialTheme.typography.bodySmall)
                if (log.samples.isNotEmpty()) {
                    TextButton(onClick = { showAllSamples = !showAllSamples },
                        modifier = Modifier.testTag("rtk-trend-expand")) {
                        Text(if (showAllSamples) "Show recent trend" else "Show all samples")
                    }
                    (if (showAllSamples) log.samples else log.samples.takeLast(RECENT_ENTRIES))
                        .asReversed().forEachIndexed { index, entry ->
                            Text("+${duration(entry.elapsedMillis)} · ${fixLabel(entry.gpsFix)}" +
                                " · caster ${entry.casterBitsPerSecond} bps" +
                                " · output ${entry.forwardedBitsPerSecond} bps",
                                modifier = Modifier.testTag("rtk-trend-entry-$index"))
                            Text("Sat ${entry.satellites ?: "?"} · HDOP ${hdop(entry)}" +
                                " · GGA writes ${entry.ggaWrites}",
                                style = MaterialTheme.typography.bodySmall)
                        }
                }
                }
            }
            Text("Rates average up to five seconds. Idle/resume events describe what the app observed." +
                " RTCM writes are app-side, not Cube acknowledgments. FLOAT/FIXED is Cube-reported;" +
                " this log cannot prove the cause or field accuracy.",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun SummaryMetric(value: String, modifier: Modifier = Modifier, tag: String) {
    Surface(modifier, color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.small) {
        Text(value, Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp).testTag(tag),
            style = MaterialTheme.typography.labelLarge)
    }
}

private const val RECENT_ENTRIES = 5
private val localFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
private fun localTime(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(localFormatter)
private fun duration(millis: Long): String {
    val seconds = millis.coerceAtLeast(0) / 1_000
    return if (seconds < 60) "${seconds}s" else "${seconds / 60}m ${seconds % 60}s"
}
private fun droppedText(count: Long) = if (count == 0L) "" else " · $count older dropped"
private fun fixLabel(fix: GpsFix) = fix.name.replace('_', ' ')
private fun hdop(entry: RtkLogEntry) = entry.hdop?.let { String.format(Locale.US, "%.2f", it) } ?: "?"

private fun guidance(log: RtkSessionSnapshot): String {
    val latest = log.latest ?: return ""
    return when {
        !latest.gpsFresh -> "Observed: Cube GPS telemetry is stale or unavailable."
        log.casterAccepted && latest.casterBytesTotal == 0L -> "Observed: caster accepted; no correction bytes yet."
        latest.casterBytesTotal > 0 && latest.validatedFrames == 0L ->
            "Observed: caster bytes arrived; no validated RTCM yet."
        latest.forwardedFrames > 0 && latest.gpsFix == GpsFix.RTK_FLOAT ->
            "Observed: app forwarded RTCM while Cube reports FLOAT. Receiver-side RTK health is needed to explain it."
        else -> "Compare event times with the trend; no receiver-side cause is established."
    }
}

private fun RtkLogEvent.label(): String = when (this) {
    RtkLogEvent.STARTED -> "NTRIP started"
    RtkLogEvent.CASTER_ACCEPTED -> "Caster accepted"
    RtkLogEvent.GGA_WRITTEN -> "First GGA written"
    RtkLogEvent.FIRST_CASTER_DATA -> "First caster data"
    RtkLogEvent.FIRST_RTCM_FORWARDED -> "First RTCM forwarded"
    RtkLogEvent.GPS_FIX_CHANGED -> "GPS fix changed"
    RtkLogEvent.SAMPLE -> "Periodic sample"
    RtkLogEvent.CASTER_IDLE -> "No caster bytes for 15 s"
    RtkLogEvent.CASTER_RESUMED -> "Caster bytes resumed"
    RtkLogEvent.RTCM_OUTPUT_IDLE -> "No app RTCM output for 15 s"
    RtkLogEvent.RTCM_OUTPUT_RESUMED -> "App RTCM output resumed"
    RtkLogEvent.CASTER_CLOSED -> "Caster closed stream"
    RtkLogEvent.GPS_UNAVAILABLE -> "Fresh GPS unavailable"
    RtkLogEvent.LINK_LOST -> "Cube link/heartbeat lost"
    RtkLogEvent.INPUT_LIMIT -> "Caster input limit reached"
    RtkLogEvent.CASTER_REJECTED -> "Caster rejected request"
    RtkLogEvent.CONNECTION_FAILED -> "Connection failed"
    RtkLogEvent.STOPPED -> "NTRIP stopped"
}
