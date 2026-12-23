package com.mamadrones.gcs

import android.graphics.Bitmap
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.mamadrones.gcs.domain.model.*
import com.mamadrones.gcs.presentation.components.SubsystemCard
import com.mamadrones.gcs.presentation.dashboard.ConsolePanels
import com.mamadrones.gcs.presentation.theme.MamaGcsTheme
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Synthetic UI evidence only: no Bluetooth access or commands. */
class ClassicConnectionCheckUiTest {
    @get:Rule val compose = createAndroidComposeRule<FixtureTestActivity>()

    @Test fun radioDecoderPanelLabelsRawValuesAsRadioOnly() {
        val sample = MavlinkDiagnostics(active = true, linkKind = TelemetryLinkKind.CLASSIC,
            startedAtEpochMillis = 100, receivedBytes = 18, validatedRadioStatusFrames = 1,
            latestRadioStatus = RadioStatusObservation(68, 68, 3, 4, 95, 100, 80, 1, 2, 1_000))
        compose.setContent { MamaGcsTheme {
            Surface(Modifier.verticalScroll(rememberScrollState())) {
                SubsystemCard(ConsolePanels.mavlinkDiagnostics(sample, 2_000))
            }
        } }
        compose.onNodeWithText("Validated RADIO_STATUS (radio only)").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Radio RSSI / remote RSSI (raw)").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("RADIO_STATUS is checksum-validated radio-only evidence", substring = true)
            .performScrollTo().assertIsDisplayed()
        capture("phase50-radio-decoder")
    }

    @Test fun decoderShowsRescanAndPendingEvidenceWithoutCorruptionClaim() {
        val sample = MavlinkDiagnostics(active = true, linkKind = TelemetryLinkKind.CLASSIC,
            startedAtEpochMillis = 100, receivedBytes = 100, decodedMessages = 4,
            checksumFailures = 5, overlappingRescanChecksumFailures = 3,
            pendingIncompleteCandidateBytes = 8, unsupportedMessages = 2)
        compose.setContent { MamaGcsTheme {
            Surface(Modifier.verticalScroll(rememberScrollState())) {
                SubsystemCard(ConsolePanels.mavlinkDiagnostics(sample, 2_000))
            }
        } }
        compose.onNodeWithText("Checksum candidates inside rescan span").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Checksum candidates outside rescan span").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Pending incomplete candidate bytes").performScrollTo().assertIsDisplayed()
        capture("phase204-parser-evidence")
        compose.onNodeWithText("Rescan-span overlap is parser provenance", substring = true)
            .performScrollTo().assertIsDisplayed()
    }

    private fun capture(name: String) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        File(context.getExternalFilesDir(null), "$name.png").outputStream().use {
            assertTrue(compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }
}
