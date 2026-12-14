package com.mamadrones.gcs

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.mamadrones.gcs.core.health.*
import com.mamadrones.gcs.domain.model.VehicleState
import com.mamadrones.gcs.presentation.dashboard.HealthHistoryUiState
import com.mamadrones.gcs.presentation.screens.RobotHealthScreen
import com.mamadrones.gcs.presentation.theme.MamaGcsTheme
import org.junit.Rule
import org.junit.Test

class RobotHealthHistoryTest {
    @get:Rule val compose = createAndroidComposeRule<FixtureTestActivity>()

    @Test fun savedHistoryOpensWithoutVehicleAndRequiresConfirmationBeforeClearOrExport() {
        val row = StoredHealthEvent(HealthKind.GPS, HealthStatus.RTK_FLOAT, 1_000, 2_000, 3)
        compose.setContent {
            MamaGcsTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    RobotHealthScreen(RobotHealthSnapshot(), VehicleState(), Modifier.safeDrawingPadding(),
                        HealthHistoryUiState(listOf(row), loading = false))
                }
            }
        }
        compose.onNodeWithText("History").performClick()
        compose.onNodeWithText("Saved incident history").assertIsDisplayed()
        compose.onNodeWithText("GPS / RTK · RTK float").assertIsDisplayed()
        compose.onNodeWithText("Clear history").performClick()
        compose.onNodeWithText("Clear saved health history?").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Export CSV").performClick()
        compose.onNodeWithText("Export health history?").assertIsDisplayed()
    }
}
