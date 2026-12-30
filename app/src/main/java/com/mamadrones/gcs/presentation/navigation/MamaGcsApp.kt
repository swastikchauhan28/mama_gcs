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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.hilt.navigation.compose.hiltViewModel
import com.mamadrones.gcs.data.transport.RoverPoint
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
import com.mamadrones.gcs.presentation.mission.MissionPlanUiState
import com.mamadrones.gcs.presentation.mission.MissionPlanAction
import com.mamadrones.gcs.presentation.security.AccessViewModel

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
    missionPlan: MissionPlanUiState = MissionPlanUiState(),
    onMissionAction: (MissionPlanAction) -> Unit = {},
    roverZenohModel: RoverZenohTelemetryViewModel? = null,
    ntripCasterModel: NtripCasterMonitorViewModel? = null,
    onBasemapSelected: (BasemapStyle) -> Unit = {},
) {
    // Activity ownership shares one operator-started receive session across app pages.
    val appContext = LocalContext.current.applicationContext
    val sharedZenohModel = roverZenohModel ?: remember(appContext) { RoverZenohTelemetryViewModel(appContext) }
    val zenohState by sharedZenohModel.state.collectAsStateWithLifecycle()
    val benchState by sharedZenohModel.benchState.collectAsStateWithLifecycle()
    RoverLinkKeepAwake(zenohState.sessionOpen)
    val logState by sharedZenohModel.logState.collectAsStateWithLifecycle()
    val t12Model = remember(appContext) { T12BluetoothReceiveViewModel(appContext) }
    DisposableEffect(t12Model) { onDispose { t12Model.disconnect() } }
    val t12State by t12Model.state.collectAsStateWithLifecycle()
    // The stop buttons are on every page, so changing page keeps control. Leaving the app does not.
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, sharedZenohModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) sharedZenohModel.benchActions.leave()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer); sharedZenohModel.benchActions.leave() }
    }
    val planPoints = remember(missionPlan.draft) {
        missionPlan.draft.waypoints.map { RoverPoint(it.latitude, it.longitude) }
    }
    val navController = rememberNavController()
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
    StationShell(route, navigate, zenohState = zenohState, t12State = t12State,
        bench = benchState, benchActions = sharedZenohModel.benchActions) {
                    NavHost(navController, startDestination = AppDestination.DASHBOARD.route, modifier = Modifier.fillMaxSize()) {
                        composable("guide") { OperatorGuideScreen(benchState, sharedZenohModel.benchActions,
                            zenohState.sessionOpen, missionPlan.draft.name, planPoints, navigate) }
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
                            onZenohDetails = { navigate("rover-zenoh") },
                            bench = benchState, benchActions = sharedZenohModel.benchActions) }
                        composable("mission") { MissionScreen(vehicle, missionPlan, onMissionAction) }
                        composable("more") { MoreScreen(zenohState, onNavigate = navigate, t12State = t12State) }
                        composable("vehicle-sensors") { VehicleSensorsScreen(zenohState) }
                        composable("vehicle-calibration") {
                            val calibration by sharedZenohModel.calibrationState.collectAsStateWithLifecycle()
                            val check by sharedZenohModel.headingCheck.collectAsStateWithLifecycle()
                            VehicleCalibrationScreen(zenohState, calibration, check, sharedZenohModel.calibrationActions)
                        }
                        composable("vehicle-remote") { VehicleRemoteScreen(zenohState) }
                        composable("vehicle-safety") { VehicleSafetyScreen(zenohState, onDrive = { navigate("control") }) }
                        composable("message-inspector") { MessageInspectorScreen(logState, zenohState.sessionOpen,
                            onConnect = { navigate("rover-zenoh") }) }
                        composable("live-charts") { LiveChartsScreen(logState, zenohState.sessionOpen,
                            onConnect = { navigate("rover-zenoh") }) }
                        composable("link-quality") { LinkQualityScreen(zenohState, logState,
                            onConnect = { navigate("rover-zenoh") }) }
                        composable("event-log") { EventLogScreen(logState, sharedZenohModel::clearEvents) }
                        composable("capabilities") { CapabilityGuideScreen() }
                        composable("demo") { GuidedDemoScreen() }
                        composable("ntrip-caster") {
                            NtripCasterMonitorScreen(ntripCasterModel ?: hiltViewModel(), rover = sharedZenohModel)
                        }
                        composable("rover-zenoh") { RoverZenohTelemetryScreen(sharedZenohModel,
                            t12Busy = t12State.connecting || t12State.connected) }
                        composable("t12-bluetooth") { T12BluetoothReceiveScreen(t12Model,
                            secureTcpBusy = zenohState.opening || zenohState.sessionOpen) }
                        composable("rover-watchdog") { RoverWatchdogStatusScreen() }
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
                        composable("general") { SettingsScreen(settings, onThemeSelected = onThemeSelected) }
                        composable("health") { RobotHealthScreen(zenohState) }
                        composable("map-settings") {
                            MapSettingsScreen(settings, onBasemapSelected, draft = missionPlan.draft,
                                onViewSavedArea = { navigate("map/saved/$it") }) { navigate("map") }
                        }
                    }
    }
    }
}
