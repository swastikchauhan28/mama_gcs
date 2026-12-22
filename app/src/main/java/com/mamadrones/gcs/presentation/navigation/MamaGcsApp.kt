package com.mamadrones.gcs.presentation.navigation

import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.*
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.hilt.navigation.compose.hiltViewModel
import com.mamadrones.gcs.domain.model.ThemeMode
import com.mamadrones.gcs.domain.model.BasemapStyle
import com.mamadrones.gcs.presentation.map.LocalBasemapStyle
import com.mamadrones.gcs.presentation.map.LocalMapSettingsNavigation
import com.mamadrones.gcs.presentation.map.OfflineFieldMaps
import com.mamadrones.gcs.domain.model.VehicleConnectionState
import com.mamadrones.gcs.domain.model.VehicleState
import com.mamadrones.gcs.presentation.components.*
import com.mamadrones.gcs.presentation.screens.*
import com.mamadrones.gcs.presentation.settings.SettingsUiState
import com.mamadrones.gcs.presentation.settings.ConnectionUiState
import com.mamadrones.gcs.presentation.mission.MissionPlanUiState
import com.mamadrones.gcs.presentation.mission.MissionPlanAction
import com.mamadrones.gcs.presentation.screens.VescDiscoveryUiState
import com.mamadrones.gcs.presentation.security.AccessViewModel
import com.mamadrones.gcs.data.transport.bluetooth.BleReceiveSelection
import com.mamadrones.gcs.data.transport.bluetooth.ClassicBluetoothPeer

enum class AppDestination(val route: String, val label: String, val icon: ConsoleIcon) {
    DASHBOARD("dashboard", "Operate", ConsoleIcon.DASHBOARD), MAP("map", "Map", ConsoleIcon.MAP),
    CONTROL("control", "Drive", ConsoleIcon.CONTROL), MISSION("mission", "Plan", ConsoleIcon.MISSION),
    MORE("more", "Systems", ConsoleIcon.MORE)
}

@Composable
fun MamaGcsApp(
    vehicle: VehicleState,
    settings: SettingsUiState,
    onThemeSelected: (ThemeMode) -> Unit,
    connection: ConnectionUiState = ConnectionUiState(),
    onRemoteHostChanged: (String) -> Unit = {},
    onRemotePortChanged: (String) -> Unit = {},
    onLocalPortChanged: (String) -> Unit = {},
    onSaveEndpoint: () -> Unit = {},
    onOpenSocket: () -> Unit = {},
    onCloseSocket: () -> Unit = {},
    onClearEndpoint: () -> Unit = {},
    missionPlan: MissionPlanUiState = MissionPlanUiState(),
    onMissionAction: (MissionPlanAction) -> Unit = {},
    vescDiscovery: VescDiscoveryUiState = VescDiscoveryUiState(),
    onVescScan: () -> Unit = {},
    onVescStopScan: () -> Unit = {},
    onVescPermissionDenied: () -> Unit = {},
    onBleConnectGatt: (String, String) -> Unit = { _, _ -> },
    onBleStartMavlinkReceive: (BleReceiveSelection) -> Unit = {},
    onBleDisconnect: () -> Unit = {},
    onBleStartStabilityTrial: () -> Unit = {},
    onBleStopStabilityTrial: () -> Unit = {},
    onBleResetStabilityTrial: () -> Unit = {},
    classicBluetooth: ClassicBluetoothUiState = ClassicBluetoothUiState(),
    tcpTelemetryViewModel: TcpTelemetryViewModel? = null,
    roverZenohModel: RoverZenohTelemetryViewModel? = null,
    ntripCasterModel: NtripCasterMonitorViewModel? = null,
    onClassicRefresh: () -> Unit = {},
    onClassicPermissionDenied: () -> Unit = {},
    onClassicConnect: (ClassicBluetoothPeer) -> Unit = {},
    onClassicDisconnect: () -> Unit = {},
    onClassicNtripStart: (String, Boolean, Boolean, Boolean) -> String? = { _, _, _, _ -> "NTRIP is unavailable." },
    onClassicNtripStop: () -> Unit = {},
    onBasemapSelected: (BasemapStyle) -> Unit = {},
    robotHealth: com.mamadrones.gcs.core.health.RobotHealthSnapshot = com.mamadrones.gcs.core.health.RobotHealthSnapshot(),
    healthHistory: com.mamadrones.gcs.presentation.dashboard.HealthHistoryUiState =
        com.mamadrones.gcs.presentation.dashboard.HealthHistoryUiState(loading = false),
    onClearHealthHistory: () -> Unit = {},
) {
    // Activity ownership shares one operator-started receive session across app pages.
    val appContext = LocalContext.current.applicationContext
    val sharedZenohModel = roverZenohModel ?: remember(appContext) { RoverZenohTelemetryViewModel(appContext) }
    val zenohState by sharedZenohModel.state.collectAsStateWithLifecycle()
    val t12Model = remember(appContext) { T12BluetoothReceiveViewModel(appContext) }
    DisposableEffect(t12Model) { onDispose { t12Model.disconnect() } }
    val t12State by t12Model.state.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    var showVehicles by remember { mutableStateOf(false) }
    val entry by navController.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: AppDestination.DASHBOARD.route
    val navigate: (String) -> Unit = { destination ->
        navController.navigate(destination) {
            popUpTo(AppDestination.DASHBOARD.route)
            launchSingleTop = true
        }
    }
    CompositionLocalProvider(
        LocalBasemapStyle provides settings.preferences.basemap,
        LocalMapSettingsNavigation provides { navigate("map-settings") },
    ) {
    // The warning entry is still the Diagnostics workspace; only its initial presentation differs.
    StationShell(vehicle, if (route == "diagnostics/warnings") "diagnostics" else route,
        navigate, onVehicleDetails = { showVehicles = true }, zenohState = zenohState, t12State = t12State) {
                    NavHost(navController, startDestination = AppDestination.DASHBOARD.route, modifier = Modifier.fillMaxSize()) {
                        composable("dashboard") { DashboardScreen(vehicle, navigate, zenohState = zenohState) }
                        composable("map") { MapScreen(vehicle, onNavigate = navigate,
                            zenohState = zenohState) }
                        composable("map/browse") {
                            val context = LocalContext.current
                            val savedMaps by OfflineFieldMaps.state.collectAsState()
                            LaunchedEffect(context) { OfflineFieldMaps.refresh(context) }
                            MapAreaBrowserScreen(missionPlan, savedMaps,
                                onBack = { navController.popBackStack() },
                                onViewCurrentPlan = { navController.navigate("map/plan/current") },
                                onViewLibraryRoute = { id ->
                                    navController.navigate("map/plan/library/${Uri.encode(id)}")
                                },
                                onViewSavedPack = { id -> navController.navigate("map/saved/$id") },
                                onRefreshSavedPacks = { OfflineFieldMaps.refresh(context) },
                                onMapSettings = { navigate("map-settings") })
                        }
                        composable("map/plan/current") {
                            RouteAreaPreviewScreen(missionPlan.draft, "Current working plan",
                                onBack = { navController.popBackStack() })
                        }
                        composable("map/plan/library/{id}",
                            arguments = listOf(navArgument("id") { type = NavType.StringType })) { destination ->
                            val selected = missionPlan.library.firstOrNull {
                                it.id == destination.arguments?.getString("id")
                            }
                            RouteAreaPreviewScreen(selected?.draft, selected?.draft?.name ?: "Saved route",
                                onBack = { navController.popBackStack() })
                        }
                        composable("map/saved/{packId}", arguments = listOf(navArgument("packId") { type = NavType.LongType })) { destination ->
                            SavedPackMapScreen(vehicle, destination.arguments?.getLong("packId") ?: -1L,
                                onBackToMaps = { navController.popBackStack() },
                                workingDraft = missionPlan.draft)
                        }
                        composable("control") { ControlScreen(vehicle, zenohState = zenohState,
                            onZenohDetails = { navigate("rover-zenoh") }) }
                        composable("mission") { MissionScreen(vehicle, missionPlan, onMissionAction) }
                        composable("more") { MoreScreen(zenohState, onNavigate = navigate, t12State = t12State) }
                        composable("capabilities") { CapabilityGuideScreen() }
                        composable("demo") { GuidedDemoScreen() }
                        composable("telemetry") { TelemetryScreen(vehicle) }
                        composable("rc-pwm") { RcPwmScreen(vehicle) }
                        composable("message-inspector") { MavlinkInspectorScreen(vehicle.mavlinkDiagnostics) }
                        composable("health") { RobotHealthScreen(robotHealth, vehicle,
                            history = healthHistory, onClearHistory = onClearHealthHistory,
                            zenohState = zenohState) }
                        composable("parameter-review") { ParameterReviewRoute(hiltViewModel()) }
                        composable("autopilot-info") { AutopilotVersionScreen(vehicle) }
                        composable("motors") { MotorScreen(vehicle) }
                        composable("vesc-discovery") {
                            val stabilityReportModel: BleStabilityReportViewModel = hiltViewModel()
                            val profileReportModel: BleProfileReportViewModel = hiltViewModel()
                            VescBluetoothDiscoveryScreen(
                                state = vescDiscovery,
                                onStartScan = onVescScan,
                                onStopScan = onVescStopScan,
                                onPermissionDenied = onVescPermissionDenied,
                                onConnectGatt = onBleConnectGatt,
                                onStartMavlinkReceive = onBleStartMavlinkReceive,
                                onDisconnectGatt = onBleDisconnect,
                                onStartStabilityTrial = onBleStartStabilityTrial,
                                onStopStabilityTrial = onBleStopStabilityTrial,
                                onResetStabilityTrial = onBleResetStabilityTrial,
                                udpLinkOpen = connection.session.endpoint != null || classicBluetooth.link.active,
                                vehicleConnection = vehicle.connectionStatus,
                                diagnostics = vehicle.mavlinkDiagnostics,
                                reportControls = { BleStabilityReportControls(vescDiscovery, stabilityReportModel) },
                                profileControls = { BleProfileReportControls(vescDiscovery,
                                    connection.session.endpoint != null || classicBluetooth.link.active, profileReportModel) },
                                lastHeartbeatAtEpochMillis = vehicle.lastHeartbeatAtEpochMillis,
                            )
                        }
                        composable("classic-bluetooth") {
                            val classicEvidenceModel: ClassicLinkEvidenceViewModel = hiltViewModel()
                            val classicOtherLinkOpen = connection.session.endpoint != null || vescDiscovery.gattConnecting ||
                                vescDiscovery.gattConnected || vescDiscovery.closing
                            ClassicBluetoothScreen(
                                state = classicBluetooth,
                                onRefresh = onClassicRefresh,
                                onPermissionDenied = onClassicPermissionDenied,
                                onConnect = onClassicConnect,
                                onDisconnect = onClassicDisconnect,
                                otherLinkOpen = classicOtherLinkOpen,
                                vehicle = vehicle,
                                onNtripStart = onClassicNtripStart,
                                onNtripStop = onClassicNtripStop,
                                evidenceControls = {
                                    ClassicLinkEvidenceControls(
                                        linkActive = classicBluetooth.link.active,
                                        competingLink = classicOtherLinkOpen,
                                        connection = classicBluetooth.link.connection,
                                        vehicle = vehicle,
                                        model = classicEvidenceModel,
                                    )
                                },
                            )
                        }
                        composable("tcp") {
                            tcpTelemetryViewModel?.let { TcpTelemetryScreen(vehicle, it) }
                                ?: Text("TCP telemetry is unavailable in this preview.")
                        }
                        composable("ntrip-caster") {
                            NtripCasterMonitorScreen(ntripCasterModel ?: hiltViewModel())
                        }
                        composable("rover-zenoh") { RoverZenohTelemetryScreen(sharedZenohModel,
                            t12Busy = t12State.connecting || t12State.connected) }
                        composable("t12-bluetooth") { T12BluetoothReceiveScreen(t12Model,
                            secureTcpBusy = zenohState.opening || zenohState.sessionOpen) }
                        composable("rover-watchdog") { RoverWatchdogStatusScreen() }
                        composable("spray") { SprayScreen(vehicle) }
                        composable("hydraulic") { HydraulicScreen(vehicle) }
                        listOf("diagnostics", "diagnostics/warnings").forEach { diagnosticsRoute ->
                        composable(diagnosticsRoute) {
                            val reportViewModel: TelemetryReportViewModel = hiltViewModel()
                            val tcpState = tcpTelemetryViewModel?.state?.collectAsStateWithLifecycle()?.value
                            DiagnosticsScreen(vehicle, connection = connection,
                                tcpStatus = tcpState?.connection?.status,
                                tcpTransitions = tcpState?.socketTransitions.orEmpty(),
                                focusWarnings = diagnosticsRoute == "diagnostics/warnings",
                                reportControls = { TelemetryReportControls(vehicle, reportViewModel,
                                    tcpState?.socketTransitions.orEmpty()) })
                        }
                        }
                        composable("admin") {
                            val accessViewModel: AccessViewModel = hiltViewModel()
                            val access = accessViewModel.state.collectAsStateWithLifecycle().value
                            AdminScreen(
                                access = access,
                                onInitializeAdmin = accessViewModel::initializeAdministrator,
                                onSignIn = accessViewModel::signIn,
                                onSignOut = accessViewModel::signOut,
                                onChangePassword = accessViewModel::changePassword,
                                onCreateAccount = accessViewModel::createAccount,
                                onAccountEnabled = accessViewModel::setAccountEnabled,
                                onClearMessage = accessViewModel::clearMessage,
                            )
                        }
                        listOf("settings", "general").forEach { settingsRoute -> composable(settingsRoute) {
                            SettingsScreen(
                                section = if (settingsRoute == "general") SettingsSection.GENERAL else SettingsSection.LINK,
                                state = settings, connection = connection,
                                onThemeSelected = onThemeSelected,
                                onRemoteHostChanged = onRemoteHostChanged, onRemotePortChanged = onRemotePortChanged,
                                onLocalPortChanged = onLocalPortChanged, onSaveEndpoint = onSaveEndpoint,
                                onOpenSocket = onOpenSocket, onCloseSocket = onCloseSocket,
                                onClearEndpoint = onClearEndpoint,
                                bleLinkOpen = vescDiscovery.gattConnecting || vescDiscovery.gattConnected || vescDiscovery.closing || classicBluetooth.link.active,
                            )
                        } }
                        composable("map-settings") {
                            MapSettingsScreen(settings, onBasemapSelected, draft = missionPlan.draft,
                                onViewSavedArea = { navigate("map/saved/$it") }) { navigate("map") }
                        }
                    }
    }
    }
    if (showVehicles) {
        AlertDialog(
            onDismissRequest = { showVehicles = false }, title = { Text("Vehicle selection") },
            text = {
                Text("Zenoh monitoring is ${if (zenohState.sessionOpen) "open" else "off"}. " +
                    "A received report does not verify rover identity or control safety. Operate, Map, Drive and Robot Health show recent Zenoh observations. GPS source age and battery remain unavailable.")
            },
            confirmButton = { TextButton(onClick = { showVehicles = false; navigate("rover-zenoh") }) { Text("Zenoh telemetry") } },
            dismissButton = { TextButton(onClick = { showVehicles = false }) { Text("Close") } },
        )
    }
}
