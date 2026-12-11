package com.mamadrones.gcs.presentation.screens

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.mamadrones.gcs.data.rtk.NtripStreamSnapshot
import com.mamadrones.gcs.data.rtk.RtcmSignalGroup

/** Displays only evidence observed in this NTRIP session, with no credential or packet preview. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NtripStreamPanel(stream: NtripStreamSnapshot, active: Boolean, modifier: Modifier = Modifier) {
    val maxSummaryItems = if (LocalDensity.current.fontScale >= 1.5f) 2 else 4
    OutlinedCard(modifier.fillMaxWidth().testTag("ntrip-stream-panel")) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Correction flow", style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.testTag("ntrip-flow-heading"))
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                maxItemsInEachRow = maxSummaryItems) {
                StreamMetric("Caster input: ${if (active) stream.casterBitsPerSecond else 0} bps",
                    Modifier.weight(1f).widthIn(min = 152.dp), "ntrip-input-rate")
                StreamMetric("Validated RTCM forwarded: ${if (active) stream.forwardedBitsPerSecond else 0} bps",
                    Modifier.weight(1f).widthIn(min = 152.dp), "ntrip-output-rate")
                StreamMetric("Validated messages seen: ${stream.validatedFrames} · Forwarded: ${stream.forwardedFrames}",
                    Modifier.weight(1f).widthIn(min = 152.dp), "ntrip-message-totals")
                StreamMetric("Caster bytes this session: ${stream.casterBytesTotal}",
                    Modifier.weight(1f).widthIn(min = 152.dp), "ntrip-input-total")
            }
            Column(Modifier.fillMaxWidth()
                .heightIn(max = if (LocalDensity.current.fontScale >= 1.5f) 180.dp else 240.dp)
                .verticalScroll(rememberScrollState()).testTag("ntrip-details-scroll"),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Stream timing", style = MaterialTheme.typography.titleSmall)
            Text("First caster data: ${stream.firstCasterByteDelayMillis?.let { "${elapsedText(it)} after acceptance" }
                ?: if (stream.sessionEnded) "none observed" else "waiting"}",
                modifier = Modifier.testTag("ntrip-first-byte"))
            Text("Session: ${stream.endedAfterConnectMillis?.let { "ended ${elapsedText(it)} after acceptance" }
                ?: if (stream.sessionEnded) "ended before caster acceptance"
                else if (stream.connectedAtElapsedMillis != null) "caster accepted; active"
                else if (active) "connecting" else "not started"}",
                modifier = Modifier.testTag("ntrip-session-timing"))
            HorizontalDivider()
            Text("RTCM groups observed", style = MaterialTheme.typography.titleSmall)
            RtcmSignalGroup.entries.forEach { group ->
                Text("${group.label}: ${if (stream.observed(group)) "Seen" else "Not seen"}",
                    color = if (stream.observed(group)) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("ntrip-group-${group.name.lowercase()}"))
            }
            Text("Reference station ID: ${stream.baseStationId?.toString() ?: "Unavailable"}",
                modifier = Modifier.testTag("ntrip-base-id"))
            Text("Base map: unavailable until a reference station position is validated.",
                style = MaterialTheme.typography.bodySmall)
            HorizontalDivider()
            Text("Messages seen", style = MaterialTheme.typography.titleSmall)
            val topTypes = stream.typeCounts.entries.sortedWith(
                compareByDescending<Map.Entry<Int, Long>> { it.value }.thenBy { it.key }).take(12)
            if (topTypes.isEmpty()) Text("No validated RTCM message types yet.")
            topTypes.forEach { (type, count) ->
                Text("RTCM $type: $count", modifier = Modifier.testTag("ntrip-type-$type"))
            }
            val hidden = stream.typeCounts.size - topTypes.size
            if (hidden > 0 || stream.otherTypeFrames > 0)
                Text("$hidden more types · ${stream.otherTypeFrames} frames beyond the 32-type limit")
            Text("Rates average up to 5 seconds; the caster byte total counts all post-header data, including data that is not valid RTCM. Forwarded means written by this app; Cube acceptance and RTK fix remain unverified.",
                style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun StreamMetric(value: String, modifier: Modifier = Modifier, tag: String) {
    Surface(modifier, color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.small) {
        Text(value, Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp).testTag(tag),
            style = MaterialTheme.typography.labelLarge)
    }
}

private fun elapsedText(millis: Long): String {
    val tenths = (millis + 50) / 100
    return "${tenths / 10}.${tenths % 10} s"
}
