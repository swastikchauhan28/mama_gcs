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
import androidx.test.platform.app.InstrumentationRegistry
import com.mamadrones.gcs.domain.model.DraftWaypoint
import com.mamadrones.gcs.domain.model.MissionDraft
import com.mamadrones.gcs.domain.model.VehicleState
import com.mamadrones.gcs.presentation.mission.MissionPlanAction
import com.mamadrones.gcs.presentation.mission.MissionPlanUiState
import com.mamadrones.gcs.presentation.screens.MissionScreen
import com.mamadrones.gcs.presentation.theme.MamaGcsTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

/** In-memory outline and callback only; does not use operator storage or a vehicle. */
class MissionEmptyOutlineUiTest {
    @get:Rule val compose = createAndroidComposeRule<FixtureTestActivity>()

    @Test fun emptyMobileOutlineOffersFirstPointAndHidesAfterOneVertex() {
        compose.activityRule.scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
        compose.waitUntil(10_000) { compose.activity.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT }
        val draft = mutableStateOf(MissionDraft())
        val actions = mutableListOf<MissionPlanAction>()
        compose.setContent {
            MamaGcsTheme {
                MissionScreen(VehicleState(), MissionPlanUiState(draft = draft.value, loading = false), actions::add, mapStyleUrl = null)
            }
        }
        compose.onNodeWithTag("mission-editor").performScrollToNode(hasTestTag("mission-empty-route"))
        capture("phase272-empty-route-portrait.png")
        compose.onNodeWithTag("mission-tab-Field outline").performScrollTo().performClick()
        compose.onNodeWithTag("mission-editor").performScrollToNode(hasTestTag("mission-empty-outline"))
        compose.onNodeWithTag("mission-empty-outline").assertIsDisplayed()
        capture("phase272-empty-outline-portrait.png")
        compose.onNodeWithTag("mission-add-first-outline").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithText("Add outline vertex").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        assertTrue("Cancelling the editor must not change the outline", actions.isEmpty())

        compose.runOnIdle {
            draft.value = draft.value.copy(keepInFence = listOf(DraftWaypoint("example", 1.0, 2.0)))
        }
        compose.onNodeWithTag("mission-empty-outline").assertDoesNotExist()
        compose.onNodeWithTag("mission-add-first-outline").assertDoesNotExist()
        compose.onNodeWithTag("mission-editor").performScrollToNode(hasTestTag("mission-add-fence-vertex"))
        compose.onNodeWithTag("mission-add-fence-vertex").assertExists()
    }

    @Test fun wideLandscapeKeepsEstablishedOutlineActionVisible() {
        compose.activityRule.scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
        compose.waitUntil(10_000) { compose.activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE }
        compose.setContent {
            MamaGcsTheme {
                MissionScreen(VehicleState(), MissionPlanUiState(draft = MissionDraft(), loading = false), {}, mapStyleUrl = null)
            }
        }
        compose.onNodeWithTag("mission-tab-Field outline").performScrollTo().performClick()
        compose.onNodeWithTag("mission-empty-outline").assertDoesNotExist()
        compose.onNodeWithTag("mission-editor").performScrollToNode(hasTestTag("mission-add-fence-vertex"))
        compose.onNodeWithTag("mission-add-fence-vertex").assertIsDisplayed()
        capture("phase272-empty-outline-landscape.png")
    }

    @Test fun enlargedTextKeepsFirstOutlineActionReachable() {
        compose.activityRule.scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
        compose.waitUntil(10_000) { compose.activity.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT }
        compose.setContent {
            val displayDensity = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(displayDensity, 2f)) {
                MamaGcsTheme {
                    MissionScreen(VehicleState(), MissionPlanUiState(draft = MissionDraft(), loading = false), {}, mapStyleUrl = null)
                }
            }
        }
        compose.onNodeWithTag("mission-tab-Field outline").performScrollTo().performClick()
        compose.onNodeWithTag("mission-editor").performScrollToNode(hasTestTag("mission-add-first-outline"))
        compose.onNodeWithTag("mission-add-first-outline").performScrollTo().assertIsDisplayed()
        capture("phase272-empty-outline-large-text.png")
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        val bitmap = requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        try {
            val directory = requireNotNull(compose.activity.getExternalFilesDir("qa")).apply { mkdirs() }
            File(directory, name).outputStream().use {
                assertTrue("Could not save the synthetic outline screenshot", bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally { bitmap.recycle() }
    }
}
