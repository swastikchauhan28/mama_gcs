package com.mamadrones.gcs.presentation.screens

import com.mamadrones.gcs.data.transport.*
import org.junit.Assert.*
import org.junit.Test

class OperatorGuideTest {
    private val plan = listOf(RoverPoint(19.0, 75.0))
    private val connected = RoverBenchStatus(unlocked = true, linkBlock = null, controlOwner = "app_only", mode = 0)
    private val sensors = connected.copy(esp32Ok = true, remoteOk = true, imuOk = true, gpsOk = true)
    private val heading = sensors.copy(progress = RoverProgress(headingReady = true, mission = RoverMissionReport("a", "ready")))
    private val stored = heading.copy(storedMission = RoverMissionPlan("a", 1, 0.35), storedMissionBlock = null, storedRoute = plan)

    private fun reached(bench: RoverBenchStatus, points: List<RoverPoint> = plan) = guideReached(bench, true, points)

    @Test fun eachStepOpensOnlyWhenTheOneBeforeItIsGreen() {
        assertEquals(GuideStep.CONNECT, guideReached(stored, false, plan))
        for (red in listOf(connected.copy(unlocked = false), connected.copy(reportedArmed = true), connected.copy(reportedStop = true),
            connected.copy(controlOwner = "r12_only"), connected.copy(controlOwner = null), connected.copy(linkBlock = RoverBenchBlock.STALE_REPORT)))
            assertEquals(GuideStep.CONNECT, reached(red))
        assertEquals(GuideStep.SENSORS, reached(connected))
        for (red in listOf(sensors.copy(esp32Ok = false), sensors.copy(remoteOk = false), sensors.copy(imuOk = false), sensors.copy(gpsOk = false)))
            assertEquals(GuideStep.SENSORS, reached(red))
        assertEquals(GuideStep.HEADING, reached(sensors))
        assertEquals(GuideStep.PLAN, reached(heading))
        assertEquals(GuideStep.DRIVE, reached(stored))
    }

    @Test fun aPlanChangedAfterTheUploadMustBeUploadedAgain() {
        assertEquals(GuideStep.PLAN, reached(stored, plan + RoverPoint(19.1, 75.0)))
        assertEquals("a mission read back from the rover", GuideStep.DRIVE, reached(stored.copy(storedRoute = null), emptyList()))
    }

    @Test fun theOpenStepStaysWhileThisAppHasTheRoverArmed() {
        val armed = stored.copy(reportedArmed = true, armedHere = true, gpsOk = false)
        assertEquals(GuideStep.SENSORS, reached(armed))
        assertEquals(GuideStep.DRIVE, guideShown(GuideStep.DRIVE, reached(armed), armed))
        val disarmed = stored.copy(gpsOk = false)
        assertEquals(GuideStep.SENSORS, guideShown(GuideStep.DRIVE, reached(disarmed), disarmed))
    }

    @Test fun theBarSaysWhoHasControlAndWhenTheConnectionIsLost() {
        assertEquals("ARMED · Mode: Guided · Control: app", safetyBarText(connected.copy(reportedArmed = true, mode = 4), true))
        assertEquals("DISARMED · Mode: Manual · Control: remote", safetyBarText(connected.copy(controlOwner = "r12_only", mode = 1), true))
        assertEquals("Connection lost", safetyBarText(RoverBenchStatus(linkBlock = RoverBenchBlock.STALE_REPORT), true))
        assertEquals("Not connected to the rover", safetyBarText(connected, false))
    }
}
