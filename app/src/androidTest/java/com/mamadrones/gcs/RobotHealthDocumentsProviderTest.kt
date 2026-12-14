package com.mamadrones.gcs

import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.mamadrones.gcs.core.health.HealthKind
import com.mamadrones.gcs.core.health.HealthStatus
import com.mamadrones.gcs.core.health.RobotHealthSnapshot
import com.mamadrones.gcs.core.health.StoredHealthEvent
import com.mamadrones.gcs.domain.model.VehicleState
import com.mamadrones.gcs.presentation.dashboard.HealthHistoryUiState
import com.mamadrones.gcs.presentation.screens.RobotHealthScreen
import com.mamadrones.gcs.presentation.theme.MamaGcsTheme
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Uses the real local Downloads Documents provider; only the generated synthetic file is removed. */
class RobotHealthDocumentsProviderTest {
    @get:Rule val compose = createAndroidComposeRule<FixtureTestActivity>()
    private val automation get() = InstrumentationRegistry.getInstrumentation().uiAutomation

    @Test fun realPickerCancellationThenConfirmedExportWritesFixedCsv() {
        val name = "mama_health_export_qa_${UUID.randomUUID().toString().replace("-", "")}.csv"
        val path = downloadPath(name)
        val expected = "first_utc,last_utc,category,state,count\r\n" +
            "2023-11-14T22:13:20Z,2023-11-14T22:13:21Z,GPS / RTK,RTK float,3\r\n"
        var safeToDelete = false
        try {
            assertEquals("Test filename already exists", "", shell("test -e $path && echo exists"))
            safeToDelete = true
            val row = StoredHealthEvent(HealthKind.GPS, HealthStatus.RTK_FLOAT,
                1_700_000_000_000L, 1_700_000_001_000L, 3)
            compose.setContent {
                MamaGcsTheme {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        RobotHealthScreen(RobotHealthSnapshot(), VehicleState(), Modifier.safeDrawingPadding(),
                            HealthHistoryUiState(listOf(row), loading = false))
                    }
                }
            }
            compose.onNodeWithText("History").performClick()
            compose.onNodeWithText("Export CSV").performClick()
            compose.onNodeWithText("Export health history?").assertIsDisplayed()
            compose.onNodeWithText("Choose destination").performClick()
            awaitNative { it.packageName?.toString()?.endsWith("documentsui") == true }
            cancelNativePicker()
            compose.onNodeWithText("Export CSV").assertIsDisplayed()
            assertEquals("Cancelled picker must not create a file", "", shell("test -e $path && echo exists"))

            compose.onNodeWithText("Export CSV").performClick()
            compose.onNodeWithText("Export health history?").assertIsDisplayed()
            compose.onNodeWithText("Choose destination").performClick()
            awaitNative { it.packageName?.toString()?.endsWith("documentsui") == true }
            clickNative { it.contentDescription?.toString() == "Show roots" }
            clickNative { it.text?.toString() == "Downloads" }
            awaitCondition("CSV filename field") {
                find(automation.rootInActiveWindow) {
                    it.className?.toString() == "android.widget.EditText" &&
                        it.text?.toString()?.contains("mama-rover-health-history") == true
                } != null
            }
            val field = requireNotNull(find(automation.rootInActiveWindow) {
                it.className?.toString() == "android.widget.EditText" &&
                    it.text?.toString()?.contains("mama-rover-health-history") == true
            })
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, name)
            }
            assertTrue("DocumentsUI accepted the unique filename", field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args))
            awaitNative { it.className?.toString() == "android.widget.EditText" && it.text?.toString() == name }
            clickNative { it.text?.toString()?.equals("Save", ignoreCase = true) == true }
            awaitCondition("Mama GCS after document save") {
                automation.rootInActiveWindow?.packageName?.toString() == "com.mamadrones.gcs"
            }
            compose.onNodeWithText("History exported. Protect the selected file.").assertIsDisplayed()
            awaitCondition("exact synthetic CSV in Downloads") { shell("cat $path 2>/dev/null") == expected.trim() }
            assertEquals(expected.trim(), shell("cat $path"))
        } finally {
            if (safeToDelete) {
                shell("rm -f $path")
                assertEquals("Unique test CSV must be removed", "", shell("test -e $path && echo exists"))
            }
        }
    }

    private fun downloadPath(name: String): String {
        require(Regex("mama_health_export_qa_[a-f0-9]{32}\\.csv").matches(name))
        return "/sdcard/Download/$name"
    }

    private fun clickNative(predicate: (AccessibilityNodeInfo) -> Boolean) {
        awaitCondition("accepted document picker click") {
            val match = find(automation.rootInActiveWindow) { predicate(it) && clickableAncestor(it) != null }
            match?.let { clickableAncestor(it)?.performAction(AccessibilityNodeInfo.ACTION_CLICK) } == true
        }
    }

    private fun awaitNative(predicate: (AccessibilityNodeInfo) -> Boolean) {
        awaitCondition("document picker control") { find(automation.rootInActiveWindow, predicate) != null }
    }

    private fun cancelNativePicker() {
        // Android can consume the first Back to close its keyboard; never Back out of the app.
        repeat(2) {
            shell("input keyevent 4")
            val deadline = SystemClock.uptimeMillis() + 2_000
            while (SystemClock.uptimeMillis() < deadline) {
                if (automation.rootInActiveWindow?.packageName?.toString() == "com.mamadrones.gcs") return
                SystemClock.sleep(100)
            }
        }
        awaitCondition("Mama GCS after picker cancellation") {
            automation.rootInActiveWindow?.packageName?.toString() == "com.mamadrones.gcs"
        }
    }

    private fun clickableAncestor(start: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var node: AccessibilityNodeInfo? = start
        while (node != null && !node.isClickable) node = node.parent
        return node?.takeIf { it.isEnabled }
    }

    private fun find(node: AccessibilityNodeInfo?, predicate: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isVisibleToUser && predicate(node)) return node
        for (index in 0 until node.childCount) find(node.getChild(index), predicate)?.let { return it }
        return null
    }

    private fun awaitCondition(description: String, predicate: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 15_000
        while (SystemClock.uptimeMillis() < deadline) {
            if (predicate()) return
            SystemClock.sleep(100)
        }
        throw AssertionError("Timed out waiting for $description; foreground=${automation.rootInActiveWindow?.packageName}")
    }

    private fun shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(command))
            .bufferedReader().use { it.readText().trim() }
}
