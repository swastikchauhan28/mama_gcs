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
import com.mamadrones.gcs.presentation.theme.MamaGcsTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

/** Synthetic landscape display only; no map provider, transport, plan, or command callback. */
class LandscapeOperateDensityTest {
    @get:Rule val compose = createAndroidComposeRule<FixtureTestActivity>()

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
