package com.mamadrones.gcs.data.transport.bluetooth

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.scopes.ViewModelScoped
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** Production adapter. Scanner and GATT receiver retain their existing Android behavior. */
@ViewModelScoped
class AndroidBleConnectionBackend @Inject constructor(
    @ApplicationContext context: Context,
) : BleConnectionBackend {
    private val scanner = BleDeviceScanner(context)
    private val transport = BleMavlinkTransport(context)

    override val linkKind get() = transport.linkKind
    override val connectionState: StateFlow<com.mamadrones.gcs.domain.model.ConnectionState>
        get() = transport.connectionState
    override val scanState get() = scanner.state
    override val state get() = transport.state

    override fun supportsBle() = scanner.supportsBle()
    override fun startScan() = scanner.start()
    override fun stopScan() = scanner.stop()
    override fun permissionDenied() = scanner.permissionDenied()
    override fun hasDevice(deviceKey: String) = scanner.deviceForKey(deviceKey) != null

    override suspend fun connect(deviceKey: String, advertisedName: String) {
        val device = scanner.deviceForKey(deviceKey)
            ?: error("This scan result expired. Scan again before connecting.")
        transport.connect(device, advertisedName)
    }

    override suspend fun subscribe(selection: BleReceiveSelection) = transport.subscribe(selection)
    override suspend fun connect() = transport.connect()
    override suspend fun disconnect() = transport.disconnect()
    override suspend fun send(data: ByteArray) = transport.send(data)
    override fun receive(): Flow<ByteArray> = transport.receive()
    override fun close(reason: String) = transport.close(reason)
}
