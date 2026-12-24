package com.mamadrones.gcs

import android.graphics.Bitmap
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.mamadrones.gcs.presentation.navigation.MoreScreen
import com.mamadrones.gcs.presentation.screens.RoverZenohUiState
import com.mamadrones.gcs.presentation.screens.T12BluetoothUiState
import com.mamadrones.gcs.presentation.theme.MamaGcsTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** A connection choice test with display-only state; no hardware transport is opened. */
class RoverConnectionChoiceUiTest {
    @get:Rule val compose = createAndroidComposeRule<FixtureTestActivity>()

    @Test fun methodsHaveDistinctStatusesAndNavigateToTheirOwnScreen() {
        val bluetooth = mutableStateOf(T12BluetoothUiState())
        val zenoh = mutableStateOf(RoverZenohUiState())
        var selected: String? = null
        compose.setContent { MamaGcsTheme { Surface {
            MoreScreen(zenoh.value, onNavigate = { selected = it }, t12State = bluetooth.value)
        } } }
        compose.onNodeWithText("Use one connection at a time", substring = true).assertIsDisplayed()
        compose.onNodeWithTag("systems-t12-bluetooth").performScrollTo().performClick()
        compose.runOnIdle { assertEquals("t12-bluetooth", selected) }
        compose.onNodeWithTag("systems-rover-zenoh").performScrollTo().performClick()
        compose.runOnIdle { assertEquals("rover-zenoh", selected) }
        val screenshot = File(compose.activity.getExternalFilesDir("qa"), "phase344-connection-choice.png")
        screenshot.parentFile?.mkdirs()
        screenshot.outputStream().use {
            assertTrue(compose.onRoot().captureToImage().asAndroidBitmap()
                .compress(Bitmap.CompressFormat.PNG, 100, it))
        }

        compose.runOnIdle { zenoh.value = RoverZenohUiState(sessionOpen = true) }
        compose.onNodeWithText("Disconnect rover Wi-Fi first").performScrollTo().assertIsDisplayed()
        compose.runOnIdle {
            zenoh.value = RoverZenohUiState()
            bluetooth.value = T12BluetoothUiState(connected = true)
        }
        compose.onNodeWithText("DISCONNECT T12 FIRST").performScrollTo().assertIsDisplayed()
    }
}
