package com.mamadrones.gcs.presentation.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mamadrones.gcs.data.transport.*
import com.mamadrones.gcs.presentation.components.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val CHART_WINDOW_MS = 60_000L

/** When the page is live the window ends now; afterwards it stays at the last message. */
private fun chartEnd(log: RoverLogSnapshot, live: Boolean, nowMs: Long) =
    if (live) nowMs else log.samples.lastOrNull()?.atMs ?: nowMs

private fun series(log: RoverLogSnapshot, path: String) =
    log.samples.mapNotNull { sample -> sample.values[path]?.let { ChartPoint(sample.atMs, it) } }

private fun fieldLabel(path: String) = when (path) {
    "vel_mps" -> "Reported motion (not GPS speed)" to "m/s"
    "gps_speed_mps" -> "GPS speed" to "m/s"
    "speed_set_mps" -> "Set speed" to "m/s"
    "gps.rtk" -> "GPS quality (0 none, 3 RTK fixed)" to ""
    "mode" -> "Mode number" to ""
    "seq" -> "Message counter" to ""
    else -> path to ""
}

/** GPS quality keeps its full scale, so that float never looks like the best result. */
private fun chartTop(path: String) = if (path == "gps.rtk") 3.0 else 0.0

@Composable
private fun NoMessages(live: Boolean, onConnect: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (live) "Waiting for the first message" else "Not connected to the rover", style = MaterialTheme.typography.titleMedium)
        Text(if (live) "Messages appear here as soon as the rover sends them." else "Connect to see live rover messages here.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!live) Button(onConnect, Modifier.heightIn(min = 48.dp).testTag("analyze-connect")) { Text("Connect rover") }
    }
}

/** Topics on the left, every field of the newest message on the right. Tap a number to chart it. */
@Composable
fun MessageInspectorScreen(log: RoverLogSnapshot, live: Boolean, onConnect: () -> Unit) {
    val now = rememberZenohDisplayNow(live)
    var topic by rememberSaveable { mutableStateOf<String?>(null) }
    var charted by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = log.topics.firstOrNull { it.topic == topic } ?: log.topics.firstOrNull()
    if (selected == null) { NoMessages(live, onConnect); return }
    BoxWithConstraints(Modifier.fillMaxSize().testTag("message-inspector")) {
        val topics: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                log.topics.forEach { item ->
                    val name = item.topic.substringAfterLast('/')
                    val age = item.lastAtMs?.let { ((now - it).coerceAtLeast(0)) / 1000.0 }
                    Surface(onClick = { topic = item.topic; charted = null }, selected = item.topic == selected.topic,
                        shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth().testTag("topic-$name"),
                        color = if (item.topic == selected.topic) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surfaceContainer) {
                        Column(Modifier.padding(10.dp)) {
                            Text(if (name == "ack") "Command replies" else "Telemetry", style = MaterialTheme.typography.titleSmall)
                            Text(item.topic, style = MaterialTheme.typography.bodySmall)
                            Text("%.1f per second · %s".format(Locale.ROOT, if (live) item.perSecond else 0.0,
                                if (live && age != null) "%.1f s ago".format(Locale.ROOT, age) else "ended"),
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
        val fields: @Composable (Modifier) -> Unit = { modifier ->
            LazyColumn(modifier.testTag("message-fields"), contentPadding = PaddingValues(8.dp)) {
                item {
                    Text("${selected.received} received · ${selected.rejected} rejected · ${selected.lastBytes} bytes",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp).testTag("message-counts"))
                }
                charted?.takeIf { path -> selected.fields.any { it.path == path } }?.let { path ->
                    item {
                        val (label, unit) = fieldLabel(path)
                        TimeChart(label, unit, series(log, path), chartEnd(log, live, now),
                            Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("field-chart"), CHART_WINDOW_MS, top = chartTop(path))
                    }
                }
                items(selected.fields, key = { it.path }) { field ->
                    val chartable = log.samples.lastOrNull()?.values?.containsKey(field.path) == true
                    Column(Modifier.fillMaxWidth().then(if (chartable) Modifier.clickable(
                        onClickLabel = "Show chart") { charted = if (charted == field.path) null else field.path } else Modifier)
                        .testTag("field-${field.path}")) {
                        Row(Modifier.fillMaxWidth().heightIn(min = if (chartable) 48.dp else 40.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(field.path, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            Text(field.text, Modifier.weight(1.4f), style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
                            Text(if (!chartable) "" else if (charted == field.path) "Hide" else "Chart",
                                Modifier.widthIn(min = 44.dp), style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
        if (maxWidth >= 520.dp) Row(Modifier.fillMaxSize()) {
            topics(Modifier.width(220.dp)); fields(Modifier.weight(1f).fillMaxHeight())
        } else Column(Modifier.fillMaxSize()) { topics(Modifier.fillMaxWidth()); fields(Modifier.weight(1f).fillMaxWidth()) }
    }
}

@Composable
fun LiveChartsScreen(log: RoverLogSnapshot, live: Boolean, onConnect: () -> Unit) {
    val now = rememberZenohDisplayNow(live)
    if (log.samples.isEmpty()) { NoMessages(live, onConnect); return }
    ScreenBody(Modifier.testTag("live-charts")) {
        ScreenHeader("Live charts", if (live) "Last 60 seconds. Tap a chart to read a value." else "Connection ended. Showing the last 60 seconds received.")
        val end = chartEnd(log, live, now)
        // Chart what helps an operator first; any other number is one tap away in the inspector.
        val paths = listOf("gps_speed_mps", "speed_set_mps", "gps.rtk") + log.samples.last().values.keys
            .filterNot { it in setOf("gps_speed_mps", "speed_set_mps", "gps.rtk", "seq", "mode") }.sorted()
        AdaptiveGrid(paths.filter { path -> log.samples.any { path in it.values } }, minCell = 300, maxColumns = 2) { path, modifier ->
            val (label, unit) = fieldLabel(path)
            TimeChart(label, unit, series(log, path), end, modifier, CHART_WINDOW_MS, top = chartTop(path))
        }
    }
}

@Composable
fun LinkQualityScreen(state: RoverZenohUiState, log: RoverLogSnapshot, onConnect: () -> Unit) {
    val live = state.sessionOpen
    val now = rememberZenohDisplayNow(live)
    if (log.samples.isEmpty()) { NoMessages(live, onConnect); return }
    val rate = if (live) log.topics.firstOrNull { it.topic.endsWith("telemetry") }?.perSecond ?: 0.0 else 0.0
    val recent = log.samples.filter { chartEnd(log, live, now) - it.atMs <= CHART_WINDOW_MS }
    val recentStale = recent.count { (it.gapMs ?: 0) > RoverMessageLog.STALE_MS }
    ScreenBody(Modifier.testTag("link-quality")) {
        ScreenHeader("Link quality", when {
            !live -> "Connection ended. Showing the last connection."
            recentStale == 0 -> "No dropouts in the last 60 seconds."
            else -> "$recentStale dropouts over 1 second in the last 60 seconds."
        })
        AdaptiveGrid(listOf(
            RoverStatus.link(state, now),
            StatusItem("rate", "Messages per second", "%.1f".format(Locale.ROOT, rate), when {
                !live -> StatusTone.NEUTRAL
                rate >= 4 -> StatusTone.GOOD
                rate >= 2 -> StatusTone.CAUTION
                else -> StatusTone.BAD
            }, "The rover sends 5 per second."),
            StatusItem("longest", "Longest gap", "%.1f s".format(Locale.ROOT, log.longestGapMs / 1000.0),
                if (log.longestGapMs > RoverMessageLog.STALE_MS) StatusTone.CAUTION else StatusTone.GOOD, "Since this connection opened."),
            StatusItem("stale", "Dropouts over 1 s", "${log.staleGaps}",
                if (log.staleGaps > 0) StatusTone.CAUTION else StatusTone.GOOD, "Drive locks on each one."),
            StatusItem("skipped", "Skipped messages", log.skipped?.toString() ?: "Not reported",
                if ((log.skipped ?: 0) > 0) StatusTone.CAUTION else StatusTone.NEUTRAL, "From the rover's own message counter."),
            StatusItem("rejected", "Rejected messages", "${state.rejected}",
                if (state.rejected > 0) StatusTone.CAUTION else StatusTone.GOOD, state.rejectReason?.let { "Last reason: $it" }.orEmpty()),
        ), minCell = 190, maxColumns = 3) { item, modifier -> StatusCard(item, modifier) }
        TimeChart("Time between messages", "ms",
            log.samples.mapNotNull { sample -> sample.gapMs?.let { ChartPoint(sample.atMs, it.toDouble()) } },
            chartEnd(log, live, now), Modifier.fillMaxWidth().testTag("gap-chart"), CHART_WINDOW_MS, breakMs = Long.MAX_VALUE,
            limit = RoverMessageLog.STALE_MS.toDouble(), limitLabel = "Line at 1000 ms: Drive locks")
        Notice("If you see dropouts", "Keep the phone and rover close to the Wi-Fi router, keep this app open, and set its battery " +
            "use to Unrestricted in Android settings. Skipped messages at 0 with long gaps means messages arrive late instead of being lost.")
    }
}

@Composable
fun EventLogScreen(log: RoverLogSnapshot, onClear: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var warningsOnly by rememberSaveable { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var saveResult by remember { mutableStateOf<String?>(null) }
    // Frozen when Save is tapped, so the file matches what was on the screen.
    var pending by remember { mutableStateOf<String?>(null) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val content = pending
        pending = null
        if (uri != null && content != null) scope.launch {
            saveResult = try {
                withContext(Dispatchers.IO) {
                    (context.contentResolver.openOutputStream(uri) ?: error("no stream")).bufferedWriter().use { it.write(content) }
                }
                "Event log saved."
            } catch (_: Exception) { "The event log could not be saved. Try another folder." }
        }
    }
    val clock = remember { SimpleDateFormat("HH:mm:ss", Locale.ROOT) }
    val shown = if (warningsOnly) log.events.filter { it.level != RoverEventLevel.INFO } else log.events
    if (confirmClear) AlertDialog({ confirmClear = false }, title = { Text("Clear the event log?") },
        text = { Text("This removes all ${log.events.size} events from this phone. Save them first if you need them.") },
        confirmButton = { TextButton({ onClear(); confirmClear = false }) { Text("Clear log") } },
        dismissButton = { TextButton({ confirmClear = false }) { Text("Cancel") } })
    Column(Modifier.fillMaxSize().padding(start = 12.dp, top = 8.dp, end = 12.dp).testTag("event-log")) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(warningsOnly, { warningsOnly = !warningsOnly }, { Text("Warnings only") },
                Modifier.heightIn(min = 48.dp).testTag("events-warnings"))
            Text(saveResult ?: "Kept until the app closes", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            TextButton({ pending = eventLogText(log.events); saveResult = null; save.launch("rover-events.txt") },
                Modifier.heightIn(min = 48.dp).testTag("events-save"), enabled = log.events.isNotEmpty()) { Text("Save to file") }
            TextButton({ confirmClear = true }, Modifier.heightIn(min = 48.dp).testTag("events-clear"),
                enabled = log.events.isNotEmpty()) { Text("Clear") }
        }
        if (shown.isEmpty()) Text(if (log.events.isEmpty()) "No events yet. Mode changes, arming, stops and faults appear here once the rover is connected."
            else "No warnings.", Modifier.padding(vertical = 24.dp), style = MaterialTheme.typography.bodyMedium)
        LazyColumn(Modifier.weight(1f)) {
            items(shown, key = { it.id }) { event ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(clock.format(Date(event.wallClockMs)), style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ToneMark(when (event.level) {
                        RoverEventLevel.INFO -> StatusTone.NEUTRAL
                        RoverEventLevel.WARNING -> StatusTone.CAUTION
                        RoverEventLevel.ALERT -> StatusTone.BAD
                    })
                    Text(event.text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

/** Oldest first. Events hold no coordinates, account names, addresses or tokens. */
internal fun eventLogText(events: List<RoverEvent>): String {
    val clock = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS Z", Locale.ROOT)
    return events.reversed().joinToString("\n", "Mama GCS rover events, as reported by the rover\n", "\n") {
        "${clock.format(Date(it.wallClockMs))}  ${it.level}  ${it.text}"
    }
}
