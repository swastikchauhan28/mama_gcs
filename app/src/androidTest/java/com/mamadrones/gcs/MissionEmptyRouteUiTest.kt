package com.mamadrones.gcs

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.mamadrones.gcs.domain.model.DraftWaypoint
import com.mamadrones.gcs.domain.model.MissionDraft
import com.mamadrones.gcs.domain.model.VehicleState
import com.mamadrones.gcs.presentation.mission.MissionPlanAction
import com.mamadrones.gcs.presentation.mission.MissionPlanUiState
import com.mamadrones.gcs.presentation.screens.MissionScreen
import com.mamadrones.gcs.presentation.theme.MamaGcsTheme
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertTrue

/** Uses in-memory drafts and a captured callback; no operator route or vehicle is involved. */
class MissionEmptyRouteUiTest {
    @get:Rule val compose = createAndroidComposeRule<FixtureTestActivity>()

    @Test fun emptyMobileRouteOffersFirstActionBeforeMapAndOpensEditor() {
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
        compose.onNodeWithTag("mission-empty-route").assertIsDisplayed()
        compose.onNodeWithTag("mission-add-first").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithText("Add waypoint").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        assertTrue("Opening and cancelling the editor must not change the route", actions.isEmpty())

        compose.runOnIdle { draft.value = draft.value.copy(waypoints = listOf(DraftWaypoint("example", 1.0, 2.0))) }
        compose.onNodeWithTag("mission-empty-route").assertDoesNotExist()
        compose.onNodeWithTag("mission-add-first").assertDoesNotExist()
        compose.onNodeWithTag("mission-add").assertExists()
    }
}
