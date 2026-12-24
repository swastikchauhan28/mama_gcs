package com.mamadrones.gcs.presentation.screens

import android.content.ContentResolver
import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mamadrones.gcs.data.transport.RoverWatchdogStatus
import com.mamadrones.gcs.data.transport.RoverWatchdogStatusProtocol
import com.mamadrones.gcs.data.transport.RoverTlsSelection
import com.mamadrones.gcs.data.transport.RoverTlsVault
import com.mamadrones.gcs.data.transport.roverBridgeLocalHost
import com.mamadrones.gcs.presentation.components.ScreenBody
import com.mamadrones.gcs.presentation.components.ScreenHeader
import com.mamadrones.gcs.presentation.components.RoverTlsPicker
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import java.net.Socket
import java.net.SocketTimeoutException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RoverWatchdogStatusUiState(
    val host: String = "",
    val checking: Boolean = false,
    val report: RoverWatchdogStatus? = null,
    val checkedAtElapsedMs: Long? = null,
    val message: String = "Enter the rover's local IPv4 address to check its software status.",
)

@HiltViewModel
class RoverWatchdogStatusViewModel @Inject constructor() : ViewModel() {
    private val mutable = MutableStateFlow(RoverWatchdogStatusUiState())
    val state = mutable.asStateFlow()
    private val socketLock = Any()
    @Volatile private var generation = 0L
    private var socket: Socket? = null
    private var checkJob: Job? = null

    fun setHost(value: String) {
        if (!state.value.checking && value.length <= 45) {
            mutable.update { it.copy(host = value.trim(), report = null, checkedAtElapsedMs = null) }
        }
    }

    fun checkStatus(resolver: ContentResolver, selection: RoverTlsSelection, authToken: String) {
        if (state.value.checking) return
        val host = state.value.host
        if (!roverBridgeLocalHost(host)) {
            mutable.update { it.copy(report = null, checkedAtElapsedMs = null,
                message = "Enter a private LAN or loopback IPv4 address.") }
            return
        }
        if (!selection.usable(RoverTlsVault.saved.value) || authToken.isBlank() || authToken.length > 256) {
            mutable.update { it.copy(report = null, checkedAtElapsedMs = null,
                message = "Select the TLS files and enter the launcher token.") }
            return
        }
        val token = synchronized(socketLock) { ++generation }
        mutable.update { it.copy(checking = true, report = null, checkedAtElapsedMs = null,
            message = "Checking watchdog status…") }
        checkJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val tls = if (selection.complete) selection.load(resolver) else RoverTlsVault.load()
                val result = RoverWatchdogStatusProtocol.query(host, tls, authToken) { candidate ->
                    synchronized(socketLock) {
                        if (token == generation) {
                            socket = candidate
                            true
                        } else false
                    }
                }
                if (token == generation) mutable.update { it.copy(checking = false, report = result,
                    checkedAtElapsedMs = SystemClock.elapsedRealtime(),
                    message = "Status received from an authenticated rover certificate.") }
            } catch (_: SocketTimeoutException) {
                if (token == generation) mutable.update { it.copy(checking = false,
                    message = "Status timed out. Check rover power and the local network.") }
            } catch (_: IOException) {
                if (token == generation) mutable.update { it.copy(checking = false,
                    message = "Secure status check failed. Check the address, TLS files and watchdog.") }
            } catch (_: Exception) {
                if (token == generation) mutable.update { it.copy(checking = false,
                    message = "Secure status check failed. Check the TLS files and token.") }
            } finally {
                synchronized(socketLock) { if (token == generation) socket = null }
            }
        }
    }

    fun clearSession() {
        val toClose = synchronized(socketLock) {
            generation++
            socket.also { socket = null }
        }
        runCatching { toClose?.close() }
        checkJob?.cancel()
        mutable.value = RoverWatchdogStatusUiState()
    }

    override fun onCleared() {
        clearSession()
        super.onCleared()
    }
}

@Composable
fun RoverWatchdogStatusScreen(model: RoverWatchdogStatusViewModel = hiltViewModel()) {
    val state by model.state.collectAsStateWithLifecycle()
    val resolver = LocalContext.current.contentResolver
    var tlsSelection by remember { mutableStateOf(RoverTlsSelection()) }
    val tlsSaved by RoverTlsVault.saved.collectAsStateWithLifecycle()
    var authToken by remember { mutableStateOf("") }
    var documentPickerOpen by remember { mutableStateOf(false) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && !documentPickerOpen) {
                tlsSelection = RoverTlsSelection(); authToken = ""
                model.clearSession()
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    DisposableEffect(model) {
        // The navigation back stack can retain this ViewModel after its screen disappears.
        onDispose { model.clearSession(); tlsSelection = RoverTlsSelection(); authToken = "" }
    }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(state.checkedAtElapsedMs) {
        val checkedAt = state.checkedAtElapsedMs
        while (checkedAt != null) {
            now = SystemClock.elapsedRealtime()
            if (now - checkedAt > 10_000) break
            delay(1000)
        }
    }
    val ageMs = state.checkedAtElapsedMs?.let { maxOf(now, SystemClock.elapsedRealtime()) - it }
    val fresh = ageMs != null && ageMs in 0..10_000 && state.report != null

    ScreenBody {
        ScreenHeader("Rover software status", "Manual watchdog check · port 5766")
        Text(when {
            fresh -> if (state.report!!.running) "Reported RUNNING" else "Reported STOPPED"
            state.checkedAtElapsedMs != null -> "Status expired · check again"
            else -> "No recent status"
        }, style = MaterialTheme.typography.titleLarge, modifier = Modifier.testTag("watchdog-status"))
        if (fresh) Text("Checked ${ageMs!! / 1000} s ago · authenticated transport; operational state unverified",
            style = MaterialTheme.typography.bodySmall)
        Text("mTLS is required. RUNNING means only that a launcher process was reported alive; it does not confirm ROS 2 readiness or motor safety.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        RoverTlsPicker(tlsSelection, !state.checking,
            onPickingChange = { documentPickerOpen = it }, onChange = { tlsSelection = it })
        OutlinedTextField(authToken, { if (it.length <= 256) authToken = it },
            label = { Text("Launcher token") }, singleLine = true, enabled = !state.checking,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth().testTag("watchdog-token"))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val field: @Composable (Modifier) -> Unit = { fieldModifier ->
                OutlinedTextField(state.host, model::setHost,
                    label = { Text("Local rover IPv4 address") },
                    enabled = !state.checking, singleLine = true,
                    modifier = fieldModifier.testTag("watchdog-host"))
            }
            val button: @Composable () -> Unit = {
                Button(onClick = {
                    model.checkStatus(resolver, tlsSelection, authToken)
                    authToken = ""; tlsSelection = RoverTlsSelection()
                }, enabled = !state.checking && authToken.isNotBlank() && tlsSelection.usable(tlsSaved),
                    modifier = Modifier.testTag("watchdog-check")) {
                    Text(if (state.checking) "Checking…" else "Check status")
                }
            }
            if (maxWidth >= 560.dp && LocalDensity.current.fontScale < 1.5f) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    field(Modifier.weight(1f))
                    button()
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    field(Modifier.fillMaxWidth())
                    button()
                }
            }
        }
        Text(state.message, modifier = Modifier.testTag("watchdog-message"))
        Text("Checks run only when you tap the button. This screen cannot start, stop, arm or drive the rover.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
