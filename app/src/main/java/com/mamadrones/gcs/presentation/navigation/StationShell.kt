package com.mamadrones.gcs.presentation.navigation

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mamadrones.gcs.data.transport.RoverBenchStatus
import com.mamadrones.gcs.presentation.screens.RoverBenchActions
import com.mamadrones.gcs.presentation.screens.RoverSafetyBar
import com.mamadrones.gcs.presentation.screens.RoverZenohStatusChip
import com.mamadrones.gcs.presentation.screens.RoverZenohUiState
import com.mamadrones.gcs.presentation.screens.T12BluetoothUiState
import com.mamadrones.gcs.presentation.screens.RoverStatus
import com.mamadrones.gcs.presentation.screens.currentZenohReport
import com.mamadrones.gcs.presentation.screens.rememberZenohDisplayNow
import com.mamadrones.gcs.presentation.components.ConsoleIcon
import com.mamadrones.gcs.presentation.components.AdaptiveGrid
import com.mamadrones.gcs.presentation.components.MamaIcon
import com.mamadrones.gcs.presentation.components.StatusItem
import com.mamadrones.gcs.presentation.components.StatusTone
import com.mamadrones.gcs.presentation.components.ToneMark
import com.mamadrones.gcs.presentation.components.toneColor

private data class WorkspacePage(val route: String, val title: String)
private data class Workspace(val title: String, val pages: List<WorkspacePage>)
private data class MenuEntry(val route: String, val title: String, val detail: String)

private val workspaces = listOf(
    Workspace("Vehicle configuration", listOf(
        WorkspacePage("more", "Summary"),
        WorkspacePage("vehicle-sensors", "Sensors & parts"),
        WorkspacePage("vehicle-calibration", "Calibration"),
        WorkspacePage("vehicle-remote", "Remote & modes"),
        WorkspacePage("vehicle-safety", "Faults & limits"),
        WorkspacePage("control", "Drive & safety"),
    )),
    Workspace("Analyze tools", listOf(
        WorkspacePage("message-inspector", "Message inspector"),
        WorkspacePage("live-charts", "Live charts"),
        WorkspacePage("link-quality", "Link quality"),
        WorkspacePage("event-log", "Event log"),
        WorkspacePage("health", "Robot health"),
    )),
    Workspace("Connect rover", listOf(
        WorkspacePage("rover-zenoh", "Zenoh telemetry"),
        WorkspacePage("t12-bluetooth", "T12 Bluetooth"),
        WorkspacePage("ntrip-caster", "NTRIP"),
        WorkspacePage("rover-watchdog", "Rover software"),
    )),
    Workspace("Application settings", listOf(
        WorkspacePage("general", "General"), WorkspacePage("map-settings", "Maps"),
        WorkspacePage("admin", "Accounts & audit"),
        WorkspacePage("capabilities", "Capabilities"), WorkspacePage("demo", "Guided demo"),
    )),
)

private val menuEntries = listOf(
    MenuEntry("guide", "5-step guide", "Connect, check, plan, drive"),
    MenuEntry("dashboard", "Operate rover", "Live map and status"),
    MenuEntry("mission", "Plan route", "Routes and field outlines"),
    MenuEntry("control", "Drive & safety", "Bench control and checks"),
    MenuEntry("more", "Vehicle configuration", "Sensors, calibration, limits"),
    MenuEntry("message-inspector", "Analyze tools", "Messages, charts, events"),
    MenuEntry("rover-zenoh", "Connect rover", "Zenoh over Wi-Fi"),
    MenuEntry("t12-bluetooth", "T12 Bluetooth", "Remote serial link"),
    MenuEntry("health", "Robot health", "All reported values"),
    MenuEntry("general", "App settings", "Display and maps"),
    MenuEntry("admin", "Accounts & audit", "Sign-in and roles"),
)

@Composable
private fun StationMenu(onDismiss: () -> Unit, onNavigate: (String) -> Unit) {
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.widthIn(max = 840.dp).padding(12.dp), shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Where to?", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    TextButton(onDismiss, Modifier.heightIn(min = 48.dp).testTag("menu-close")) { Text("Close") }
                }
                AdaptiveGrid(menuEntries, minCell = 145, maxColumns = 5) { entry, modifier ->
                    Surface(onClick = { onNavigate(entry.route) }, modifier = modifier.heightIn(min = 96.dp).testTag("menu-${entry.route}"),
                        shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(entry.title, style = MaterialTheme.typography.titleSmall)
                            Text(entry.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

/** What the rover reports right now, on every page. Tap for the vehicle summary. */
@Composable
private fun RoverStateButton(state: RoverZenohUiState, compact: Boolean, onClick: () -> Unit) {
    val now = rememberZenohDisplayNow(state.sessionOpen)
    val report = currentZenohReport(state, now)
    val items = if (report == null) listOf(StatusItem("none", "", "Vehicle", StatusTone.NEUTRAL)) // The link chip beside it says why.
        // With little room, keep the one reading that says whether the wheels can move.
        else if (compact) listOf(RoverStatus.mode(report).takeIf { it.tone == StatusTone.BAD } ?: RoverStatus.arming(report))
        // Mode 0 is "Disarmed" too. Leave it out only when the motor reading already says the same.
        else listOfNotNull(RoverStatus.mode(report).takeIf { it.value != RoverStatus.arming(report).value },
            RoverStatus.arming(report), RoverStatus.gps(report))
    TextButton(onClick, Modifier.heightIn(min = 48.dp).testTag("vehicle-selector"),
        contentPadding = PaddingValues(horizontal = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items.forEach {
                ToneMark(it.tone)
                Text(it.value, style = MaterialTheme.typography.labelLarge, maxLines = 1,
                    color = if (it.tone == StatusTone.NEUTRAL) MaterialTheme.colorScheme.onSurface else toneColor(it.tone))
            }
        }
    }
}

@Composable
private fun RoverLinkStatusChip(
    zenohState: RoverZenohUiState,
    t12State: T12BluetoothUiState,
    onNavigate: (String) -> Unit,
) {
    if (t12State.connected || t12State.connecting) {
        TextButton(onClick = { onNavigate("t12-bluetooth") }, modifier = Modifier.testTag("connection-shortcut")) {
            Text(if (t12State.connected) "T12 serial open · unverified" else "T12 opening",
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    } else RoverZenohStatusChip(zenohState, { onNavigate("rover-zenoh") },
        tag = "connection-shortcut")
}

/** A map-first shell. Configuration categories never permanently consume the operating map. */
@Composable
fun StationShell(
    route: String,
    onNavigate: (String) -> Unit,
    zenohState: RoverZenohUiState = RoverZenohUiState(),
    t12State: T12BluetoothUiState = T12BluetoothUiState(),
    bench: RoverBenchStatus = RoverBenchStatus(),
    benchActions: RoverBenchActions = RoverBenchActions(),
    content: @Composable () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val selectedTabRequester = remember { BringIntoViewRequester() }
    val current = workspaces.firstOrNull { group -> group.pages.any { it.route == route } }
    val pages = current?.pages.orEmpty()
    val workspace = current?.title ?: when (route) { "mission" -> "Plan route"; "guide" -> "Guide"; else -> "Operate" }
    // MaterialTheme alone does not paint a background or provide a content color.
    // Own both here so transparent pages cannot expose the Android window theme.
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground) {
    BoxWithConstraints(Modifier.fillMaxSize().displayCutoutPadding().imePadding()) {
        val wide = maxWidth >= 720.dp
        val compactState = maxWidth.value / LocalDensity.current.fontScale < 840
        val enlargedWideHeader = wide && LocalDensity.current.fontScale >= 1.8f
        Column(Modifier.fillMaxSize()) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { menuOpen = true }, modifier = Modifier.heightIn(min = 48.dp).testTag("station-menu"),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)) {
                            MamaIcon(ConsoleIcon.DASHBOARD)
                            Text("  Menu", style = MaterialTheme.typography.labelLarge)
                        }
                        // Pages opened from the guide lead back to it; the guide leads back to the map.
                        if (wide) TextButton(onClick = { onNavigate(if (route == "guide") "dashboard" else "guide") },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("exit-workspace")) {
                            Text(when (route) { "guide" -> "‹ Map"; "dashboard" -> "5-step guide"; else -> "‹ Guide" })
                        }
                        Text(workspace, Modifier.weight(1f).padding(horizontal = 4.dp).testTag("workspace-title"),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = if (wide && !enlargedWideHeader) 1 else Int.MAX_VALUE,
                            overflow = TextOverflow.Ellipsis)
                        if (wide) {
                            // Operate already shows these readings under the map.
                            if (!enlargedWideHeader && route != "dashboard") RoverStateButton(zenohState, compactState) { onNavigate("more") }
                            RoverLinkStatusChip(zenohState, t12State, onNavigate)
                            if (!enlargedWideHeader) OutlinedButton({ onNavigate("control") }, Modifier.heightIn(min = 48.dp)
                                .testTag("safety-shortcut"), contentPadding = PaddingValues(horizontal = 12.dp)) { Text("Drive") }
                        }
                    }
                    if (!wide) Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        RoverStateButton(zenohState, compact = true) { onNavigate("more") }
                        RoverLinkStatusChip(zenohState, t12State, onNavigate)
                    }
                    if (!wide || enlargedWideHeader) TextButton(onClick = { onNavigate("control") },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("safety-shortcut")) { Text("Drive ›") }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
            if (!wide && (route == "dashboard" || route == "guide")) TextButton(
                onClick = { onNavigate(if (route == "guide") "dashboard" else "guide") },
                modifier = Modifier.heightIn(min = 48.dp).testTag("exit-workspace")) {
                Text(if (route == "guide") "‹ Map" else "5-step guide")
            }
            if (!wide && (pages.isNotEmpty() || route == "mission")) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { onNavigate("guide") }, modifier = Modifier.heightIn(min = 48.dp).testTag("exit-workspace")) { Text("‹ Guide") }
                        if (pages.isNotEmpty()) {
                            // Move only when navigation selects another page; manual tab scrolling stays under the user's control.
                            LaunchedEffect(route) { selectedTabRequester.bringIntoView() }
                            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()).testTag("category-strip")) {
                                pages.forEach { page ->
                                    FilterChip(selected = route == page.route, onClick = { onNavigate(page.route) },
                                        label = { Text(page.title) }, modifier = Modifier.padding(end = 6.dp).heightIn(min = 48.dp)
                                            .then(if (route == page.route) Modifier.bringIntoViewRequester(selectedTabRequester) else Modifier)
                                            .testTag("category-${page.route}"))
                                }
                            }
                        } else Text("Upload it in the guide, step 4",
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Row(Modifier.weight(1f).fillMaxWidth()) {
                if (wide && pages.isNotEmpty()) Surface(Modifier.width(184.dp).fillMaxHeight()) {
                    LaunchedEffect(route) { selectedTabRequester.bringIntoView() }
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        pages.forEach { page ->
                            NavigationDrawerItem(selected = route == page.route, onClick = { onNavigate(page.route) },
                                label = { Text(page.title, style = MaterialTheme.typography.bodyMedium) },
                                shape = MaterialTheme.shapes.small, modifier = Modifier
                                    .then(if (route == page.route) Modifier.bringIntoViewRequester(selectedTabRequester) else Modifier)
                                    .testTag("category-${page.route}"))
                        }
                    }
                }
                Box(Modifier.weight(1f).fillMaxHeight()) { content() }
            }
            // Always visible, on every page.
            RoverSafetyBar(bench, benchActions, zenohState.sessionOpen, onEnterToken = { onNavigate("guide") })
        }
    }
    }
    if (menuOpen) StationMenu({ menuOpen = false }) { menuOpen = false; onNavigate(it) }
}
