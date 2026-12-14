package com.mamadrones.gcs.presentation.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.mamadrones.gcs.core.health.*
import com.mamadrones.gcs.domain.model.VehicleState
import com.mamadrones.gcs.presentation.components.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RobotHealthScreen(snapshot: RobotHealthSnapshot, vehicle: VehicleState, modifier: Modifier = Modifier) {
    var details by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text("Robot health", style = MaterialTheme.typography.titleLarge)
                Text(if (snapshot.live) "Receiving · phone-connected monitoring" else "Offline / waiting · health unknown",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = { details = !details }) { Text(if (details) "Overview" else "Detailed evidence") }
        }
        if (details) {
            HealthScreen(vehicle, Modifier.weight(1f))
        } else {
            BoxWithConstraints(Modifier.weight(1f)) {
                val wide = maxWidth >= 680.dp && LocalDensity.current.fontScale <= 1.3f
                if (wide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        HealthReadings(snapshot, Modifier.weight(1.4f))
                        HealthTimeline(snapshot, Modifier.weight(1f))
                    }
                } else {
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ReadingsContent(snapshot)
                        TimelineContent(snapshot)
                    }
                }
            }
            Text("Session only · resets on a new link or app restart. Unavailable readings are not a health verdict.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HealthReadings(snapshot: RobotHealthSnapshot, modifier: Modifier) {
    Column(modifier.fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
