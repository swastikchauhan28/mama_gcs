package com.mamadrones.gcs.presentation.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mamadrones.gcs.presentation.components.ScreenBody
import com.mamadrones.gcs.presentation.components.ScreenHeader

/** The current Zenoh report, including component values. It is not a health or safety verdict. */
@Composable
fun RobotHealthScreen(zenohState: RoverZenohUiState, modifier: Modifier = Modifier) = ScreenBody(modifier) {
    ScreenHeader("Robot health", "Rover-reported values · source unverified")
    RoverZenohObservationPanel(zenohState, Modifier.fillMaxWidth(), components = true)
    Text("Battery and controller temperatures are unavailable from the current Zenoh feed. No history is saved.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
