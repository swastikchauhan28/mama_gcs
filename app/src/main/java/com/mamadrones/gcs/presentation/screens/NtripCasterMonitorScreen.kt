package com.mamadrones.gcs.presentation.screens

import android.text.format.DateFormat
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mamadrones.gcs.data.rtk.RoverCorrectionLink
import com.mamadrones.gcs.data.rtk.RtcmSignalGroup
import com.mamadrones.gcs.data.transport.RoverLoginVault
import com.mamadrones.gcs.presentation.components.RoverTokenEntry
import com.mamadrones.gcs.presentation.components.SavedDetailRow
import com.mamadrones.gcs.presentation.components.ScreenBody
import com.mamadrones.gcs.presentation.components.ScreenHeader
import java.util.Date

/** Caster reception. Position and corrections move only when the operator ticks the box. */
@Composable
fun NtripCasterMonitorScreen(model: NtripCasterMonitorViewModel, rover: RoverCorrectionLink? = null) {
    val state by model.state.collectAsStateWithLifecycle()
    var rawUrl by remember { mutableStateOf("") }
    var allowHttp by remember { mutableStateOf(false) }
    var compatibleRequest by remember { mutableStateOf(false) }
    var toRover by remember { mutableStateOf(false) }
    var roverToken by remember { mutableStateOf("") }
    val saved by RoverLoginVault.saved.collectAsStateWithLifecycle()
    var typingUrl by remember { mutableStateOf(false) }
    var typingToken by remember { mutableStateOf(false) }
    var formMessage by remember { mutableStateOf<String?>(null) }
    val active = state.connecting || state.connected

    ScreenBody {
        ScreenHeader("NTRIP caster", "Receive RTK corrections and pass them to the rover")
        Text("Receive RTCM from your caster. To send it to the rover, connect the rover first and tick the box below.",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (saved.caster && !typingUrl) SavedDetailRow("The NTRIP address is saved on this phone.",
                    "caster-url", !active) { typingUrl = true; formMessage = null }
                else OutlinedTextField(rawUrl, { if (!active && it.length <= 512) { rawUrl = it; formMessage = null } },
                    label = { Text("NTRIP URL") },
                    placeholder = { Text("http://user:password@host:port/MOUNT") },
                    supportingText = { Text("Saved on this phone, encrypted, once the caster accepts it. Escape @ in a password as %40.") },
                    enabled = !active, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth().testTag("caster-url"))
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(allowHttp, { allowHttp = it }, enabled = !active,
                        modifier = Modifier.testTag("caster-http-opt-in"))
                    Text("Allow unencrypted HTTP for this session")
                }
                Text("HTTP exposes the caster password and any future GGA position to the network.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(compatibleRequest, { compatibleRequest = it }, enabled = !active,
                        modifier = Modifier.testTag("caster-compatible-request"))
                    Text("Use compatibility request profile")
                }
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(toRover, { toRover = it }, enabled = !active && rover != null,
                        modifier = Modifier.testTag("caster-to-rover"))
                    Text("Send the rover's position to the caster, and its corrections to the rover")
                }
                if (toRover) RoverTokenEntry(roverToken, { roverToken = it }, saved.token, typingToken,
                    { typingToken = true }, "caster-rover-token", enabled = !active)
                Text("NEAR and other VRS mountpoints send no corrections without the position.",
                    style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { formMessage = model.checkFormat(rawUrl, allowHttp) },
                        enabled = !active, modifier = Modifier.testTag("caster-check-format")) {
                        Text("Check format only")
                    }
                    Button(onClick = {
                        val result = model.start(rawUrl, allowHttp, compatibleRequest,
                            rover.takeIf { toRover }, roverToken)
                        formMessage = result
                        if (result == null) { rawUrl = ""; roverToken = ""; typingUrl = false; typingToken = false }
                    }, enabled = !active, modifier = Modifier.testTag("caster-connect")) {
                        Text("Connect")
                    }
                    OutlinedButton(onClick = model::stop, enabled = active,
                        modifier = Modifier.testTag("caster-stop")) { Text("Stop") }
                }
                formMessage?.let { Text(it, modifier = Modifier.testTag("caster-format-result")) }
            }
        }
        Text(state.message, style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.testTag("caster-status"))
        OutlinedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Correction stream", style = MaterialTheme.typography.titleMedium)
                Text("Caster input: ${if (state.connected) state.stream.casterBitsPerSecond else 0} bps · ${state.stream.casterBytesTotal} bytes total",
                    modifier = Modifier.testTag("caster-bytes"))
                Text("Validated RTCM: ${state.stream.validatedFrames} · Rejected frames: ${state.rejectedFrames}",
                    modifier = Modifier.testTag("caster-frames"))
                Text(if (!state.toRover) "Rover delivery: off"
                    else "Position sent to caster: ${state.positionSent} · Frames sent to rover: ${state.sentToRover}" +
                        " · held back: ${state.heldBack}",
                    modifier = Modifier.testTag("caster-delivery"))
                state.roverRefusal?.let {
                    Text("The rover refused corrections: $it", color = MaterialTheme.colorScheme.error)
                }
                Text("Sent is not received. Check the rover's RTK value on the telemetry screen.",
                    style = MaterialTheme.typography.bodySmall)
                val first = state.stream.firstCasterByteDelayMillis
                Text("First caster byte: ${first?.let { "${it} ms after acceptance" } ?: "not observed"}",
                    modifier = Modifier.testTag("caster-first-byte"))
                Text("Stream end: ${state.stream.endedAfterConnectMillis?.let { "${it} ms after acceptance" }
                    ?: if (state.stream.sessionEnded) "before acceptance" else "not ended"}")
                val observed = RtcmSignalGroup.entries.filter(state.stream::observed).map { it.label }
                Text("RTCM groups: ${observed.joinToString().ifEmpty { "none observed" }}")
                val types = state.stream.typeCounts.entries.sortedByDescending { it.value }.take(12)
                Text("Message types: ${types.joinToString { "${it.key} (${it.value})" }.ifEmpty { "none" }}")
                Text("Rates average recent caster data. Bytes and validated messages do not prove rover delivery or RTK fix.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        OutlinedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Session events", style = MaterialTheme.typography.titleSmall)
                if (state.events.isEmpty()) Text("No session yet.")
                state.events.asReversed().forEach { entry ->
                    Text("${DateFormat.format("HH:mm:ss", Date(entry.epochMillis))}  ${entry.label}",
                        style = MaterialTheme.typography.bodySmall)
                }
                Text("Only fixed events and counts are held in memory; no URL, password, GGA or RTCM bytes are logged.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
