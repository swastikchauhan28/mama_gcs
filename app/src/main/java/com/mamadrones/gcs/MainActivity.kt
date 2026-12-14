package com.mamadrones.gcs

import android.os.Bundle
import android.os.Build
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.mamadrones.gcs.presentation.dashboard.DashboardViewModel
import com.mamadrones.gcs.presentation.settings.SettingsViewModel
import com.mamadrones.gcs.presentation.settings.ConnectionViewModel
import com.mamadrones.gcs.presentation.navigation.MamaGcsApp
import com.mamadrones.gcs.presentation.mission.MissionPlanViewModel
import com.mamadrones.gcs.presentation.screens.VescBluetoothDiscoveryViewModel
import com.mamadrones.gcs.presentation.screens.ClassicBluetoothViewModel
import com.mamadrones.gcs.presentation.screens.TcpTelemetryViewModel
import com.mamadrones.gcs.presentation.theme.MamaGcsTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val vehicleViewModel: DashboardViewModel by viewModels()
    private val settingsViewModel: SettingsViewModel by viewModels()
    private val connectionViewModel: ConnectionViewModel by viewModels()
    private val missionPlanViewModel: MissionPlanViewModel by viewModels()
    private val vescBluetoothDiscoveryViewModel: VescBluetoothDiscoveryViewModel by viewModels()
    private val classicBluetoothViewModel: ClassicBluetoothViewModel by viewModels()
    private val tcpTelemetryViewModel: TcpTelemetryViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        enterImmersiveMode()
        setContent {
            val vehicle = vehicleViewModel.vehicleState.collectAsStateWithLifecycle().value
            val robotHealth = vehicleViewModel.robotHealth.collectAsStateWithLifecycle().value
            val healthHistory = vehicleViewModel.healthHistory.collectAsStateWithLifecycle().value
            val settings = settingsViewModel.state.collectAsStateWithLifecycle().value
            val connection = connectionViewModel.state.collectAsStateWithLifecycle().value
            val missionPlan = missionPlanViewModel.state.collectAsStateWithLifecycle().value
            val vescDiscovery = vescBluetoothDiscoveryViewModel.state.collectAsStateWithLifecycle().value
            val classicBluetooth = classicBluetoothViewModel.state.collectAsStateWithLifecycle().value
            MamaGcsTheme(settings.preferences.theme) {
                MamaGcsApp(
                    robotHealth = robotHealth,
                    healthHistory = healthHistory,
                    onClearHealthHistory = vehicleViewModel::clearHealthHistory,
                    vehicle = vehicle,
                    settings = settings,
                    onThemeSelected = settingsViewModel::selectTheme,
                    onBasemapSelected = settingsViewModel::selectBasemap,
                    connection = connection,
                    onRemoteHostChanged = connectionViewModel::updateRemoteHost,
                    onRemotePortChanged = connectionViewModel::updateRemotePort,
                    onLocalPortChanged = connectionViewModel::updateLocalPort,
                    onSaveEndpoint = connectionViewModel::saveEndpoint,
                    onOpenSocket = connectionViewModel::openSocket,
                    onCloseSocket = connectionViewModel::closeSocket,
                    onClearEndpoint = connectionViewModel::clearEndpoint,
                    missionPlan = missionPlan,
                    onMissionAction = missionPlanViewModel::dispatch,
                    vescDiscovery = vescDiscovery,
                    onVescScan = vescBluetoothDiscoveryViewModel::startScan,
                    onVescStopScan = vescBluetoothDiscoveryViewModel::stopScan,
                    onVescPermissionDenied = vescBluetoothDiscoveryViewModel::permissionDenied,
                    onBleConnectGatt = vescBluetoothDiscoveryViewModel::connectGatt,
                    onBleStartMavlinkReceive = vescBluetoothDiscoveryViewModel::startMavlinkReceive,
                    onBleDisconnect = vescBluetoothDiscoveryViewModel::disconnectGatt,
                    onBleStartStabilityTrial = vescBluetoothDiscoveryViewModel::startStabilityTrial,
                    onBleStopStabilityTrial = vescBluetoothDiscoveryViewModel::stopStabilityTrial,
                    onBleResetStabilityTrial = vescBluetoothDiscoveryViewModel::resetStabilityTrial,
                    classicBluetooth = classicBluetooth,
                    tcpTelemetryViewModel = tcpTelemetryViewModel,
                    onClassicRefresh = classicBluetoothViewModel::refresh,
                    onClassicPermissionDenied = classicBluetoothViewModel::permissionDenied,
                    onClassicConnect = classicBluetoothViewModel::connect,
                    onClassicDisconnect = classicBluetoothViewModel::disconnect,
                    onClassicNtripStart = classicBluetoothViewModel::startNtrip,
                    onClassicNtripStop = classicBluetoothViewModel::stopNtrip,
                )
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enterImmersiveMode()
    }

    private fun enterImmersiveMode() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            // Keep Android navigation available through an edge swipe, without reserving space.
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}
