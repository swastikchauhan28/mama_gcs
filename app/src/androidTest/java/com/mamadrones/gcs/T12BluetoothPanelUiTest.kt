package com.mamadrones.gcs

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Navigates the real landscape app; it never taps Connect or opens hardware. */
class T12BluetoothPanelUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun panelIsReachableWithoutOpeningLink() {
        compose.openWorkspace("t12-bluetooth")
        compose.onNodeWithTag("t12-status").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("t12-socket-state").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("t12-byte-count").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("t12-connect").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("t12-socket-state").assertTextEquals("T12 serial socket: CLOSED")
        val path = File(compose.activity.getExternalFilesDir("qa"), "phase343-t12-landscape.png")
        path.parentFile?.mkdirs()
        path.outputStream().use {
            assertTrue(compose.onRoot().captureToImage().asAndroidBitmap()
                .compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }
}
