package com.mamadrones.gcs

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.test.platform.app.InstrumentationRegistry
import com.mamadrones.gcs.domain.model.VehicleState
import com.mamadrones.gcs.domain.model.RoverSpeedAssessment
import com.mamadrones.gcs.domain.model.SpeedObservation
import com.mamadrones.gcs.presentation.components.RoverSpeedPanel
import com.mamadrones.gcs.presentation.screens.MapWorkspace
import com.mamadrones.gcs.presentation.screens.RoverInstrumentBar
import com.mamadrones.gcs.presentation.theme.MamaGcsTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

/** Synthetic landscape display only; no map provider, transport, plan, or command callback. */
class LandscapeOperateDensityTest {
    @get:Rule val compose = createAndroidComposeRule<FixtureTestActivity>()

    @Test fun enlargedLandscapeKeepsMapAndOperatorDestinationsAvailable() {
        val previous = compose.activity.requestedOrientation
        try {
            compose.activityRule.scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
            compose.waitUntil(10_000) { compose.activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE }
            val route = mutableStateOf("dashboard")
            val vehicle = VehicleState()
            compose.setContent {
                val density = LocalDensity.current.density
                CompositionLocalProvider(LocalDensity provides Density(density, 2f)) {
                    MamaGcsTheme {
                        Column(Modifier.fillMaxSize()) {
                            MapWorkspace(vehicle, Modifier.weight(1f), onNavigate = { route.value = it },
                                showOperatorTools = true, mapStyleUrl = null)
                            RoverInstrumentBar(vehicle, onShowInstruments = {})
                        }
                    }
                }
            }
            compose.onNodeWithTag("rover-speed-status").assertTextEquals("SPEED UNAVAILABLE")
            compose.onNodeWithTag("rover-speed-value").assertTextEquals("UNKNOWN")
            compose.onNodeWithText("No speed control").assertIsDisplayed()
            val viewport = compose.onNodeWithTag("operation-map-viewport").fetchSemanticsNode().boundsInRoot
            val bar = compose.onNodeWithTag("rover-instrument-bar").fetchSemanticsNode().boundsInRoot
            val status = compose.onNodeWithTag("operation-status").fetchSemanticsNode().boundsInRoot
            val compass = compose.onNodeWithTag("rover-heading").fetchSemanticsNode().boundsInRoot
            val gps = compose.onNodeWithTag("rover-gps-reading").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertTrue("The map must have more height than the compact instrument bar", viewport.height > bar.height)
            assertTrue("Leave the right-hand map controls clear of the status card",
                viewport.right - status.right > viewport.width * 0.18f)
            assertTrue("GPS fix must clear the fixed compass", gps.right < compass.left)
            compose.onNodeWithTag("show-instruments").assertIsDisplayed()
            for ((label, destination) in listOf("Plan" to "mission", "Drive" to "control", "Systems" to "more",
                "Browse planned areas" to "map/browse")) {
                compose.onNodeWithTag("operation-actions").assertIsDisplayed().performClick()
                compose.onNodeWithText(label).assertIsDisplayed()
                if (label == "Plan") capture("phase275-actions-landscape-large.png")
                compose.onNodeWithTag("operation-action-$destination").performClick()
                compose.runOnIdle { assertEquals(destination, route.value); route.value = "dashboard" }
            }
        } finally { compose.activityRule.scenario.onActivity { it.requestedOrientation = previous } }
    }

    @Test fun denseSpeedPanelKeepsAboveLimitWarning() {
        compose.setContent {
            MamaGcsTheme {
                RoverSpeedPanel(RoverSpeedAssessment(SpeedObservation.ABOVE_LIMIT, speedKmh = 9.2),
                    compact = true, dense = true)
            }
        }
        compose.onNodeWithTag("rover-speed-status").assertTextEquals("ABOVE 8 km/h · WARNING")
        compose.onNodeWithTag("rover-speed-value").assertTextEquals("9.20 km/h")
        compose.onNodeWithText("No speed control").assertIsDisplayed()
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        val bitmap = requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        try {
            val dir = requireNotNull(compose.activity.getExternalFilesDir("qa")).apply { mkdirs() }
            File(dir, name).outputStream().use {
                assertTrue("Could not save landscape UI evidence", bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally { bitmap.recycle() }
    }
}
