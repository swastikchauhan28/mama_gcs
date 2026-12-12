package com.mamadrones.gcs

import android.app.ActivityManager
import android.content.Context
import android.os.SystemClock
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.mamadrones.gcs.data.mavlink.MavlinkChecksum
import com.mamadrones.gcs.data.mavlink.MavlinkMessageRouter
import com.mamadrones.gcs.data.mavlink.MavlinkParser
import com.mamadrones.gcs.data.mavlink.MavlinkSession
import com.mamadrones.gcs.data.mavlink.MavlinkSessionFactory
import com.mamadrones.gcs.data.repository.VehicleRepositoryImpl
import com.mamadrones.gcs.data.transport.ConnectionKeepaliveService
import com.mamadrones.gcs.data.transport.TelemetryLinkGate
import com.mamadrones.gcs.domain.model.TransportStatus
import com.mamadrones.gcs.presentation.screens.TcpTelemetryViewModel
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Real TCP ViewModel, parser and Android service; the server and MAVLink feed are synthetic/local. */
class TcpBackgroundContinuityTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun tcpSessionSurvivesBackgroundAndManualDisconnectStopsIt() {
        val repository = VehicleRepositoryImpl()
        val store = ViewModelStore()
        val appContext = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val accepted = CountDownLatch(1)
        val executor = Executors.newSingleThreadExecutor()
        lateinit var vm: TcpTelemetryViewModel

        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { listener ->
            val peerClosed = executor.submit<Boolean> {
                listener.accept().use { socket ->
                    socket.soTimeout = 10_000
                    socket.getOutputStream().write(heartbeat())
                    socket.getOutputStream().flush()
                    accepted.countDown()
                    socket.getInputStream().read() == -1
                }
            }
            try {
                compose.runOnIdle {
                    vm = ViewModelProvider(store, object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T =
                            TcpTelemetryViewModel(
                                MavlinkSessionFactory { transport, scope ->
                                    MavlinkSession(transport, MavlinkParser(),
                                        MavlinkMessageRouter(repository), repository, scope = scope)
                                },
                                TelemetryLinkGate(), repository, appContext,
                            ) as T
                    })[TcpTelemetryViewModel::class.java]
                    vm.host("127.0.0.1")
                    vm.port(listener.localPort.toString())
                    vm.connect()
                }

                assertTrue("Local TCP peer did not accept the session", accepted.await(8, TimeUnit.SECONDS))
                awaitCondition {
                    vm.state.value.active && vm.state.value.connection.status == TransportStatus.OPEN &&
                        repository.vehicleState.value.connected
                }
                assertTrue("TCP keepalive service did not start", serviceRunning(appContext))

                compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
                awaitCondition {
                    vm.state.value.active && vm.state.value.connection.status == TransportStatus.OPEN &&
                        serviceRunning(appContext)
                }
                assertTrue("TCP socket closed merely because the app entered background", !peerClosed.isDone)

                compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
                compose.runOnIdle { vm.disconnect() }
                awaitCondition { !vm.state.value.active && !serviceRunning(appContext) }
                assertTrue("Peer socket did not close after manual Disconnect", peerClosed.get(8, TimeUnit.SECONDS))
                assertEquals(TransportStatus.DISCONNECTED, vm.state.value.connection.status)
            } finally {
                compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
                runCatching { compose.runOnIdle { vm.disconnect() } }
                store.clear()
                executor.shutdownNow()
            }
        }
    }

    private fun serviceRunning(context: Context): Boolean =
        context.getSystemService(ActivityManager::class.java)
            .getRunningServices(Int.MAX_VALUE)
            .any { it.service.className == ConnectionKeepaliveService::class.java.name }

    private fun awaitCondition(condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 8_000
        while (!condition() && SystemClock.elapsedRealtime() < deadline) Thread.sleep(40)
        assertTrue("Timed out waiting for synthetic TCP lifecycle stage", condition())
    }

    private fun heartbeat(): ByteArray {
        val payload = byteArrayOf(0, 0, 0, 0, 10, 3, 0, 4, 3)
        val body = byteArrayOf(0xfd.toByte(), 9, 0, 0, 7, 42, 1, 0, 0, 0) + payload
        val crc = MavlinkChecksum.calculate(body.copyOfRange(1, body.size), 50)
        return body + byteArrayOf(crc.toByte(), (crc shr 8).toByte())
    }
}
