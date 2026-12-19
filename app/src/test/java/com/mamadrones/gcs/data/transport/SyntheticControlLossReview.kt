package com.mamadrones.gcs.data.transport

/** Builder-reported cases for offline review. These types are absent from production source. */
internal enum class ReportedMode { UNKNOWN, DISARMED, MANUAL, AUTO_GPS, AUTO_DEPTH, GUIDED }
internal enum class ReportedSource { UNKNOWN, AUTO, APP_ONLY, R12_ONLY }
internal enum class StopEvidence { NONE, SOFTWARE_NEUTRAL, MEASURED_MOTOR_OUTPUT }
internal enum class LossConclusion {
    LINK_OPEN_NO_STOP_CLAIM,
    MANUAL_WATCHDOG_ONLY,
    AUTONOMOUS_MAY_CONTINUE,
    STOP_UNVERIFIED,
    MOTOR_STOP_MEASURED_IN_FIXTURE,
}
internal enum class RcConclusion {
    RC_STICKS_IGNORED_IN_APP_ONLY,
    AUTO_OVERRIDE_REPORTED_ONLY,
    RC_TAKEOVER_UNVERIFIED,
}

/** No persisted data, rover address, command sender, authenticated state or real motor sample. */
internal data class SyntheticControlObservation(
    val reportedMode: ReportedMode,
    val reportedSource: ReportedSource,
    val appLinkOpen: Boolean,
    val acceptedAck: Boolean = false,
    val rcSticksMoved: Boolean = false,
    val stopEvidence: StopEvidence = StopEvidence.NONE,
)

internal data class SyntheticControlReview(
    val lossConclusion: LossConclusion,
    val rcConclusion: RcConclusion,
    val ackConfirmsActiveState: Boolean,
)

/** Proposed interpretation of the supplied spec, not an installed-rover or safety oracle. */
internal fun reviewSyntheticControlLoss(input: SyntheticControlObservation): SyntheticControlReview {
    val loss = when {
        input.stopEvidence == StopEvidence.MEASURED_MOTOR_OUTPUT ->
            LossConclusion.MOTOR_STOP_MEASURED_IN_FIXTURE
        input.appLinkOpen -> LossConclusion.LINK_OPEN_NO_STOP_CLAIM
        input.reportedMode == ReportedMode.MANUAL -> LossConclusion.MANUAL_WATCHDOG_ONLY
        input.reportedMode in setOf(ReportedMode.AUTO_GPS, ReportedMode.AUTO_DEPTH, ReportedMode.GUIDED) ->
            LossConclusion.AUTONOMOUS_MAY_CONTINUE
        else -> LossConclusion.STOP_UNVERIFIED
    }
    val rc = when {
        input.reportedSource == ReportedSource.APP_ONLY -> RcConclusion.RC_STICKS_IGNORED_IN_APP_ONLY
        input.reportedSource == ReportedSource.AUTO && input.rcSticksMoved ->
            RcConclusion.AUTO_OVERRIDE_REPORTED_ONLY
        else -> RcConclusion.RC_TAKEOVER_UNVERIFIED
    }
    // The builder's ack has no request/session correlation and never confirms a state change.
    return SyntheticControlReview(loss, rc, ackConfirmsActiveState = false)
}
