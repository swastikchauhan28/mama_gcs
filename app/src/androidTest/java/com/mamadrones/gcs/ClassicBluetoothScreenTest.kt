package com.mamadrones.gcs

import android.graphics.Bitmap
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.platform.app.InstrumentationRegistry
import com.mamadrones.gcs.data.transport.bluetooth.ClassicBluetoothPeer
import com.mamadrones.gcs.data.transport.bluetooth.ClassicLinkState
import com.mamadrones.gcs.data.rtk.NtripSettings
import com.mamadrones.gcs.data.rtk.NtripRequestProfile
import com.mamadrones.gcs.data.rtk.NtripUrlFormatException
import com.mamadrones.gcs.data.rtk.NtripStreamSnapshot
import com.mamadrones.gcs.data.rtk.RtkLogEvent
import com.mamadrones.gcs.data.rtk.RtkSessionLog
import com.mamadrones.gcs.domain.model.*
import com.mamadrones.gcs.presentation.screens.ClassicBluetoothScreen
import com.mamadrones.gcs.presentation.screens.ClassicBluetoothUiState
import com.mamadrones.gcs.presentation.screens.ClassicNtripState
import com.mamadrones.gcs.presentation.theme.MamaGcsTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File

/** Fake UI state only: never accesses a radio or sends a vehicle command. */
class ClassicBluetoothScreenTest {
    @get:Rule val compose = createAndroidComposeRule<FixtureTestActivity>()
    private val peer = ClassicBluetoothPeer("00:11:22:33:44:55", "Test HC-05")

    @Test fun selectingDeviceRequiresExplicitConfirmation() {
        var chosen: ClassicBluetoothPeer? = null
        show(ClassicBluetoothUiState(peers = listOf(peer), loaded = true), onConnect = { chosen = it })
        compose.onNodeWithTag("classic-connect-${peer.address}").performScrollTo().performClick()
        compose.onNodeWithText("Connect to this remote?").assertIsDisplayed()
        compose.runOnIdle { assertNull(chosen) }
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle { assertNull(chosen) }
        compose.onNodeWithTag("classic-connect-${peer.address}").performClick()
        compose.onNodeWithText("Start receive").performClick()
        compose.runOnIdle { assertEquals(peer, chosen) }
    }

    @Test fun anotherLinkPreventsConnection() {
        show(ClassicBluetoothUiState(peers = listOf(peer), loaded = true), otherLinkOpen = true)
        compose.onNodeWithTag("classic-connect-${peer.address}").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("ANOTHER LINK IS OPEN").performScrollTo().assertIsDisplayed()
    }

    @Test fun pendingConnectionCanBeCancelled() {
        var disconnected = false
        show(ClassicBluetoothUiState(link = ClassicLinkState(peer, true,
            ConnectionState(TransportStatus.CONNECTING))), onDisconnect = { disconnected = true })
        compose.onNodeWithTag("classic-refresh").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("classic-disconnect").performScrollTo().performClick()
        compose.runOnIdle { assertTrue(disconnected) }
    }

    @Test fun disconnectedStateDoesNotBorrowAnotherLinksHeartbeat() {
        show(ClassicBluetoothUiState(link = ClassicLinkState(peer, false,
            ConnectionState(TransportStatus.ERROR, "Remote disconnected"))),
            vehicleConnection = VehicleConnectionState.CONNECTED)
        compose.onNodeWithTag("classic-check-status").performScrollTo().assertTextEquals("BLUETOOTH ERROR")
        compose.onNodeWithText("4. Autopilot heartbeat: NOT CONFIRMED").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("classic-disconnect").assertDoesNotExist()
        compose.onNodeWithTag("classic-refresh").performScrollTo().assertIsEnabled()
    }

    @Test fun classicNtripPromptKeepsHttpAndGgaOffUntilOperatorSelectsThem() {
        var starts = 0
        show(ClassicBluetoothUiState(), onNtripStart = { _, _, _, _ -> starts++; "No Cube heartbeat" })
        compose.onNodeWithTag("classic-ntrip-start").performScrollTo().performClick()
        compose.onNodeWithText("NTRIP remote host").assertIsDisplayed()
        compose.onNodeWithTag("classic-ntrip-gga").assertIsOff()
        compose.onNodeWithTag("classic-ntrip-mp-profile").assertIsOff()
        compose.onNodeWithTag("classic-ntrip-url").performTextInput("http://example.test:2101/MOUNT")
        compose.onNodeWithTag("classic-ntrip-http-opt-in").assertIsOff()
        compose.onNodeWithTag("classic-ntrip-mp-profile").performScrollTo().performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle { assertEquals(0, starts) }
        compose.onNodeWithTag("classic-ntrip-status").performScrollTo().assertTextEquals("NTRIP: Stopped")
        compose.onNodeWithTag("classic-ntrip-start").performScrollTo().performClick()
        compose.onNodeWithTag("classic-ntrip-mp-profile").performScrollTo().assertIsOff()
    }

    @Test fun classicMissionPlannerProfileRequiresExplicitSelectionAndReachesCallbackOnly() {
        var selected = false
        show(ClassicBluetoothUiState(), onNtripStart = { _, _, _, profile ->
            selected = profile
            "No Cube heartbeat"
        })
        compose.onNodeWithTag("classic-ntrip-start").performScrollTo().performClick()
        compose.onNodeWithTag("classic-ntrip-mp-profile").performScrollTo().assertIsOff()
        compose.onNodeWithText("For this session only.", substring = true)
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("classic-ntrip-mp-profile").performScrollTo()
        compose.onNodeWithTag("classic-ntrip-mp-profile").performClick()
        compose.onNodeWithTag("classic-ntrip-gga").performScrollTo().assertIsOff()
        compose.onNodeWithTag("classic-ntrip-mp-profile").performScrollTo().assertIsOn()
        val profileScreenshot = requireNotNull(
            InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        try {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val directory = requireNotNull(context.getExternalFilesDir("qa")).apply { mkdirs() }
            File(directory, "phase259-profile-prompt-synthetic.png").outputStream().use { stream ->
                assertTrue(profileScreenshot.compress(Bitmap.CompressFormat.PNG, 100, stream))
            }
        } finally { profileScreenshot.recycle() }
        compose.onNodeWithTag("classic-ntrip-confirm").performClick()
        compose.runOnIdle { assertTrue(selected) }
        compose.onNodeWithTag("classic-ntrip-prompt-error").performScrollTo()
            .assertTextEquals("No Cube heartbeat")
    }

    @Test fun classicActiveSessionShowsSelectedRequestProfile() {
        show(ClassicBluetoothUiState(ntrip = ClassicNtripState(active = true,
            target = "https://caster.example:2101/MOUNT",
            requestProfile = NtripRequestProfile.MISSION_PLANNER_1_3_83)))
        compose.onNodeWithTag("classic-ntrip-request-profile").performScrollTo()
            .assertTextEquals("Request profile: Mission Planner 1.3.83")
    }

    @Test fun syntheticRtkPanelShowsObservedTypesWithoutClaimingCubeAcceptance() {
        show(ClassicBluetoothUiState(ntrip = ClassicNtripState(active = true,
            status = "Forwarding validated RTCM; Cube acceptance unverified",
            stream = NtripStreamSnapshot(casterBitsPerSecond = 1868,
                forwardedBitsPerSecond = 1700, validatedFrames = 70, forwardedFrames = 70,
                typeCounts = mapOf(1005 to 1L, 1077 to 35L, 1087 to 34L),
                baseStationId = 7, casterBytesTotal = 2_345,
                connectedAtElapsedMillis = 1_000, firstCasterByteDelayMillis = 1_200))))
        compose.onNodeWithTag("ntrip-stream-panel").performScrollTo()
        val flowSummaryScreenshot = requireNotNull(
            InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        try {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val directory = requireNotNull(context.getExternalFilesDir("qa")).apply { mkdirs() }
            File(directory, "phase282-rtk-flow-summary-synthetic.png").outputStream().use { stream ->
                assertTrue(flowSummaryScreenshot.compress(Bitmap.CompressFormat.PNG, 100, stream))
            }
        } finally { flowSummaryScreenshot.recycle() }
        compose.onNodeWithTag("ntrip-input-rate")
            .assertTextEquals("Caster input: 1868 bps")
        compose.onNodeWithTag("ntrip-output-rate").assertIsDisplayed()
        compose.onNodeWithTag("ntrip-message-totals").assertIsDisplayed()
        compose.onNodeWithTag("ntrip-input-total").assertIsDisplayed()
        compose.onNodeWithTag("ntrip-input-total").performScrollTo()
            .assertTextEquals("Caster bytes this session: 2345")
        compose.onNodeWithTag("ntrip-first-byte").performScrollTo()
            .assertTextEquals("First caster data: 1.2 s after acceptance")
        compose.onNodeWithTag("ntrip-session-timing").performScrollTo()
            .assertTextEquals("Session: caster accepted; active")
        val diagnosticsScreenshot = requireNotNull(
            InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        try {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val directory = requireNotNull(context.getExternalFilesDir("qa")).apply { mkdirs() }
            File(directory, "phase258-rtk-diagnostics-synthetic.png").outputStream().use { stream ->
                assertTrue(diagnosticsScreenshot.compress(Bitmap.CompressFormat.PNG, 100, stream))
            }
        } finally { diagnosticsScreenshot.recycle() }
        compose.onNodeWithTag("ntrip-output-rate").performScrollTo()
            .assertTextEquals("Validated RTCM forwarded: 1700 bps")
        compose.onNodeWithTag("ntrip-group-gps").performScrollTo()
            .assertTextEquals("GPS: Seen")
        compose.onNodeWithTag("ntrip-group-glonass").performScrollTo()
            .assertTextEquals("GLONASS: Seen")
        compose.onNodeWithTag("ntrip-group-galileo").performScrollTo()
            .assertTextEquals("Galileo: Not seen")
        compose.onNodeWithTag("ntrip-type-1077").performScrollTo()
            .assertTextEquals("RTCM 1077: 35")
        compose.onNodeWithTag("ntrip-input-rate").assertIsDisplayed()
        compose.onNodeWithTag("ntrip-output-rate").assertIsDisplayed()
        compose.onNodeWithTag("ntrip-base-id").performScrollTo()
            .assertTextEquals("Reference station ID: 7")
        compose.onNodeWithTag("ntrip-input-total").assertIsDisplayed()
        compose.onNodeWithText("Cube acceptance and RTK fix remain unverified.", substring = true)
            .performScrollTo().assertIsDisplayed()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = requireNotNull(context.getExternalFilesDir("qa")).apply { mkdirs() }
        val screenshot = requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        try {
            File(directory, "phase256-rtk-status-synthetic.png").outputStream().use { stream ->
                assertTrue(screenshot.compress(Bitmap.CompressFormat.PNG, 100, stream))
            }
        } finally { screenshot.recycle() }
    }

    @Test fun syntheticEndedRtkPanelRetainsZeroByteEvidence() {
        show(ClassicBluetoothUiState(ntrip = ClassicNtripState(active = false,
            status = "NTRIP caster closed the stream.",
            stream = NtripStreamSnapshot(casterBytesTotal = 0,
                connectedAtElapsedMillis = 1_000,
                endedAfterConnectMillis = 4_000,
                sessionEnded = true))))
        compose.onNodeWithTag("ntrip-input-rate").performScrollTo()
            .assertTextEquals("Caster input: 0 bps")
        compose.onNodeWithTag("ntrip-input-total").performScrollTo()
            .assertTextEquals("Caster bytes this session: 0")
        compose.onNodeWithTag("ntrip-first-byte").performScrollTo()
            .assertTextEquals("First caster data: none observed")
        compose.onNodeWithTag("ntrip-session-timing").performScrollTo()
            .assertTextEquals("Session: ended 4.0 s after acceptance")
        compose.onNodeWithTag("classic-ntrip-status").performScrollTo()
            .assertTextEquals("NTRIP: NTRIP caster closed the stream.")
    }

    @Test fun syntheticSessionLogShowsFixTransitionAndRatesWithoutPosition() {
        val log = RtkSessionLog(1_000)
        val stream = NtripStreamSnapshot(casterBitsPerSecond = 1_800,
            forwardedBitsPerSecond = 1_600, casterBytesTotal = 4_000,
            validatedFrames = 20, forwardedFrames = 18)
        log.capture(RtkLogEvent.STARTED, stream, 0,
            GpsState(fix = GpsFix.DGPS, satellites = 17, hdop = 0.8,
                latitude = 20.123456, longitude = 75.654321,
                lastUpdatedAtElapsedMillis = 1_000), 1_000, 1_700_000_000_000)
        val rows = log.capture(RtkLogEvent.GGA_WRITTEN, stream, 0,
            GpsState(fix = GpsFix.RTK_FLOAT, satellites = 18, hdop = 0.7,
                latitude = 20.123456, longitude = 75.654321,
                lastUpdatedAtElapsedMillis = 2_000), 2_000, 1_700_000_001_000)
        show(ClassicBluetoothUiState(ntrip = ClassicNtripState(active = true,
            logEntries = rows)))
        compose.onNodeWithTag("rtk-session-log").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("rtk-summary-fix").performScrollTo()
            .assertTextContains("RTK FLOAT", substring = true)
        compose.onNodeWithTag("rtk-summary-stream").assertIsDisplayed()
        compose.onNodeWithTag("rtk-summary-counts").assertIsDisplayed()
        compose.onNodeWithTag("rtk-summary-gps").assertIsDisplayed()
        compose.onNodeWithTag("rtk-summary-guidance").assertIsDisplayed()
        val summaryScreenshot = requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        try {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val directory = requireNotNull(context.getExternalFilesDir("qa")).apply { mkdirs() }
            File(directory, "phase261-rtk-summary-synthetic.png").outputStream().use { streamOut ->
                assertTrue(summaryScreenshot.compress(Bitmap.CompressFormat.PNG, 100, streamOut))
            }
        } finally { summaryScreenshot.recycle() }
        compose.onNodeWithTag("rtk-event-count").performScrollTo()
            .assertTextContains("Important events", substring = true)
        compose.onNodeWithTag("rtk-sample-count").performScrollTo()
            .assertTextContains("Trend", substring = true)
        compose.onNodeWithTag("rtk-trend-entry-0").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("rtk-log-entry-0").performScrollTo()
            .assertTextContains("GPS fix changed", substring = true)
        compose.onNodeWithTag("rtk-summary-fix").assertIsDisplayed()
        compose.onNodeWithTag("rtk-summary-stream").assertIsDisplayed()
        compose.onNodeWithTag("rtk-summary-guidance").assertIsDisplayed()
        compose.onAllNodesWithText("Cube GPS RTK FLOAT", substring = true).onFirst().assertExists()
        compose.onAllNodesWithText("Caster 1800 bps", substring = true).onFirst().assertExists()
        compose.onAllNodesWithText("GGA writes 1", substring = true).onFirst().assertExists()
        compose.onNodeWithText("20.123456", substring = true).assertDoesNotExist()
        val screenshot = requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        try {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val directory = requireNotNull(context.getExternalFilesDir("qa")).apply { mkdirs() }
            File(directory, "phase261-rtk-log-synthetic.png").outputStream().use { streamOut ->
                assertTrue(screenshot.compress(Bitmap.CompressFormat.PNG, 100, streamOut))
            }
        } finally { screenshot.recycle() }
    }

    @Test fun syntheticSelectedCubeReceiverReportsShowAgeAndRawHealth() {
        val now = android.os.SystemClock.elapsedRealtime()
        val vehicle = VehicleState(connectionStatus = VehicleConnectionState.CONNECTED,
            mavlinkDiagnostics = MavlinkDiagnostics(active = true, linkKind = TelemetryLinkKind.CLASSIC),
            gpsRtk = ReceiverRtkState(1, 0, 2, 18, 4, now),
            gps2Rtk = ReceiverRtkState(2, 7, 1, 12, 2, now - 7_000))
        show(ClassicBluetoothUiState(), vehicle = vehicle)
        compose.onNodeWithTag("rtk-receiver-panel").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("rtk-primary-status").performScrollTo()
            .assertTextContains("GPS_RTK", substring = true)
            .assertTextContains("fresh", substring = true)
        compose.onNodeWithTag("rtk-primary-values").performScrollTo()
            .assertTextContains("health code 0 (uninterpreted)", substring = true)
            .assertTextContains("baseline rate 2 Hz", substring = true)
        compose.onNodeWithTag("rtk-secondary-status").performScrollTo()
            .assertTextContains("GPS2_RTK", substring = true)
            .assertTextContains("stale", substring = true)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = requireNotNull(context.getExternalFilesDir("qa")).apply { mkdirs() }
        val screenshot = requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        try {
            File(directory, "phase262-rtk-receiver-synthetic.png").outputStream().use { stream ->
                assertTrue(screenshot.compress(Bitmap.CompressFormat.PNG, 100, stream))
            }
        } finally { screenshot.recycle() }
    }

    @Test fun classicNtripPromptExplainsInvalidPortWithoutOpeningAConnection() {
        var accepted = false
        show(ClassicBluetoothUiState(), onNtripStart = { raw, _, _, _ ->
            try { NtripSettings.parse(raw); accepted = true; null }
            catch (error: NtripUrlFormatException) { error.message }
        })
        compose.onNodeWithTag("classic-ntrip-start").performScrollTo().performClick()
        compose.onNodeWithText("Enter one plain-text URL:", substring = true).assertExists()
        compose.onNodeWithTag("classic-ntrip-url")
            .performTextInput("http://demo:sample@192.0.2.4/MOUNT")
        compose.onNodeWithTag("classic-ntrip-confirm").performClick()
        compose.onNodeWithTag("classic-ntrip-prompt-error").performScrollTo()
            .assertTextEquals("Add a valid caster port after the host, for example :2101.")
        compose.runOnIdle { assertFalse(accepted) }
        compose.waitUntil(5_000) {
            ViewCompat.getRootWindowInsets(compose.activity.window.decorView)
                ?.isVisible(WindowInsetsCompat.Type.ime()) == false
        }
        // Android reports IME hidden before the keyboard exit animation has fully faded.
        Thread.sleep(700)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = requireNotNull(context.getExternalFilesDir("qa")).apply { mkdirs() }
        val screenshot = requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        try {
            File(directory, "phase254-ntrip-dummy-url.png").outputStream().use { stream ->
                assertTrue(screenshot.compress(Bitmap.CompressFormat.PNG, 100, stream))
            }
        } finally { screenshot.recycle() }
    }

    @Test fun formatCheckDoesNotStartCasterOrBluetoothConnection() {
        var starts = 0
        show(ClassicBluetoothUiState(), onNtripStart = { _, _, _, _ -> starts++; "No Cube heartbeat" })
        compose.onNodeWithTag("classic-ntrip-start").performScrollTo().performClick()
        compose.onNodeWithTag("classic-ntrip-url")
            .performTextInput("http://operator.77:SAMPLE_SECRET@192.0.2.4:2105/MOUNT")
        compose.onNodeWithTag("classic-ntrip-check-format").performScrollTo().performClick()
        compose.onNodeWithTag("classic-ntrip-format-result").performScrollTo()
            .assertTextEquals("URL format valid. No caster connection opened.")
        compose.runOnIdle { assertEquals(0, starts) }
        compose.waitUntil(5_000) {
            ViewCompat.getRootWindowInsets(compose.activity.window.decorView)
                ?.isVisible(WindowInsetsCompat.Type.ime()) == false
        }
        Thread.sleep(700) // Let the keyboard exit animation settle before visual inspection.
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = requireNotNull(context.getExternalFilesDir("qa")).apply { mkdirs() }
        val screenshot = requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        try {
            File(directory, "phase255-ntrip-format.png").outputStream().use { stream ->
                assertTrue(screenshot.compress(Bitmap.CompressFormat.PNG, 100, stream))
            }
        } finally { screenshot.recycle() }
        compose.onNodeWithTag("classic-ntrip-url")
            .performTextReplacement("http://operator.77:SAMPLE@SECRET@192.0.2.4:2105/MOUNT")
        compose.onNodeWithTag("classic-ntrip-check-format").performScrollTo().performClick()
        compose.onNodeWithTag("classic-ntrip-format-result").performScrollTo()
            .assertTextEquals("Use one @ before the caster host. If the password contains @, write it as %40.")
        compose.runOnIdle { assertEquals(0, starts) }
    }

    private fun show(state: ClassicBluetoothUiState, otherLinkOpen: Boolean = false,
        vehicleConnection: VehicleConnectionState = VehicleConnectionState.DISCONNECTED,
        vehicle: VehicleState? = null,
        onConnect: (ClassicBluetoothPeer) -> Unit = {}, onDisconnect: () -> Unit = {},
        onNtripStart: (String, Boolean, Boolean, Boolean) -> String? = { _, _, _, _ -> "No Cube heartbeat" }) {
        compose.setContent {
            MamaGcsTheme(ThemeMode.DARK) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    ClassicBluetoothScreen(state, {}, {}, onConnect, onDisconnect,
                        otherLinkOpen, vehicle ?: VehicleState(connectionStatus = vehicleConnection),
                        onNtripStart = onNtripStart)
                }
            }
        }
    }
}
