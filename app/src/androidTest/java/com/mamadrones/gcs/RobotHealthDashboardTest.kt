package com.mamadrones.gcs

import android.graphics.Bitmap
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.mamadrones.gcs.core.health.*
import com.mamadrones.gcs.domain.model.*
import com.mamadrones.gcs.presentation.screens.RobotHealthScreen
import com.mamadrones.gcs.presentation.theme.MamaGcsTheme
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertTrue

class RobotHealthDashboardTest {
    @get:Rule val compose = createAndroidComposeRule<FixtureTestActivity>()
    @Test fun landscapeShowsReadingsTimelineAndOfflineState() {
        val monitor = RobotHealthMonitor()
        val vehicle = VehicleState(connectionStatus = VehicleConnectionState.CONNECTED,
            lastHeartbeatAtElapsedMillis = 1_000,
            battery = BatteryState(percentage = 72, voltage = 25.2, currentAmps = 4.1,
                temperatureCelsius = 31.5, lastUpdatedAtElapsedMillis = 1_000),
            gps = GpsState(fix = GpsFix.RTK_FIXED, satellites = 22, lastUpdatedAtElapsedMillis = 1_000))
        val snapshot = mutableStateOf(monitor.sample(vehicle, 1_000, 1_781_000_000_000))
        compose.setContent {
            MamaGcsTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground) {
                    RobotHealthScreen(snapshot.value, vehicle, Modifier.safeDrawingPadding())
                }
            }
        }
        compose.onNodeWithText("Robot health").assertIsDisplayed()
        compose.onNodeWithText("Session timeline").assertIsDisplayed()
        compose.onNodeWithText("25.2 V", substring = true).performScrollTo().assertIsDisplayed()
        val screenshot = requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        try {
            File(compose.activity.getExternalFilesDir(null), "phase288-health.png").outputStream().use {
                assertTrue(screenshot.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally { screenshot.recycle() }
        compose.runOnIdle { snapshot.value = monitor.sample(vehicle.copy(connectionStatus = VehicleConnectionState.DISCONNECTED), 2_000, 1_781_000_001_000) }
        compose.onNodeWithText("Offline / waiting · health unknown").assertIsDisplayed()
        compose.onAllNodesWithText("Stale · last received values").onFirst().assertExists()
    }
}
