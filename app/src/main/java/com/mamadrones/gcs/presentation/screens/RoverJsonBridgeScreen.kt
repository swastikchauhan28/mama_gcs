package com.mamadrones.gcs.presentation.screens

import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mamadrones.gcs.data.transport.RoverJsonLineFramer
import com.mamadrones.gcs.data.transport.RoverJsonTelemetry
import com.mamadrones.gcs.data.transport.RoverJsonTelemetryParser
import com.mamadrones.gcs.data.transport.roverBridgeLocalHost
import com.mamadrones.gcs.presentation.components.ScreenBody
import com.mamadrones.gcs.presentation.components.ScreenHeader
import dagger.hilt.android.lifecycle.HiltViewModel
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class RoverBridgeUiState(
    val host: String = "",
    val opening: Boolean = false,
    val socketOpen: Boolean = false,
    val telemetry: RoverJsonTelemetry? = null,
    val receivedAtElapsedMs: Long? = null,
    val acceptedLines: Long = 0,
    val otherLines: Long = 0,
    val message: String = "Enter a local rover address to inspect its JSON telemetry.",
)

@HiltViewModel
class RoverJsonBridgeViewModel @Inject constructor() : ViewModel() {
    private val mutable = MutableStateFlow(RoverBridgeUiState())
    val state = mutable.asStateFlow()
    private val socketLock = Any()
    @Volatile private var socket: Socket? = null
    @Volatile private var generation = 0L
    private var readJob: Job? = null

    fun setHost(value: String) {
        if (!state.value.opening && !state.value.socketOpen && value.length <= 45) {
            mutable.update { it.copy(host = value.trim()) }
        }
    }

    fun connect() {
        val host = state.value.host
        if (state.value.opening || state.value.socketOpen) return
        if (!roverBridgeLocalHost(host)) {
            mutable.update { it.copy(message = "Enter a local IPv4 address (private LAN or loopback).") }
            return
        }
        val token = ++generation
        mutable.update { it.copy(opening = true, telemetry = null, receivedAtElapsedMs = null,
            acceptedLines = 0, otherLines = 0, message = "Opening read-only TCP connection…") }
        readJob = viewModelScope.launch(Dispatchers.IO) {
            var reason = "Connection closed."
            val candidate = Socket()
            try {
                // Register only the current attempt so a canceled job cannot hide a newer socket.
                val registered = synchronized(socketLock) {
                    if (isActive && token == generation) {
                        socket = candidate
                        true
                    } else false
                }
                if (!registered) return@launch
                candidate.connect(InetSocketAddress(host, 5765), 3000)
                candidate.soTimeout = 1000
                if (token != generation) return@launch
                mutable.update { it.copy(opening = false, socketOpen = true,
                    message = "TCP open. Waiting for valid telemetry; source is unverified.") }
                val input = candidate.getInputStream()
                val framer = RoverJsonLineFramer()
                var lineWindowStarted = SystemClock.elapsedRealtime()
                var linesInWindow = 0
                while (isActive && token == generation) {
                    val value = try { input.read() } catch (_: SocketTimeoutException) {
                        mutable.update { current ->
                            val age = current.receivedAtElapsedMs?.let { SystemClock.elapsedRealtime() - it }
                            if (token == generation && age != null && age > 3000)
                                current.copy(telemetry = null, receivedAtElapsedMs = null)
                            else current
                        }
                        continue
                    }
                    if (value < 0) break
                    val line = framer.offer(value) ?: continue
                    val lineTime = SystemClock.elapsedRealtime()
                    if (lineTime - lineWindowStarted >= 1000) {
                        lineWindowStarted = lineTime
                        linesInWindow = 0
                    }
                    if (++linesInWindow > 100) throw java.io.IOException("Telemetry rate exceeded")
                    val telemetry = RoverJsonTelemetryParser.parse(line)
                    if (token != generation) break
                    if (telemetry == null) {
                        mutable.update { current ->
                            val age = current.receivedAtElapsedMs?.let { SystemClock.elapsedRealtime() - it }
                            current.copy(otherLines = current.otherLines + 1,
                                telemetry = if (age != null && age > 3000) null else current.telemetry,
                                receivedAtElapsedMs = if (age != null && age > 3000) null else current.receivedAtElapsedMs)
                        }
                    } else {
                        val now = SystemClock.elapsedRealtime()
                        mutable.update { it.copy(telemetry = telemetry, receivedAtElapsedMs = now,
                            acceptedLines = it.acceptedLines + 1) }
                    }
                }
            } catch (_: Exception) {
                reason = "TCP connection failed or telemetry framing was invalid."
            } finally {
                candidate.close()
                synchronized(socketLock) { if (socket === candidate) socket = null }
                if (token == generation) mutable.update { it.copy(opening = false, socketOpen = false,
                    telemetry = null, receivedAtElapsedMs = null, message = reason) }
            }
        }
    }

    fun disconnect() {
        val toClose = synchronized(socketLock) {
            generation++
            socket.also { socket = null }
        }
        toClose?.close()
        readJob?.cancel()
        mutable.update { it.copy(opening = false, socketOpen = false, telemetry = null,
            receivedAtElapsedMs = null, message = "Disconnected by operator.") }
    }

    override fun onCleared() {
        disconnect()
        super.onCleared()
    }
}

@Composable
fun RoverJsonBridgeScreen(model: RoverJsonBridgeViewModel = hiltViewModel()) {
    val state by model.state.collectAsStateWithLifecycle()
    DisposableEffect(model) {
        // A navigation back stack can retain this ViewModel after its screen leaves view.
        onDispose { model.disconnect() }
    }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(state.socketOpen) {
        while (state.socketOpen) { now = SystemClock.elapsedRealtime(); delay(500) }
    }
    val age = state.receivedAtElapsedMs?.let { now - it }
    val fresh = state.socketOpen && age != null && age in 0..3000
    ScreenBody {
        ScreenHeader("Rover JSON telemetry", "Receive-only bridge inspection · port 5765")
        Text("This plain TCP feed is not authenticated. It cannot establish rover identity or command authority.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        val hostField: @Composable (Modifier) -> Unit = { fieldModifier ->
            OutlinedTextField(state.host, model::setHost, label = { Text("Local rover IPv4 address") },
                enabled = !state.opening && !state.socketOpen, singleLine = true,
                modifier = fieldModifier.testTag("rover-json-host"))
        }
        val controls: @Composable () -> Unit = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = model::connect, enabled = !state.opening && !state.socketOpen,
                    modifier = Modifier.testTag("rover-json-connect")) { Text("Connect") }
                OutlinedButton(onClick = model::disconnect, enabled = state.opening || state.socketOpen,
                    modifier = Modifier.testTag("rover-json-disconnect")) { Text("Disconnect") }
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 560.dp && LocalDensity.current.fontScale < 1.5f) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    hostField(Modifier.weight(1f))
                    controls()
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    hostField(Modifier.fillMaxWidth())
                    controls()
                }
            }
        }
        Text(state.message, modifier = Modifier.testTag("rover-json-status"))
        Text(if (fresh) "Fresh telemetry · unverified source" else "No fresh telemetry",
            style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("rover-json-freshness"))
        if (fresh) state.telemetry?.let { telemetry ->
            val mode = when (telemetry.mode) {
                0 -> "DISARMED"; 1 -> "MANUAL"; 2 -> "AUTO GPS + DEPTH"
                3 -> "AUTO DEPTH"; 4 -> "GUIDED"; else -> "ESTOP"
            }
            val rtk = listOf("NO FIX", "SINGLE", "FLOAT", "FIXED")[telemetry.rtk]
            Text("Mode: $mode · ${if (telemetry.armed) "ARMED" else "DISARMED"}")
            Text("Emergency stop: ${if (telemetry.estop) "REPORTED ACTIVE" else "not reported active"}")
            Text("GPS RTK: $rtk · Speed: %.2f m/s".format(java.util.Locale.ROOT, telemetry.speedMps))
            Text("Faults: ${telemetry.faults.ifEmpty { listOf("none reported") }.joinToString()}")
        }
        Text("Accepted telemetry lines: ${state.acceptedLines} · Other or invalid lines: ${state.otherLines}",
            style = MaterialTheme.typography.bodySmall)
        Text("Readings disappear after 3 seconds without a valid update, on disconnect, and when this screen's session ends. No commands or RTCM are sent.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
