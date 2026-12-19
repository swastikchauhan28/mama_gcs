package com.mamadrones.gcs.data.transport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SyntheticControlLossReviewTest {
    @Test fun bridgeAckAndSoftwareNeutralAreNotPhysicalConfirmation() {
        val result = reviewSyntheticControlLoss(SyntheticControlObservation(
            ReportedMode.MANUAL, ReportedSource.APP_ONLY, appLinkOpen = false,
            acceptedAck = true, stopEvidence = StopEvidence.SOFTWARE_NEUTRAL,
        ))
        assertEquals(LossConclusion.MANUAL_WATCHDOG_ONLY, result.lossConclusion)
        assertFalse(result.ackConfirmsActiveState)
    }

    @Test fun rcStickMovementCannotBeClaimedAsTakeoverInAppOnly() {
        val result = reviewSyntheticControlLoss(SyntheticControlObservation(
            ReportedMode.MANUAL, ReportedSource.APP_ONLY, appLinkOpen = true,
            rcSticksMoved = true,
        ))
        assertEquals(RcConclusion.RC_STICKS_IGNORED_IN_APP_ONLY, result.rcConclusion)
    }

    @Test fun autoSourceStickOverrideRemainsOnlyBuilderReported() {
        val result = reviewSyntheticControlLoss(SyntheticControlObservation(
            ReportedMode.MANUAL, ReportedSource.AUTO, appLinkOpen = true,
            rcSticksMoved = true,
        ))
        assertEquals(RcConclusion.AUTO_OVERRIDE_REPORTED_ONLY, result.rcConclusion)
        assertFalse(result.ackConfirmsActiveState)
    }

    @Test fun autonomousAndGuidedModesMayContinueAfterAppLinkLoss() {
        listOf(ReportedMode.AUTO_GPS, ReportedMode.AUTO_DEPTH, ReportedMode.GUIDED).forEach { mode ->
            val result = reviewSyntheticControlLoss(SyntheticControlObservation(
                mode, ReportedSource.APP_ONLY, appLinkOpen = false,
                acceptedAck = true, stopEvidence = StopEvidence.SOFTWARE_NEUTRAL,
            ))
            assertEquals(mode.name, LossConclusion.AUTONOMOUS_MAY_CONTINUE, result.lossConclusion)
        }
    }

    @Test fun onlyAMotorMeasurementCanSupportAStopClaimInThisFixture() {
        val unknown = reviewSyntheticControlLoss(SyntheticControlObservation(
            ReportedMode.UNKNOWN, ReportedSource.UNKNOWN, appLinkOpen = false,
        ))
        assertEquals(LossConclusion.STOP_UNVERIFIED, unknown.lossConclusion)
        assertEquals(RcConclusion.RC_TAKEOVER_UNVERIFIED, unknown.rcConclusion)

        val measured = reviewSyntheticControlLoss(SyntheticControlObservation(
            ReportedMode.GUIDED, ReportedSource.APP_ONLY, appLinkOpen = false,
            stopEvidence = StopEvidence.MEASURED_MOTOR_OUTPUT,
        ))
        assertEquals(LossConclusion.MOTOR_STOP_MEASURED_IN_FIXTURE, measured.lossConclusion)
    }
}
