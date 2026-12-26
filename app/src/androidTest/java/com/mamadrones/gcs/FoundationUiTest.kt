package com.mamadrones.gcs

import android.graphics.Bitmap
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.platform.app.InstrumentationRegistry
import com.mamadrones.gcs.domain.model.*
import com.mamadrones.gcs.presentation.navigation.MamaGcsApp
import com.mamadrones.gcs.presentation.settings.SettingsUiState
import com.mamadrones.gcs.presentation.theme.MamaGcsTheme
import org.junit.Rule
import org.junit.Test
import java.io.File

class FoundationUiTest {
    @get:Rule val compose = createAndroidComposeRule<FixtureTestActivity>()
    @Test fun encryptedBackupRestoreRemainsAvailableWhenLocalRouteCannotLoad() {
        val plan = mutableStateOf(com.mamadrones.gcs.presentation.mission.MissionPlanUiState(
            loading = false, loadFailed = true,
            error = "Cannot read the saved draft. Stored data has not been replaced.",
        ))
        compose.setContent {
            MamaGcsTheme(ThemeMode.DARK) {
                com.mamadrones.gcs.presentation.screens.MissionScreen(VehicleState(), plan.value, onAction = {})
            }
        }
        compose.openMissionFiles()
        compose.onNodeWithTag("mission-create-encrypted-backup").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("mission-restore-encrypted-backup").performScrollTo().assertIsEnabled()
        compose.runOnIdle {
            plan.value = plan.value.copy(pendingBackupRestore = MissionRouteBackup(
                savedDraft = MissionDraft("Synthetic backup"),
                recoveryDraft = null,
                library = emptyList(),
            ))
        }
        compose.onNodeWithText("Local routes could not be read. Confirming restore replaces their stored bytes. Routes absent from this backup may be unrecoverable.")
            .assertIsDisplayed()
        compose.onNodeWithTag("mission-backup-restore-confirm").assertIsEnabled()
        capture("phase252-recovery-warning")
    }

    @Test fun libraryFailureAndCapacityAreExplainedWithoutHiddenActions() {
        compose.setContent {
            MamaGcsTheme(ThemeMode.DARK) {
                com.mamadrones.gcs.presentation.screens.MissionScreen(VehicleState(),
                    com.mamadrones.gcs.presentation.mission.MissionPlanUiState(loading = false,
                        libraryError = "That library route could not be deleted. It has been kept on this device.",
                        library = (1..MissionLibraryEntry.MAX_ENTRIES).map {
                            MissionLibraryEntry("route-$it", MissionDraft("Route $it"), it.toLong())
                        }), onAction = {})
            }
        }
        compose.onNodeWithTag("mission-library-error").performScrollTo().assertIsDisplayed()
        compose.openMissionFiles()
        compose.onNodeWithText("Save to library").performScrollTo().performClick()
        compose.onNodeWithText("Library full. Delete a library route before saving another copy.").assertIsDisplayed()
        compose.onNodeWithText("Save copy").assertIsNotEnabled()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithTag("mission-library-error").performScrollTo().assertIsDisplayed()
    }

    @Test fun openWaypointDialogCannotConfirmWhileDraftIsSaving() {
        val plan = mutableStateOf(com.mamadrones.gcs.presentation.mission.MissionPlanUiState(loading = false))
        var dispatched = false
        compose.setContent {
            MamaGcsTheme(ThemeMode.DARK) {
                com.mamadrones.gcs.presentation.screens.MissionScreen(VehicleState(), plan.value,
                    onAction = { dispatched = true })
            }
        }
        compose.onNodeWithTag("mission-add").performScrollTo().performClick()
        compose.onNodeWithTag("mission-latitude").performTextReplacement("-35.36")
        compose.onNodeWithTag("mission-longitude").performTextReplacement("149.16")
        compose.onNodeWithTag("mission-confirm-waypoint").assertIsEnabled()
        compose.runOnIdle { plan.value = plan.value.copy(saving = true) }
        compose.onNodeWithTag("mission-confirm-waypoint").assertIsNotEnabled()
        compose.runOnIdle { org.junit.Assert.assertFalse(dispatched) }
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithTag("mission-confirm-waypoint").assertDoesNotExist()
    }

    @Test fun recoveryCleanupFailureAllowsSavingAnUnchangedDraft() {
        var action: com.mamadrones.gcs.presentation.mission.MissionPlanAction? = null
        compose.setContent {
            MamaGcsTheme(ThemeMode.DARK) {
                com.mamadrones.gcs.presentation.screens.MissionScreen(
                    VehicleState(),
                    com.mamadrones.gcs.presentation.mission.MissionPlanUiState(
                        loading = false, dirty = false, recoveryCleanupFailed = true),
                    onAction = { action = it })
            }
        }
        compose.onNodeWithTag("mission-save").assertIsDisplayed().assertIsEnabled().performClick()
        compose.runOnIdle { org.junit.Assert.assertEquals(
            com.mamadrones.gcs.presentation.mission.MissionPlanAction.Save, action) }
    }

    private fun capture(name: String) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = requireNotNull(context.getExternalFilesDir("qa")).apply { mkdirs() }
        val file = File(directory, "$name-${context.resources.configuration.screenWidthDp}.png")
        compose.awaitScreenshotFrame(compose.activity.window.decorView)
        // Native surfaces/window transitions can briefly make the system capture unavailable.
        var screenshot: Bitmap? = null
        val stability = StationScreenshotStability()
        compose.waitUntil(10_000) {
            screenshot = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
            screenshot?.let {
                if (stability.accepts(it, compose.activity.window.decorView)) true
                else { it.recycle(); screenshot = null; false }
            } ?: false
        }
        val captured = requireNotNull(screenshot)
        try {
            file.outputStream().use { output -> captured.compress(Bitmap.CompressFormat.PNG, 100, output) }
        } finally {
            captured.recycle()
        }
    }
    private fun captureWithAppSystemBars(name: String) {
        val window = compose.activity.window
        val decor = window.decorView
        val statusBars = WindowInsetsCompat.Type.statusBars()
        val wasVisible = ViewCompat.getRootWindowInsets(decor)?.isVisible(statusBars) == true
        try {
            // MainActivity hides system bars; match it without changing the fixture globally.
            compose.runOnUiThread { WindowCompat.getInsetsController(window, decor).hide(statusBars) }
            compose.waitUntil(10_000) {
                ViewCompat.getRootWindowInsets(decor)?.isVisible(statusBars) == false
            }
            capture(name)
        } finally {
            if (wasVisible) compose.runOnUiThread {
                WindowCompat.getInsetsController(window, decor).show(statusBars)
            }
        }
    }
    private fun launch(vehicle: VehicleState = VehicleState()) {
        compose.setContent {
            var theme by remember { mutableStateOf(ThemeMode.DARK) }
            MamaGcsTheme(theme) {
                MamaGcsApp(vehicle, startRoute = "dashboard", settings = SettingsUiState(AppPreferences(theme), loading = false), onThemeSelected = { theme = it })
            }
        }
    }
    @Test fun connectedTelemetryDoesNotEnableCommands() {
        // Fixture only: it does not open a socket or send a vehicle command.
        launch(VehicleState(systemId = 1, componentId = 1, connectionStatus = VehicleConnectionState.CONNECTED,
            mode = "MANUAL", armed = false, speedMetersPerSecond = 0.0, headingDegrees = 352.4,
            position = GlobalPositionState(-35.3632621, 149.1652374, 584.1),
            gps = GpsState(fix = GpsFix.RTK_FIXED, satellites = 10, hdop = 1.2),
            battery = BatteryState(percentage = 100)))
        compose.onNodeWithText("Connected", substring = true).assertIsDisplayed()
        compose.assertMonitoringOnlySafety()
        capture("operate-connected-fixture")
        compose.openWorkspace("control")
        compose.onNodeWithText("Forward").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Arm", substring = false).assertIsNotEnabled()
    }

    @Test fun initialDashboardDoesNotEnableStop() {
        launch()
        compose.onNodeWithText("Disconnected", substring = true).assertIsDisplayed()
        compose.assertMonitoringOnlySafety()
        compose.onNodeWithTag("operation-map").assertIsDisplayed()
        compose.onNodeWithTag("rover-speed-monitor").assertIsDisplayed()
        compose.onNodeWithTag("rover-speed-status").assertTextEquals("SPEED UNAVAILABLE")
        capture("dashboard-dark")
        compose.onNodeWithTag("station-menu").assertIsDisplayed()
    }
    @Test fun secondaryScreensAndThemeAreReachable() {
        launch()
        val destinations = listOf("health" to "Robot health", "admin" to "Device accounts and local access history")
        destinations.forEach { (route, heading) ->
            compose.openWorkspace(route)
            compose.onNodeWithText(heading).assertIsDisplayed()
        }
        compose.openWorkspace("mission")
        compose.openMissionFiles()
        compose.onNodeWithText("Import route file").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Export GPX").performScrollTo().assertIsDisplayed()
        // The hint is inside a lazy-list item; first bring the item into the viewport.
        compose.onNodeWithTag("mission-editor").performScrollToNode(hasText("Tap a numbered point to edit it", substring = true))
        compose.onNodeWithText("Tap a numbered point to edit it", substring = true).performScrollTo().assertIsDisplayed()
        compose.openWorkspace("general")
        compose.onNodeWithText("Light").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodes(hasText("Light") and isSelected()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Light").assertIsSelected()
        captureWithAppSystemBars("settings-light")
        compose.onNodeWithText("Dark").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodes(hasText("Dark") and isSelected()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Dark").assertIsSelected()
    }
    @Test fun primaryScreensRemainNonOperational() {
        launch()
        compose.openWorkspace("map")
        compose.onNodeWithTag("map-center").assertIsNotEnabled()
        compose.assertMonitoringOnlySafety()
        capture("map-dark")
        compose.openWorkspace("control")
        compose.onNodeWithText("Forward").performScrollTo().assertIsNotEnabled()
        capture("drive-dark")
        compose.onNodeWithTag("drive-safety-details").performScrollTo().performClick()
        compose.onNodeWithText("DRIVE SAFETY GATE").performScrollTo().assertIsDisplayed()
        compose.openWorkspace("mission")
        compose.onNodeWithTag("mission-editor").performScrollToNode(hasText("Start mission"))
        compose.onNodeWithText("Start mission").assertIsNotEnabled()
    }
}
