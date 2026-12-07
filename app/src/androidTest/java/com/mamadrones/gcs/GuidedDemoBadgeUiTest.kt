package com.mamadrones.gcs

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import com.mamadrones.gcs.presentation.navigation.GuidedDemoScreen
import com.mamadrones.gcs.presentation.theme.MamaGcsTheme
import org.junit.Rule
import org.junit.Test

/** A scrolled sample value must retain its visible demo marker on every step. */
class GuidedDemoBadgeUiTest {
    @get:Rule val compose = createAndroidComposeRule<FixtureTestActivity>()

    @Test fun sampleMarkerRemainsVisibleAtLowerDetailsInEveryStep() {
        compose.setContent { MamaGcsTheme { GuidedDemoScreen() } }
        compose.onNodeWithTag("demo-sample-banner").assertExists()

        listOf(
            "plan" to "Not saved",
            "coverage" to "Preview only",
            "offline-map" to "Not used",
            "telemetry" to "SIMULATED TELEMETRY",
        ).forEach { (tab, detail) ->
            repeat(4) { compose.onNodeWithTag("demo-scroll").performTouchInput { swipeDown() } }
            compose.onNodeWithTag("demo-tab-$tab").assertIsDisplayed().performClick().assertIsSelected()
            compose.waitForIdle()
            compose.onNodeWithText(detail).performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("demo-fixed-label").assertIsDisplayed()
        }
    }
}
