package com.mamadrones.gcs.presentation.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mamadrones.gcs.presentation.components.ScreenBody
import com.mamadrones.gcs.presentation.components.ScreenHeader

/** Static feature inventory. It must never be interpreted as a live vehicle readiness verdict. */
@Composable
fun CapabilityGuideScreen() = ScreenBody {
    ScreenHeader("Capabilities & limits", "Software guide · reviewed 24 Dec 2026")
    Text(
        "These are app features, not a check of the connected rover. Live measurements and physical readiness must be verified separately.",
        style = MaterialTheme.typography.bodyMedium,
    )
    CapabilitySection("AVAILABLE IN THE APP", listOf(
        "Telemetry and analysis" to "See rover messages, charts, link quality and an event log for the current connection. Live values clear when they go stale. Nothing is saved unless you save the event log.",
        "Local mission planning" to "Edit and save routes and field outlines, exchange GeoJSON/GPX files, and preview coverage using tool width and overlap. A route is sent to the rover only when you upload it on Drive.",
        "Map backgrounds" to "Use configured online MapLibre or Google Maps. Save selected OpenFreeMap field packs for offline viewing; Google Maps is not the offline source.",
        "RTK corrections" to "The NTRIP page can receive corrections from a caster and, when you turn it on, send them to the rover. Check that GPS reaches RTK float or fixed.",
    ))
    CapabilitySection("REQUIRES LIVE PROOF", listOf(
        "Position and accuracy" to "The map can show a recent rover-reported point and RTK status. GPS source age, physical position and accuracy are unverified until checked against the installed rover sensors.",
        "Link and equipment" to "Radio return path, correction acceptance, VESC telemetry, spray and hydraulic hardware still need vehicle-specific checks.",
        "Release readiness" to "Signed vehicle identity, safety profile, physical stop, failsafe and operator acceptance are not established by this guide or simulated tests.",
    ))
    CapabilitySection("UNAVAILABLE FOR ROVER CONTROL", listOf(
        "Mission execution" to "Missions are available only through bench control on Drive, for supervised tests. Upload, guided mode, arm and start are separate steps. There is no obstacle sensing while the depth camera is unplugged.",
        "Movement and equipment" to "Arm and drive are available only through bench control on Drive, for supervised tests, and are locked by default. Field driving, spray and hydraulic commands are disabled. Bench control has an E-STOP button, but it depends on Wi-Fi and does not replace the R12 E-stop.",
    ))
    Text(
        "For current validation evidence and open work, consult the project handover before a release decision.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun CapabilitySection(title: String, entries: List<Pair<String, String>>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        entries.forEach { (label, detail) ->
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(label, style = MaterialTheme.typography.titleSmall)
                    Text(detail, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
