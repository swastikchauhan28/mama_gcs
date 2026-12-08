package com.mamadrones.gcs

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import com.mamadrones.gcs.domain.model.VehicleState
import com.mamadrones.gcs.presentation.navigation.StationShell
import com.mamadrones.gcs.presentation.theme.MamaGcsTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

/** In-memory navigation only; no transport, account, saved plan or vehicle callback exists here. */
class ConnectionChooserUiTest {
    @get:Rule val compose = createAndroidComposeRule<FixtureTestActivity>()

    @Test fun landscapeShortcutRequiresAnExplicitLinkChoice() {
        val previous = compose.activity.requestedOrientation
        try {
            landscape()
            val route = mutableStateOf("dashboard")
            compose.setContent {
                MamaGcsTheme {
                    StationShell(VehicleState(), route.value, onNavigate = { route.value = it }, onVehicleDetails = {}) {}
                }
            }
            compose.onNodeWithTag("connection-shortcut").performClick()
            compose.onNodeWithText("CHOOSE LINK SETUP").assertIsDisplayed()
            Espresso.pressBack()
            compose.onNodeWithText("CHOOSE LINK SETUP").assertDoesNotExist()
            compose.runOnIdle { assertEquals("Dismissing the chooser must not navigate", "dashboard", route.value) }
            listOf("classic-bluetooth", "tcp", "settings", "vesc-discovery").forEach { destination ->
                compose.onNodeWithTag("connection-shortcut").performClick()
                compose.onNodeWithText("CHOOSE LINK SETUP").assertIsDisplayed()
                compose.runOnIdle { assertEquals("Opening the chooser must not navigate", "dashboard", route.value) }
                compose.onNodeWithTag("connection-link-$destination").assertIsDisplayed().performClick()
                compose.runOnIdle { assertEquals(destination, route.value); route.value = "dashboard" }
            }
        } finally { compose.activityRule.scenario.onActivity { it.requestedOrientation = previous } }
    }

    @Test fun enlargedLandscapeKeepsPrimaryBluetoothChoiceReadable() {
        val previous = compose.activity.requestedOrientation
        try {
            landscape()
            val route = mutableStateOf("dashboard")
            compose.setContent {
                val density = LocalDensity.current.density
                CompositionLocalProvider(LocalDensity provides Density(density, 2f)) {
                    MamaGcsTheme {
                        StationShell(VehicleState(), route.value, onNavigate = { route.value = it }, onVehicleDetails = {}) {}
                    }
                }
            }
            compose.onNodeWithTag("connection-shortcut").performClick()
            compose.onNodeWithText("CHOOSE LINK SETUP").assertIsDisplayed()
            compose.onNodeWithTag("connection-link-classic-bluetooth").assertIsDisplayed()
            capture("phase274-connection-chooser-large-landscape.png")
            compose.onNodeWithTag("connection-link-classic-bluetooth").performClick()
            compose.runOnIdle { assertEquals("classic-bluetooth", route.value) }
        } finally { compose.activityRule.scenario.onActivity { it.requestedOrientation = previous } }
    }

    private fun landscape() {
        compose.activityRule.scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
        compose.waitUntil(10_000) { compose.activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE }
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        val bitmap = requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        try {
            val dir = requireNotNull(compose.activity.getExternalFilesDir("qa")).apply { mkdirs() }
            File(dir, name).outputStream().use {
                assertTrue("Could not save the synthetic chooser screenshot", bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally { bitmap.recycle() }
    }
}
