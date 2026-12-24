package com.mamadrones.gcs.data.rtk

/** What the caster screen may use of the rover connection. */
interface RoverCorrectionLink {
    /** A position sentence from fresh rover telemetry, or null when there is none to send. */
    fun positionSentence(): String?

    /** True only when the frame was handed to the rover connection. */
    fun sendCorrection(token: String, frame: ByteArray): Boolean

    /** The rover's reason for refusing corrections, if it gave one. */
    fun correctionRefusal(): String?
}
