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
import com.mamadrones.gcs.data.transport.DefaultUdpTransportFactory
import com.mamadrones.gcs.data.transport.TelemetryLinkGate
import com.mamadrones.gcs.data.transport.TransportConnectionManager
import com.mamadrones.gcs.data.transport.udp.UdpTransport
import com.mamadrones.gcs.domain.model.AccessSetupState
import com.mamadrones.gcs.domain.model.AccessState
import com.mamadrones.gcs.domain.model.AppPreferences
import com.mamadrones.gcs.domain.model.BasemapStyle
import com.mamadrones.gcs.domain.model.ThemeMode
import com.mamadrones.gcs.domain.model.UdpEndpoint
import com.mamadrones.gcs.domain.model.UserRole
import com.mamadrones.gcs.domain.model.UserSession
import com.mamadrones.gcs.domain.repository.AccessRepository
import com.mamadrones.gcs.domain.repository.SettingsRepository
import com.mamadrones.gcs.domain.usecase.UpdateUdpEndpointUseCase
import com.mamadrones.gcs.presentation.settings.ConnectionViewModel
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Real UDP ViewModel/socket and Android service; only the loopback peer and MAVLink bytes are synthetic. */
class UdpBackgroundContinuityTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun udpSessionSurvivesBackgroundAndManualDisconnectStopsIt() {
        val loopback = InetAddress.getByName("127.0.0.1")
        val repository = VehicleRepositoryImpl()
        val endpoint: UdpEndpoint
        val appContext = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val access = TestAccessRepository()
        val store = ViewModelStore()
        lateinit var vm: ConnectionViewModel

        DatagramSocket(0, loopback).use { peer ->
            peer.soTimeout = 8_000
            endpoint = UdpEndpoint(loopback.hostAddress ?: "127.0.0.1", peer.localPort, 0)
            compose.runOnIdle {
                vm = ViewModelProvider(store, object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T = ConnectionViewModel(
                        TestSettingsRepository(endpoint), UpdateUdpEndpointUseCase(TestSettingsRepository(endpoint)),
                        DefaultUdpTransportFactory(),
                        MavlinkSessionFactory { transport, scope ->
                            MavlinkSession(transport, MavlinkParser(),
                                MavlinkMessageRouter(repository), repository, scope = scope)
                        }, TelemetryLinkGate(), access, appContext,
                    ) as T
                })[ConnectionViewModel::class.java]
            }

            try {
                awaitCondition { vm.state.value.savedEndpoint == endpoint }
                compose.runOnIdle { vm.openSocket() }
                awaitCondition { vm.state.value.session.connection.status == com.mamadrones.gcs.domain.model.TransportStatus.OPEN }
                val socket = activeSocket(vm)
                val localPort = socket.localPort
                assertTrue("UDP socket is not bound", localPort > 0)
                assertTrue("UDP keepalive service did not start", serviceRunning(appContext))

                val frame = heartbeat()
                peer.send(DatagramPacket(frame, frame.size, loopback, localPort))
                awaitCondition {
                    repository.vehicleState.value.connected &&
                        vm.state.value.session.connection.packetStatistics.receivedPackets > 0
                }
                val receivedBeforeBackgroundPacket =
                    vm.state.value.session.connection.packetStatistics.receivedPackets

                compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
                awaitCondition {
                    vm.state.value.session.connection.status == com.mamadrones.gcs.domain.model.TransportStatus.OPEN &&
                        serviceRunning(appContext) && !socket.isClosed
                }
                peer.send(DatagramPacket(frame, frame.size, loopback, localPort))
                awaitCondition {
                    vm.state.value.session.connection.packetStatistics.receivedPackets > receivedBeforeBackgroundPacket
                }

                compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
                compose.runOnIdle { vm.closeSocket() }
                awaitCondition {
                    vm.state.value.session.connection.status == com.mamadrones.gcs.domain.model.TransportStatus.DISCONNECTED &&
                        !serviceRunning(appContext) && socket.isClosed
                }
                assertTrue("UDP socket remained open after manual Disconnect", socket.isClosed)
            } finally {
                compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
                runCatching { compose.runOnIdle { vm.closeSocket() } }
                compose.runOnIdle { store.clear() }
            }
        }
    }

    private fun activeSocket(model: ConnectionViewModel): DatagramSocket {
        val manager = field(model, "manager") as TransportConnectionManager
        val transport = field(manager, "activeTransport") as UdpTransport
        return field(transport, "socket") as DatagramSocket
    }

    private fun field(target: Any, name: String): Any =
        target.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(target)

    private fun serviceRunning(context: Context): Boolean =
        context.getSystemService(ActivityManager::class.java)
            .getRunningServices(Int.MAX_VALUE)
            .any { it.service.className == ConnectionKeepaliveService::class.java.name }

    private fun awaitCondition(condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 8_000
        while (!condition() && SystemClock.elapsedRealtime() < deadline) Thread.sleep(40)
        assertTrue("Timed out waiting for synthetic UDP lifecycle stage", condition())
    }

    private fun heartbeat(): ByteArray {
        val payload = byteArrayOf(0, 0, 0, 0, 10, 3, 0, 4, 3)
        val body = byteArrayOf(0xfd.toByte(), 9, 0, 0, 7, 42, 1, 0, 0, 0) + payload
        val crc = MavlinkChecksum.calculate(body.copyOfRange(1, body.size), 50)
        return body + byteArrayOf(crc.toByte(), (crc shr 8).toByte())
    }
}

private class TestSettingsRepository(endpoint: UdpEndpoint) : SettingsRepository {
    override val preferences = flowOf(AppPreferences(udpEndpoint = endpoint))
    override suspend fun setTheme(theme: ThemeMode) = Unit
    override suspend fun setBasemap(basemap: BasemapStyle) = Unit
    override suspend fun setUdpEndpoint(endpoint: UdpEndpoint?) = Unit
}

private class TestAccessRepository : AccessRepository {
    private val mutableState = MutableStateFlow(AccessState(setup = AccessSetupState.ADMIN_REQUIRED))
    override val state: StateFlow<AccessState> = mutableState.asStateFlow()
    override suspend fun initializeAdministrator(username: String, password: CharArray) = Unit
    override suspend fun signIn(username: String, password: CharArray) = Unit
    override suspend fun signOut() = Unit
    override suspend fun refreshSession() = Unit
    override suspend fun changePassword(actor: UserSession, currentPassword: CharArray, newPassword: CharArray) = Unit
    override suspend fun createAccount(actor: UserSession, username: String, password: CharArray, role: UserRole) = Unit
    override suspend fun setAccountEnabled(actor: UserSession, accountId: String, enabled: Boolean) = Unit
    override suspend fun recordEndpointChangeRequest(actor: UserSession, endpoint: UdpEndpoint?): Boolean = false
    override fun clearMessage() = Unit
}
