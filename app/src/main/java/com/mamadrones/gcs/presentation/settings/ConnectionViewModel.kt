package com.mamadrones.gcs.presentation.settings

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import android.os.SystemClock
import com.mamadrones.gcs.core.security.AuthorizationPolicy
import com.mamadrones.gcs.data.mavlink.MavlinkSessionFactory
import com.mamadrones.gcs.data.transport.ConnectionKeepaliveService
import com.mamadrones.gcs.data.transport.TransportConnectionManager
import com.mamadrones.gcs.data.transport.TelemetryLinkGate
import com.mamadrones.gcs.data.transport.TransportSessionState
import com.mamadrones.gcs.data.transport.UdpTransportFactory
import com.mamadrones.gcs.domain.model.UdpEndpoint
import com.mamadrones.gcs.domain.model.Permission
import com.mamadrones.gcs.domain.model.UserSession
import com.mamadrones.gcs.domain.repository.AccessRepository
import com.mamadrones.gcs.domain.repository.SettingsRepository
import com.mamadrones.gcs.domain.usecase.UpdateUdpEndpointUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ConnectionUiState(
    val savedEndpoint: UdpEndpoint? = null,
    val remoteHostDraft: String = "",
    val remotePortDraft: String = UdpEndpoint.DEFAULT_PORT.toString(),
    val localPortDraft: String = UdpEndpoint.DEFAULT_PORT.toString(),
    val draftChanged: Boolean = false,
    val saving: Boolean = false,
    val canConfigureEndpoint: Boolean = false,
    val error: String? = null,
    val session: TransportSessionState = TransportSessionState()
)

@HiltViewModel
class ConnectionViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val updateUdpEndpoint: UpdateUdpEndpointUseCase,
    factory: UdpTransportFactory,
    mavlinkSessionFactory: MavlinkSessionFactory,
    linkGate: TelemetryLinkGate,
    private val accessRepository: AccessRepository,
    @ApplicationContext private val appContext: Context,
) : ViewModel(), DefaultLifecycleObserver {
    private val keepaliveOwner = "udp-${java.util.UUID.randomUUID()}"
    private val authorizationPolicy = AuthorizationPolicy()
    private val manager = TransportConnectionManager(factory, mavlinkSessionFactory, viewModelScope, linkGate)
    private val mutableState = MutableStateFlow(ConnectionUiState())
    val state = mutableState.asStateFlow()

    init {
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
        viewModelScope.launch {
            settingsRepository.preferences.collect { preferences ->
                mutableState.update { current ->
                    val endpoint = preferences.udpEndpoint
                    // A delayed initial DataStore emission must not erase an endpoint the user is
                    // editing or one whose local write is still in flight.
                    if (current.draftChanged || current.saving) current
                    else current.copy(
                        savedEndpoint = endpoint,
                        remoteHostDraft = endpoint?.remoteHost.orEmpty(),
                        remotePortDraft = (endpoint?.remotePort ?: UdpEndpoint.DEFAULT_PORT).toString(),
                        localPortDraft = (endpoint?.localPort ?: UdpEndpoint.DEFAULT_PORT).toString()
                    )
                }
            }
        }
        viewModelScope.launch {
            manager.state.collect { session -> mutableState.update { it.copy(session = session) } }
        }
        viewModelScope.launch {
            accessRepository.state.collect { access ->
                mutableState.update { it.copy(canConfigureEndpoint = authorizationPolicy.allows(
                    access.session, Permission.CONFIGURE, SystemClock.elapsedRealtime(),
                )) }
            }
        }
    }

    fun updateRemoteHost(value: String) = updateDraft { it.copy(remoteHostDraft = value, draftChanged = true, error = null) }
    fun updateRemotePort(value: String) = updateDraft { it.copy(remotePortDraft = value, draftChanged = true, error = null) }
    fun updateLocalPort(value: String) = updateDraft { it.copy(localPortDraft = value, draftChanged = true, error = null) }

    fun saveEndpoint() {
        if (mutableState.value.saving) return
        if (!hasConfigurationPermission()) return
        val endpoint = draftEndpoint() ?: return
        // Only expose a new peer after authorization, audit and persistence have succeeded.
        mutableState.update {
            it.copy(saving = true, error = null)
        }
        viewModelScope.launch {
            try {
                val actor = accessRepository.state.value.session
                if (actor == null || !accessRepository.recordEndpointChangeRequest(actor, endpoint)) {
                    mutableState.update {
                        it.copy(error = "Endpoint change was not saved because its admin audit record could not be written.")
                    }
                    return@launch
                }
                if (!hasConfigurationPermission(actor)) return@launch
                updateUdpEndpoint(endpoint)
                mutableState.update { it.copy(savedEndpoint = endpoint, draftChanged = false) }
            } catch (_: IOException) {
                mutableState.update {
                    it.copy(error = "The UDP endpoint could not be saved.")
                }
            } finally {
                mutableState.update { it.copy(saving = false) }
            }
        }
    }

    fun openSocket() {
        if (mutableState.value.saving) return
        val endpoint = mutableState.value.savedEndpoint ?: run {
            mutableState.update { it.copy(error = "Save a UDP endpoint before opening a socket.") }
            return
        }
        viewModelScope.launch {
            try {
                mutableState.update { it.copy(error = null) }
                ConnectionKeepaliveService.start(appContext, keepaliveOwner)
                manager.connect(endpoint)
            } catch (error: Exception) {
                ConnectionKeepaliveService.stop(appContext, keepaliveOwner)
                mutableState.update { it.copy(error = error.message ?: "The UDP socket could not be opened.") }
            }
        }
    }

    fun closeSocket() = viewModelScope.launch {
        manager.disconnect()
        ConnectionKeepaliveService.stop(appContext, keepaliveOwner)
    }

    fun clearEndpoint() = viewModelScope.launch {
        if (mutableState.value.saving) return@launch
        if (!hasConfigurationPermission()) return@launch
        mutableState.update { it.copy(saving = true, error = null) }
        try {
            val actor = accessRepository.state.value.session
            if (actor == null || !accessRepository.recordEndpointChangeRequest(actor, null)) {
                mutableState.update { it.copy(error = "Endpoint was not cleared because its admin audit record could not be written.") }
                return@launch
            }
            if (!hasConfigurationPermission(actor)) return@launch
            manager.disconnect()
            ConnectionKeepaliveService.stop(appContext, keepaliveOwner)
            updateUdpEndpoint(null)
            mutableState.update {
                it.copy(
                    savedEndpoint = null,
                    remoteHostDraft = "",
                    remotePortDraft = UdpEndpoint.DEFAULT_PORT.toString(),
                    localPortDraft = UdpEndpoint.DEFAULT_PORT.toString(),
                    draftChanged = false,
                    error = null
                )
            }
        } catch (_: IOException) {
            mutableState.update { it.copy(error = "The UDP endpoint could not be cleared.") }
        } finally {
            mutableState.update { it.copy(saving = false) }
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        // elapsedRealtime includes device sleep; refresh before re-enabling admin UI on return.
        viewModelScope.launch { accessRepository.refreshSession() }
    }

    override fun onCleared() {
        ProcessLifecycleOwner.get().lifecycle.removeObserver(this)
        manager.close()
        ConnectionKeepaliveService.stop(appContext, keepaliveOwner)
        super.onCleared()
    }

    private fun draftEndpoint(): UdpEndpoint? = try {
        UdpEndpoint(
            remoteHost = mutableState.value.remoteHostDraft.trim(),
            remotePort = mutableState.value.remotePortDraft.toInt(),
            localPort = mutableState.value.localPortDraft.toInt()
        )
    } catch (_: IllegalArgumentException) {
        mutableState.update { it.copy(error = "Enter a host, a remote port from 1 to 65535, and a local port from 0 to 65535.") }
        null
    } catch (_: NumberFormatException) {
        mutableState.update { it.copy(error = "Ports must be whole numbers.") }
        null
    }

    private fun updateDraft(transform: (ConnectionUiState) -> ConnectionUiState) {
        mutableState.update(transform)
    }

    private fun hasConfigurationPermission(expectedSession: UserSession? = accessRepository.state.value.session): Boolean {
        val currentSession = accessRepository.state.value.session
        val allowed = currentSession == expectedSession && authorizationPolicy.allows(
            currentSession,
            Permission.CONFIGURE,
            SystemClock.elapsedRealtime(),
        )
        if (!allowed) mutableState.update { it.copy(error = "Sign in with an administrator account to change the UDP peer.") }
        return allowed
    }
}
