package com.mamadrones.gcs.data.local.datastore

import kotlinx.coroutines.flow.Flow

/** Persistence boundary for the bounded BLE stability history. */
interface BleStabilityHistory {
    val runs: Flow<List<BleStabilityRun>>
    suspend fun beginRun(startedAtEpochMillis: Long)
    suspend fun finishRun(run: BleStabilityRun)
    suspend fun recoverInterruptedRun(nowEpochMillis: Long = System.currentTimeMillis())
}
