package com.mamadrones.gcs.data.transport.bluetooth

import com.mamadrones.gcs.data.transport.VehicleTransport
import kotlinx.coroutines.flow.StateFlow

/** BLE discovery, selected-device connection and receive state owned by one ViewModel. */
interface BleConnectionBackend : VehicleTransport {
    val scanState: StateFlow<BleScanState>
    val state: StateFlow<BleMavlinkState>

    fun supportsBle(): Boolean
    fun startScan()
    fun stopScan()
    fun permissionDenied()
    fun hasDevice(deviceKey: String): Boolean
    suspend fun connect(deviceKey: String, advertisedName: String)
    suspend fun subscribe(selection: BleReceiveSelection)
    fun close(reason: String)
}
