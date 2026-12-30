package com.mamadrones.gcs

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.mamadrones.gcs.data.transport.RoverBenchStatus
import com.mamadrones.gcs.data.transport.RoverMissionPlan
import com.mamadrones.gcs.data.transport.RoverMissionReport
import com.mamadrones.gcs.data.transport.RoverPoint
import com.mamadrones.gcs.data.transport.RoverProgress
import com.mamadrones.gcs.data.transport.RoverZenohTelemetryParser
import com.mamadrones.gcs.presentation.components.ScreenBody
import com.mamadrones.gcs.presentation.screens.*
import com.mamadrones.gcs.presentation.theme.MamaGcsTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Synthetic panel states only. No session is opened and nothing is sent. */
class RoverBenchControlUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val calls = mutableListOf<String>()
    private val actions = RoverBenchActions(
        unlock = { calls += "unlock" }, leave = { calls += "leave" }, arm = { calls += "arm" },
        hold = { id, _, _ -> calls += "hold $id" }, release = { id -> calls += "release $id" })

    @Test fun unlockNeedsConfirmationTokenAndAFullHold() {
        val status = mutableStateOf(RoverBenchStatus())
        compose.setContent { MamaGcsTheme { ScreenBody { RoverBenchControlPanel(status.value, actions) } } }
        compose.onNodeWithTag("bench-unlock").performScrollTo().assertIsNotEnabled()
        compose.runOnIdle { status.value = RoverBenchStatus(linkBlock = null) }
        compose.onNodeWithTag("bench-wheels-off").performScrollTo().performClick()
        compose.onNodeWithTag("bench-token").performScrollTo().performTextInput("fixture-token")
        compose.onNodeWithTag("bench-unlock").performScrollTo().performClick()
        compose.runOnIdle { assertFalse("unlock" in calls) }
        compose.onNodeWithTag("bench-unlock").performTouchInput {
            down(center); advanceEventTime(BENCH_UNLOCK_HOLD_MS + 200); up()
        }
        compose.runOnIdle { assertEquals(1, calls.count { it == "unlock" }) }
    }

    @Test fun clearingAnEmergencyStopNeedsConfirmationTokenAndAFullHold() {
        compose.setContent { MamaGcsTheme { ScreenBody { RoverBenchControlPanel(
            RoverBenchStatus(reportedStop = true, clearBlock = null), actions.copy(clearStop = { calls += "clear" })) } } }
        compose.onNodeWithTag("bench-unlock").assertDoesNotExist()
        compose.onNodeWithTag("bench-clear-estop").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("bench-wheels-off").performScrollTo().performClick()
        compose.onNodeWithTag("bench-token").performScrollTo().performTextInput("fixture-token")
        compose.onNodeWithTag("bench-clear-estop").performScrollTo().performTouchInput {
            down(center); advanceEventTime(BENCH_UNLOCK_HOLD_MS + 200); up()
        }
        compose.runOnIdle { assertEquals(1, calls.count { it == "clear" }) }
    }

    @Test fun startingAMissionNeedsAFullHold() {
        val plan = listOf(RoverPoint(19.0, 75.0))
        val ready = RoverBenchStatus(unlocked = true, linkBlock = null, controlOwner = "app_only", esp32Ok = true, remoteOk = true,
            imuOk = true, gpsOk = true, progress = RoverProgress(headingReady = true, mission = RoverMissionReport("a", "ready")),
            storedMission = RoverMissionPlan("a", 1, 0.35), storedMissionBlock = null, storedRoute = plan,
            forMission = true, missionStartBlock = null)
        compose.setContent { MamaGcsTheme { OperatorGuideScreen(ready, actions.copy(startMission = { calls += "start" }), true, "Field", plan, {}) } }
        repeat(4) { compose.onNodeWithTag("guide-next").performScrollTo().performClick() }
        compose.onNodeWithTag("bench-mission-start").performScrollTo().performClick()
        compose.runOnIdle { assertFalse("start" in calls) }
        compose.onNodeWithTag("bench-mission-start").performTouchInput {
            down(center); advanceEventTime(BENCH_UNLOCK_HOLD_MS + 200); up()
        }
        compose.runOnIdle { assertEquals(1, calls.count { it == "start" }) }
    }

    @Test fun travelledDistanceStaysReadableAfterTheTargetEndsAndTheAppLocks() {
        val status = mutableStateOf(RoverBenchStatus(unlocked = true, linkBlock = null, goalRunning = true, travelledM = 7.42))
        compose.setContent { MamaGcsTheme { ScreenBody { RoverBenchControlPanel(status.value, actions) } } }
        compose.onNodeWithTag("bench-travelled").performScrollTo().assertTextEquals("Travelled: about 7.4 m")
        compose.runOnIdle { status.value = RoverBenchStatus(travelledM = 7.42) }
        compose.onNodeWithTag("bench-travelled").performScrollTo()
            .assertTextEquals("Last Go to point: travelled about 7.4 m")
    }

    @Test fun driveHoldsAndReleasesAndIsRemovedWhenLocked() {
        val status = mutableStateOf(RoverBenchStatus(unlocked = true, linkBlock = null, driveBlock = null))
        compose.setContent { MamaGcsTheme { ScreenBody { RoverBenchControlPanel(status.value, actions) } } }
        compose.onNodeWithTag("bench-drive-Forward").performScrollTo().performTouchInput { down(center) }
        compose.runOnIdle { assertEquals(listOf("hold Forward"), calls) }
        compose.runOnIdle { status.value = RoverBenchStatus() }
        compose.runOnIdle { assertTrue("release Forward" in calls) }
        compose.onNodeWithTag("bench-drive-Forward").assertDoesNotExist()
    }

    @Test fun takeoverAndLatchedEsp32StopReportsAreNotRejected() {
        fun sample(mode: Int, estop: Boolean, source: String, faults: String, owner: String) = """{"ts":1.0,"mode":$mode,"armed":false,"estop":$estop,"mode_source":"$source","faults":[$faults],"gps":{"lat":0.0,"lon":0.0,"rtk":0},"vel_mps":0.0,"components":{},"control_owner":"$owner"}""".toByteArray()
        assertEquals("r12_only", RoverZenohTelemetryParser.parse(
            sample(1, false, "sbus_takeover", "", "r12_only"))?.controlOwner)
        val latched = RoverZenohTelemetryParser.parse(
            sample(255, true, "esp32_watchdog", "\"ESP32_USB_LOST_LATCHED\"", "auto"))
        assertNotNull(latched)
        assertTrue(latched!!.base.estop)
        assertEquals("auto", latched.controlOwner)
    }

    @Test fun ownerIsReadOnlyFromTheNamedFieldAndOtherwiseUnknown() {
        fun sample(extra: String) = """{"ts":1.0,"mode":0,"armed":false,"estop":false,"mode_source":"init","faults":[],"gps":{"lat":0.0,"lon":0.0,"rtk":0},"vel_mps":0.0,"components":{}$extra}""".toByteArray()
        val field = "fixture_owner"
        assertEquals("app_only", RoverZenohTelemetryParser.parse(sample(",\"$field\":\"app_only\""), field)?.controlOwner)
        for (extra in listOf("", ",\"$field\":\"other\"", ",\"$field\":1")) {
            val parsed = RoverZenohTelemetryParser.parse(sample(extra), field)
            assertNotNull(parsed)
            assertNull(parsed!!.controlOwner)
        }
        assertNull(RoverZenohTelemetryParser.parse(sample(",\"$field\":\"app_only\""))!!.controlOwner)
    }
}
