package com.mamadrones.gcs.presentation.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.mamadrones.gcs.core.health.*
import com.mamadrones.gcs.domain.model.VehicleState
import com.mamadrones.gcs.presentation.components.*
import com.mamadrones.gcs.presentation.dashboard.HealthHistoryUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun RobotHealthScreen(snapshot: RobotHealthSnapshot, vehicle: VehicleState, modifier: Modifier = Modifier,
    history: HealthHistoryUiState = HealthHistoryUiState(loading = false), onClearHistory: () -> Unit = {},
    zenohState: RoverZenohUiState? = null) {
    var pane by rememberSaveable { mutableIntStateOf(0) }
    Column(modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text("Robot health", style = MaterialTheme.typography.titleLarge)
                Text(if (snapshot.live) "Receiving · phone-connected monitoring" else "Offline / waiting · health unknown",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                TextButton(onClick = { pane = if (pane == 1) 0 else 1 }) {
                    Text(if (pane == 1) "Overview" else "Detailed evidence")
                }
                TextButton(onClick = { pane = if (pane == 2) 0 else 2 }) {
                    Text(if (pane == 2) "Overview" else "History")
                }
            }
        }
        if (pane == 1) {
            if (zenohState != null) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RoverZenohObservationPanel(zenohState, Modifier.fillMaxWidth(), components = true)
                    Text("Additional receiver and battery evidence is unavailable from the current Zenoh feed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else HealthScreen(vehicle, Modifier.weight(1f))
        } else if (pane == 2) {
            HealthHistoryPanel(history, onClearHistory, Modifier.weight(1f))
        } else {
            BoxWithConstraints(Modifier.weight(1f)) {
                val wide = maxWidth >= 680.dp && LocalDensity.current.fontScale <= 1.3f
                if (wide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        HealthReadings(snapshot, zenohState, Modifier.weight(1.4f))
                        HealthTimeline(snapshot, Modifier.weight(1f))
                    }
                } else {
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (zenohState != null) RoverZenohObservationPanel(zenohState,
                            Modifier.fillMaxWidth(), components = true)
                        ReadingsContent(snapshot)
                        TimelineContent(snapshot)
                    }
                }
            }
            Text("Live timeline resets on a new link or app restart. Saved history is under History. Unavailable readings are not a health verdict.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HealthHistoryPanel(history: HealthHistoryUiState, onClearHistory: () -> Unit, modifier: Modifier) {
    val context = LocalContext.current.applicationContext
    val timeFormat = remember { SimpleDateFormat("dd MMM yyyy · HH:mm:ss z", Locale.getDefault()) }
    val scope = rememberCoroutineScope()
    var confirmClear by remember { mutableStateOf(false) }
    var confirmExport by remember { mutableStateOf(false) }
    var exportRows by remember { mutableStateOf<List<StoredHealthEvent>>(emptyList()) }
    var message by remember { mutableStateOf<String?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch {
            try {
                val csv = HealthHistoryCsv.encode(exportRows)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(csv.toByteArray(Charsets.UTF_8)) }
                        ?: error("Document provider did not open the file.")
                }
                message = "History exported. Protect the selected file."
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                message = "Could not export history. Check the selected file before using it."
            } finally { exportRows = emptyList() }
        } else exportRows = emptyList()
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Saved incident history", style = MaterialTheme.typography.titleMedium)
        Text("Phone-local · last 30 days · up to 2,000 events. Gaps mean the app was not observing the rover.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { confirmExport = true }, enabled = history.events.isNotEmpty()) { Text("Export CSV") }
            TextButton(onClick = { confirmClear = true }, enabled = history.events.isNotEmpty() || history.error != null) {
                Text("Clear history")
            }
        }
        history.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        if (history.loading) Text("Loading history…")
        else if (history.error != null && history.events.isEmpty()) Text("Saved incidents cannot be displayed")
        else if (history.events.isEmpty()) Text("No saved incidents on this phone")
        else LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(history.events.asReversed()) { event ->
                Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.fillMaxWidth().padding(10.dp)) {
                        Text("${event.kind.label} · ${event.status.label}", style = MaterialTheme.typography.bodyMedium)
                        Text("${timeFormat.format(Date(event.lastAt))} · ${event.count} observation${if (event.count == 1) "" else "s"}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
    if (confirmClear) AlertDialog(onDismissRequest = { confirmClear = false },
        title = { Text("Clear saved health history?") },
        text = { Text("This permanently removes the phone-local incident record. Current live readings remain available.") },
        confirmButton = { TextButton(onClick = { confirmClear = false; onClearHistory() }) { Text("Clear history") } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } })
    if (confirmExport) AlertDialog(onDismissRequest = { confirmExport = false },
        title = { Text("Export health history?") },
        text = { Text("The CSV contains timestamps and fixed health states. The selected document provider may sync or share it outside this app's encryption.") },
        confirmButton = { TextButton(onClick = {
            confirmExport = false
            exportRows = history.events.toList()
            try { launcher.launch("mama-rover-health-history.csv") }
            catch (error: RuntimeException) { exportRows = emptyList(); message = "Could not open the file picker." }
        }) { Text("Choose destination") } },
        dismissButton = { TextButton(onClick = { confirmExport = false }) { Text("Cancel") } })
}

@Composable
private fun HealthReadings(snapshot: RobotHealthSnapshot, zenohState: RoverZenohUiState?, modifier: Modifier) {
    Column(modifier.fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (zenohState != null) RoverZenohObservationPanel(zenohState,
            Modifier.fillMaxWidth(), components = true)
        ReadingsContent(snapshot)
    }
}

@Composable
private fun ReadingsContent(snapshot: RobotHealthSnapshot) {
    snapshot.readings.forEach { reading ->
        OutlinedCard(Modifier.fillMaxWidth().testTag("health-${reading.title}")) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(reading.title, style = MaterialTheme.typography.titleMedium)
                val label = when (reading.age) {
                    ReadingAge.FRESH -> if (reading.issue) "Reported issue" else "Fresh reading"
                    ReadingAge.STALE -> "Stale · last received values"
                    ReadingAge.UNAVAILABLE -> "Unavailable"
                }
                Text(label, color = if (reading.issue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge)
                reading.rows.forEach { (label, value) ->
                    TelemetryRow(label, if (reading.age == ReadingAge.UNAVAILABLE) "Unavailable" else value)
                }
                Text("${reading.source} · ${reading.ageSeconds?.let { "${it}s ago" } ?: "no sample"}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    Text("Motor/controller temperatures and app crash history are unavailable in this view.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun HealthTimeline(snapshot: RobotHealthSnapshot, modifier: Modifier) {
    Column(modifier.fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TimelineContent(snapshot)
    }
}

@Composable
private fun TimelineContent(snapshot: RobotHealthSnapshot) {
    val format = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    Text("Session timeline", style = MaterialTheme.typography.titleMedium)
    Text("Observed changes · latest first · local time", style = MaterialTheme.typography.bodySmall)
    if (snapshot.events.isEmpty()) Text("Waiting for rover telemetry", style = MaterialTheme.typography.bodyMedium)
    snapshot.events.forEach { event ->
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium) {
            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(format.format(Date(event.lastAt)) + if (event.count > 1) " · ${event.count} occurrences since ${format.format(Date(event.firstAt))}" else "",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(event.title, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    Text("${snapshot.events.size}/60 events · ${snapshot.dropped} older events removed",
        style = MaterialTheme.typography.bodySmall)
}
