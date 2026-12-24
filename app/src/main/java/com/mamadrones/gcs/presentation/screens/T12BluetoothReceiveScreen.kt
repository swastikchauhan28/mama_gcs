package com.mamadrones.gcs.presentation.screens

import android.Manifest
import android.content.Context
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mamadrones.gcs.data.transport.bluetooth.AndroidT12DeviceSource
import com.mamadrones.gcs.data.transport.bluetooth.AndroidT12Keepalive
import com.mamadrones.gcs.data.transport.bluetooth.T12DeviceSource
import com.mamadrones.gcs.data.transport.bluetooth.T12Keepalive
import com.mamadrones.gcs.data.transport.bluetooth.T12ReadOnlySocket
import com.mamadrones.gcs.data.transport.RoverReceiveLinkGate
import com.mamadrones.gcs.presentation.components.ScreenBody
import com.mamadrones.gcs.presentation.components.ScreenHeader
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class T12BluetoothUiState(
    val paired: Boolean = false,
    val pairedNames: List<String> = emptyList(),
    val selectedName: String? = null,
    val connecting: Boolean = false,
    val connected: Boolean = false,
    val bytesReceived: Long = 0,
    val chunksReceived: Long = 0,
    val lastByteAtElapsedMs: Long? = null,
    val message: String = "T12 serial link is off. Rover telemetry is unverified.",
)

/** Activity-owned session. The existing connected-device service retains it in background. */
class T12BluetoothReceiveViewModel internal constructor(
    appContext: Context,
    private val source: T12DeviceSource,
    private val keepalive: T12Keepalive,
) : ViewModel() {
    constructor(appContext: Context) : this(appContext,
        AndroidT12DeviceSource(appContext), AndroidT12Keepalive(appContext))

    private val mutable = MutableStateFlow(T12BluetoothUiState())
    val state = mutable.asStateFlow()
    private val lock = Any()
    private val owner = "t12-receive-${UUID.randomUUID()}"
    @Volatile private var generation = 0L
    private var socket: T12ReadOnlySocket? = null
    private var readJob: Job? = null
    private var keepaliveHeld = false
    private var gateReservation: String? = null

    fun refreshPairing() {
        if (state.value.connecting || state.value.connected) return
        val names = try { source.pairedNames() } catch (failure: Exception) {
            mutable.update { it.copy(paired = false, pairedNames = emptyList(), selectedName = null,
                message = accessMessage(failure)) }
            return
        }
        mutable.update { old -> old.copy(paired = names.isNotEmpty(), pairedNames = names,
            selectedName = old.selectedName?.takeIf { it in names },
            message = if (names.isNotEmpty()) "Select a paired T12 remote to inspect serial reception."
            else "Pair T12_485 or t12_131 in Android Bluetooth settings, then refresh.") }
    }

    fun selectDevice(name: String) {
        if (state.value.connecting || state.value.connected || name !in state.value.pairedNames) return
        mutable.update { it.copy(selectedName = name, message = "$name selected. Connect to inspect serial reception.") }
    }

    fun connect(): Boolean {
        val candidate: T12ReadOnlySocket
        val token: Long
        val reservation = UUID.randomUUID().toString()
        synchronized(lock) {
            if (state.value.connecting || state.value.connected) return false
            val selected = state.value.selectedName
            if (selected == null || selected !in state.value.pairedNames) {
                mutable.update { it.copy(message = "Select a paired T12 remote first.") }
                return false
            }
            if (!RoverReceiveLinkGate.tryAcquire(reservation, RoverReceiveLinkGate.Kind.T12_BLUETOOTH)) {
                mutable.update { it.copy(message = "Disconnect the rover before you open T12 Bluetooth.") }
                return false
            }
            candidate = try { source.createSocket(selected) } catch (failure: Exception) {
                RoverReceiveLinkGate.release(reservation)
                mutable.update { it.copy(paired = false, pairedNames = emptyList(), selectedName = null,
                    message = accessMessage(failure)) }
                return false
            }
            try { keepalive.start(owner) } catch (_: Exception) {
                runCatching { candidate.close() }
                RoverReceiveLinkGate.release(reservation)
                mutable.update { it.copy(message = "Cannot keep the T12 link active. Check notifications and retry.") }
                return false
            }
            keepaliveHeld = true
            gateReservation = reservation
            token = ++generation
            socket = candidate
            mutable.value = T12BluetoothUiState(paired = true, pairedNames = state.value.pairedNames,
                selectedName = selected, connecting = true,
                message = "Opening T12 Bluetooth serial link…")
        }
        val timedOut = AtomicBoolean(false)
        val timeout = viewModelScope.launch {
            delay(CONNECT_TIMEOUT_MS)
            if (token == generation && state.value.connecting) {
                timedOut.set(true)
                runCatching { candidate.close() }
            }
        }
        val worker = viewModelScope.launch(Dispatchers.IO) {
            var reason = "T12 serial link closed."
            try {
                candidate.connect()
                if (token != generation || !isActive) return@launch
                timeout.cancel()
                mutable.update { it.copy(connecting = false, connected = true,
                    message = "T12 serial link open. Rover telemetry is unverified.") }
                val buffer = ByteArray(4096)
                var windowStart = SystemClock.elapsedRealtime()
                var windowBytes = 0L
                while (isActive && token == generation) {
                    val count = candidate.read(buffer)
                    if (count < 0) break
                    if (count == 0) continue
                    val now = SystemClock.elapsedRealtime()
                    if (now - windowStart >= RATE_WINDOW_MS) {
                        windowStart = now
                        windowBytes = 0
                    }
                    if (windowBytes + count > MAX_BYTES_PER_WINDOW) {
                        reason = "T12 serial rate exceeded the monitor limit; link closed."
                        break
                    }
                    windowBytes += count
                    mutable.update { old -> if (token != generation) old else old.copy(
                        bytesReceived = saturatingAdd(old.bytesReceived, count.toLong()),
                        chunksReceived = saturatingAdd(old.chunksReceived, 1),
                        lastByteAtElapsedMs = now,
                    ) }
                    buffer.fill(0.toByte(), 0, count) // Raw serial content is never retained.
                }
            } catch (_: Exception) {
                reason = if (timedOut.get()) "T12 Bluetooth connection timed out."
                    else if (state.value.connected) "T12 serial link lost. Reconnect when ready."
                    else "T12 Bluetooth connection failed. Check remote power and range."
            } finally {
                timeout.cancel()
                runCatching { candidate.close() }
                val release = synchronized(lock) {
                    if (token != generation || socket !== candidate) null else {
                        socket = null
                        readJob = null
                        val held = keepaliveHeld
                        keepaliveHeld = false
                        val claim = gateReservation
                        gateReservation = null
                        mutable.update { it.copy(connecting = false, connected = false, message = reason) }
                        held to claim
                    }
                }
                release?.let { (held, claim) ->
                    if (held) runCatching { keepalive.stop(owner) }
                    claim?.let(RoverReceiveLinkGate::release)
                }
            }
        }
        synchronized(lock) { if (token == generation) readJob = worker else worker.cancel() }
        return true
    }

    fun disconnect() {
        val active: Pair<T12ReadOnlySocket?, Job?>
        val release: Boolean
        val claim: String?
        synchronized(lock) {
            generation++
            active = Pair(socket, readJob)
            socket = null
            readJob = null
            release = keepaliveHeld
            keepaliveHeld = false
            claim = gateReservation
            gateReservation = null
            mutable.update { it.copy(connecting = false, connected = false,
                message = "T12 disconnected by operator. Rover telemetry is unverified.") }
        }
        runCatching { active.first?.close() }
        active.second?.cancel()
        if (release) runCatching { keepalive.stop(owner) }
        claim?.let(RoverReceiveLinkGate::release)
    }

    override fun onCleared() {
        disconnect()
        super.onCleared()
    }

    private fun accessMessage(failure: Exception): String = when (failure) {
        is SecurityException -> "Allow Nearby devices permission to use T12 Bluetooth."
        else -> if (failure.message == "Ambiguous T12 pairing")
            "Multiple paired T12 devices have the same name. Remove the duplicate pairing."
        else "A supported T12 must be paired and Bluetooth must be on. Refresh and retry."
    }

    private fun saturatingAdd(current: Long, amount: Long): Long =
        if (current > Long.MAX_VALUE - amount) Long.MAX_VALUE else current + amount

    private companion object {
        const val CONNECT_TIMEOUT_MS = 20_000L
        const val RATE_WINDOW_MS = 10_000L
        const val MAX_BYTES_PER_WINDOW = 1L * 1024 * 1024
    }
}

@Composable
fun T12BluetoothReceiveScreen(model: T12BluetoothReceiveViewModel, secureTcpBusy: Boolean = false) {
    val state by model.state.collectAsStateWithLifecycle()
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        model.refreshPairing()
    }
    LaunchedEffect(model) { model.refreshPairing() }
    ScreenBody {
        ScreenHeader("T12 Bluetooth", "Receive-only serial link · rover data unverified")
        Text("Select a paired T12 remote. This screen counts raw serial bytes only; it does not decode rover telemetry or send commands or RTK corrections.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (state.pairedNames.isNotEmpty()) {
            Text("Paired T12 remotes", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.pairedNames.forEach { name ->
                    FilterChip(selected = state.selectedName == name, onClick = { model.selectDevice(name) },
                        enabled = !state.connecting && !state.connected,
                        label = { Text(name) }, modifier = Modifier.testTag("t12-peer-$name"))
                }
            }
        }
        if (secureTcpBusy) Text("Disconnect the rover before you open T12 Bluetooth.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("t12-tcp-busy"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = model::connect, enabled = state.selectedName != null && !secureTcpBusy &&
                !state.connecting && !state.connected,
                modifier = Modifier.testTag("t12-connect")) { Text("Connect T12") }
            OutlinedButton(onClick = model::disconnect, enabled = state.connecting || state.connected,
                modifier = Modifier.testTag("t12-disconnect")) { Text("Disconnect") }
            TextButton(onClick = model::refreshPairing, enabled = !state.connecting && !state.connected,
                modifier = Modifier.testTag("t12-refresh")) { Text("Refresh pairing") }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            state.message.contains("Nearby devices")) {
            OutlinedButton(onClick = { permission.launch(Manifest.permission.BLUETOOTH_CONNECT) }) {
                Text("Allow Nearby devices")
            }
        }
        Text(state.message, modifier = Modifier.testTag("t12-status"))
        Text(if (state.connected) "T12 serial socket: OPEN" else "T12 serial socket: CLOSED",
            style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("t12-socket-state"))
        Text("Received: ${state.bytesReceived} bytes · ${state.chunksReceived} chunks",
            modifier = Modifier.testTag("t12-byte-count"))
        Text("An open T12 socket or rising byte count does not prove a Jetson telemetry bridge. Rover position, health, RTK and Drive remain unavailable from this link.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
