package com.mamadrones.gcs

import android.app.ActivityManager
import android.content.Context
import android.os.SystemClock
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.mamadrones.gcs.data.local.datastore.BleStabilityHistory
import com.mamadrones.gcs.data.local.datastore.BleStabilityRun
import com.mamadrones.gcs.data.mavlink.MavlinkSessionFactory
import com.mamadrones.gcs.data.transport.ConnectionKeepaliveService
import com.mamadrones.gcs.data.transport.TelemetryLinkGate
import com.mamadrones.gcs.data.transport.bluetooth.BleConnectionBackend
import com.mamadrones.gcs.data.transport.bluetooth.BleMavlinkState
import com.mamadrones.gcs.data.transport.bluetooth.BleNotifyCharacteristic
import com.mamadrones.gcs.data.transport.bluetooth.BleReceiveSelection
import com.mamadrones.gcs.data.transport.bluetooth.BleScanState
import com.mamadrones.gcs.domain.model.ConnectionState
import com.mamadrones.gcs.domain.model.TelemetryLinkKind
import com.mamadrones.gcs.domain.model.TransportStatus
import com.mamadrones.gcs.presentation.screens.VescBluetoothDiscoveryViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Exercises the real BLE ViewModel/service lifecycle with a fake backend and no Bluetooth radio. */
class BleBackgroundContinuityTest {
    @get:Rule val compose = createAndroidComposeRule<FixtureTestActivity>()

    @Test fun bleSessionSurvivesBackgroundAndManualDisconnectStopsIt() {
        val backend = FakeBleBackend()
        val history = FakeBleStabilityHistory()
        val appContext = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val store = ViewModelStore()
        lateinit var model: VescBluetoothDiscoveryViewModel

        compose.runOnIdle {
            model = ViewModelProvider(store, object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    VescBluetoothDiscoveryViewModel(
                        appContext,
                        MavlinkSessionFactory { _, _ -> error("Receive is not started by this lifecycle test") },
                        TelemetryLinkGate(), backend, history,
                    ) as T
            })[VescBluetoothDiscoveryViewModel::class.java]
            model.connectGatt("synthetic-device", "Synthetic BLE peer")
        }

        try {
            awaitCondition {
                history.recoverCalls.get() == 1 && model.state.value.stabilityHistoryReady
            }
            awaitCondition {
                model.state.value.gattConnected &&
                    backend.connectionState.value.status == TransportStatus.OPEN &&
                    serviceRunning(appContext)
            }
            assertEquals("Synthetic BLE peer", model.state.value.selectedDeviceName)

            val stopScanCallsBeforeBackground = backend.stopScanCalls
            compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
            awaitCondition {
                model.state.value.gattConnected && backend.state.value.connected &&
                    backend.connectionState.value.status == TransportStatus.OPEN &&
                    backend.stopScanCalls > stopScanCallsBeforeBackground &&
                    serviceRunning(appContext)
            }
            assertEquals("Backgrounding closed the synthetic GATT session", 0, backend.closeCalls)

            compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
            compose.runOnIdle { model.disconnectGatt() }
            awaitCondition {
                !model.state.value.gattConnected && !model.state.value.closing &&
                    backend.closeCalls > 0 && !serviceRunning(appContext)
            }
            assertEquals(TransportStatus.DISCONNECTED, backend.connectionState.value.status)
        } finally {
            compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
            runCatching { compose.runOnIdle { model.disconnectGatt() } }
            compose.runOnIdle { store.clear() }
        }
    }

    private fun serviceRunning(context: Context): Boolean =
        context.getSystemService(ActivityManager::class.java)
            .getRunningServices(Int.MAX_VALUE)
            .any { it.service.className == ConnectionKeepaliveService::class.java.name }

    private fun awaitCondition(condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 8_000
        while (!condition() && SystemClock.elapsedRealtime() < deadline) Thread.sleep(40)
        assertTrue("Timed out waiting for synthetic BLE lifecycle stage", condition())
    }
}

private class FakeBleBackend : BleConnectionBackend {
    private val mutableScanState = MutableStateFlow(BleScanState())
    private val mutableState = MutableStateFlow(BleMavlinkState())
    private val mutableConnectionState = MutableStateFlow(ConnectionState())
    override val scanState = mutableScanState.asStateFlow()
    override val state = mutableState.asStateFlow()
    override val connectionState = mutableConnectionState.asStateFlow()
    override val linkKind = TelemetryLinkKind.BLE
    var stopScanCalls = 0
        private set
    var closeCalls = 0
        private set

    override fun supportsBle() = true
    override fun startScan() { mutableScanState.value = BleScanState(scanning = true) }
    override fun stopScan() {
        stopScanCalls++
        mutableScanState.value = mutableScanState.value.copy(scanning = false, finished = true)
    }
    override fun permissionDenied() { mutableScanState.value = BleScanState(error = "Synthetic permission denial") }
    override fun hasDevice(deviceKey: String) = deviceKey == "synthetic-device"

    override suspend fun connect(deviceKey: String, advertisedName: String) {
        check(deviceKey == "synthetic-device")
        mutableState.value = BleMavlinkState(
            deviceName = advertisedName,
            connected = true,
            successfulConnections = 1,
            connectedAtEpochMillis = System.currentTimeMillis(),
            connectedAtElapsedMillis = SystemClock.elapsedRealtime(),
            characteristics = listOf(BleNotifyCharacteristic("service", "notify", false)),
        )
        mutableConnectionState.value = ConnectionState(TransportStatus.OPEN, "Synthetic GATT connected")
    }

    override suspend fun subscribe(selection: BleReceiveSelection) = error("Receive is outside this test")
    override suspend fun connect() = check(state.value.connected)
    override suspend fun disconnect() = close("Disconnected manually")
    override suspend fun send(data: ByteArray): Nothing = error("BLE transmit is disabled")
    override fun receive(): Flow<ByteArray> = emptyFlow()
    override fun close(reason: String) {
        closeCalls++
        mutableState.value = mutableState.value.copy(
            connected = false,
            connecting = false,
            subscribing = false,
            receivingFrom = null,
            connectedAtElapsedMillis = null,
            connectedAtEpochMillis = null,
            lastDisconnectReason = reason,
        )
        mutableConnectionState.value = ConnectionState(TransportStatus.DISCONNECTED, reason)
    }
}

private class FakeBleStabilityHistory : BleStabilityHistory {
    override val runs: Flow<List<BleStabilityRun>> = flowOf(emptyList())
    val recoverCalls = AtomicInteger()

    override suspend fun beginRun(startedAtEpochMillis: Long) = Unit
    override suspend fun finishRun(run: BleStabilityRun) = Unit
    override suspend fun recoverInterruptedRun(nowEpochMillis: Long) { recoverCalls.incrementAndGet() }
}
