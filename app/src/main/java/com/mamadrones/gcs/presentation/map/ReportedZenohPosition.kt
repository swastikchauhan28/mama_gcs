package com.mamadrones.gcs.presentation.map

/** Display-only point from the Zenoh report. GPS source age and rover identity are unverified. */
data class ReportedZenohPosition(val latitude: Double, val longitude: Double)
