package com.mamadrones.gcs

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.mamadrones.gcs.domain.model.VehicleState
import com.mamadrones.gcs.presentation.settings.SettingsViewModel
import com.mamadrones.gcs.presentation.navigation.MamaGcsApp
import com.mamadrones.gcs.presentation.mission.MissionPlanViewModel
import com.mamadrones.gcs.presentation.screens.RoverZenohTelemetryViewModel
import com.mamadrones.gcs.presentation.screens.NtripCasterMonitorViewModel
import com.mamadrones.gcs.presentation.theme.MamaGcsTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val settingsViewModel: SettingsViewModel by viewModels()
    private val missionPlanViewModel: MissionPlanViewModel by viewModels()
    private val roverZenohTelemetryViewModel: RoverZenohTelemetryViewModel by viewModels()
    private val ntripCasterMonitorViewModel: NtripCasterMonitorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        enterImmersiveMode()
        setContent {
            val settings = settingsViewModel.state.collectAsStateWithLifecycle().value
            val missionPlan = missionPlanViewModel.state.collectAsStateWithLifecycle().value
            MamaGcsTheme(settings.preferences.theme) {
                MamaGcsApp(
                    // Zenoh reports have no trusted adapter into the legacy vehicle model yet.
                    // Keep all vehicle-derived map, health and RTK fields unavailable.
                    vehicle = VehicleState(),
                    settings = settings,
                    onThemeSelected = settingsViewModel::selectTheme,
                    onBasemapSelected = settingsViewModel::selectBasemap,
                    missionPlan = missionPlan,
                    onMissionAction = missionPlanViewModel::dispatch,
                    roverZenohModel = roverZenohTelemetryViewModel,
                    ntripCasterModel = ntripCasterMonitorViewModel,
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
