package com.mamadrones.gcs.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.mamadrones.gcs.data.rtk.RtkLogEntry
import com.mamadrones.gcs.data.rtk.RtkLogEvent
import com.mamadrones.gcs.data.rtk.RtkSessionLog
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Current-session observations only; this panel never reads a caster URL or packet payload. */
@Composable
fun RtkSessionLogPanel(entries: List<RtkLogEntry>, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    OutlinedCard(modifier.fillMaxWidth().testTag("rtk-session-log")) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("RTK diagnostic log", style = MaterialTheme.typography.titleMedium)
            Text("Device-local time · current NTRIP session only · newest first · ${entries.size}/${RtkSessionLog.MAX_ENTRIES} entries",
                style = MaterialTheme.typography.bodySmall)
            if (entries.isEmpty()) Text("Start NTRIP to collect timestamped diagnostics.")
            else {
                TextButton(onClick = { expanded = !expanded }, modifier = Modifier.testTag("rtk-log-expand")) {
                    Text(if (expanded) "Show recent entries" else "Show all entries")
                }
                val visible = if (expanded) entries else entries.takeLast(RECENT_ENTRIES)
                visible.asReversed().forEachIndexed { index, entry ->
                    if (index > 0) HorizontalDivider()
                    Text("${localTime(entry.atEpochMillis)} · +${entry.elapsedMillis / 1_000}s · ${entry.event.label()}",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.testTag("rtk-log-entry-$index"))
                    Text("Caster ${entry.casterBitsPerSecond} bps / ${entry.casterBytesTotal} B · RTCM ${entry.validatedFrames} validated, ${entry.forwardedFrames} forwarded, ${entry.rejectedFrames} rejected · output ${entry.forwardedBitsPerSecond} bps",
                        style = MaterialTheme.typography.bodySmall)
                    Text("Cube GPS ${entry.gpsFix.name.replace('_', ' ')}${if (entry.gpsFresh) "" else " (stale/unavailable)"} · satellites ${entry.satellites ?: "?"} · HDOP ${entry.hdop?.let { String.format(Locale.US, "%.2f", it) } ?: "?"} · GPS age ${entry.gpsAgeMillis?.let { "${it / 1_000}s" } ?: "?"} · GGA writes ${entry.ggaWrites}",
                        style = MaterialTheme.typography.bodySmall)
                    if (entry.observedGroups.isNotEmpty()) Text("RTCM groups: ${entry.observedGroups.joinToString { it.label }}",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            Text("Rates average up to five seconds. GGA and RTCM writes are app-side observations. Fix quality is reported by the Cube; this log cannot prove why FLOAT persists or measure field accuracy.",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

private const val RECENT_ENTRIES = 6
private val localFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

private fun localTime(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(localFormatter)

private fun RtkLogEvent.label(): String = when (this) {
    RtkLogEvent.STARTED -> "NTRIP started"
    RtkLogEvent.CASTER_ACCEPTED -> "Caster accepted"
    RtkLogEvent.GGA_WRITTEN -> "GGA written"
    RtkLogEvent.FIRST_CASTER_DATA -> "First caster data"
    RtkLogEvent.FIRST_RTCM_FORWARDED -> "First RTCM forwarded"
    RtkLogEvent.GPS_FIX_CHANGED -> "GPS fix changed"
    RtkLogEvent.SAMPLE -> "Periodic sample"
    RtkLogEvent.CASTER_CLOSED -> "Caster closed stream"
    RtkLogEvent.GPS_UNAVAILABLE -> "Fresh GPS unavailable"
    RtkLogEvent.LINK_LOST -> "Cube link/heartbeat lost"
    RtkLogEvent.INPUT_LIMIT -> "Caster input limit reached"
    RtkLogEvent.CASTER_REJECTED -> "Caster rejected request"
    RtkLogEvent.CONNECTION_FAILED -> "Connection failed"
    RtkLogEvent.STOPPED -> "NTRIP stopped"
}
