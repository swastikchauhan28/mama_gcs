package com.mamadrones.gcs.presentation.screens

import android.content.ContentResolver
import android.os.SystemClock
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mamadrones.gcs.data.transport.RoverZenohAge
import com.mamadrones.gcs.data.transport.RoverZenohTelemetry
import com.mamadrones.gcs.data.transport.RoverZenohTelemetryParser
import com.mamadrones.gcs.data.transport.RoverTlsSelection
import com.mamadrones.gcs.data.transport.roverBridgeLocalHost
import com.mamadrones.gcs.data.transport.roverZenohAge
import com.mamadrones.gcs.presentation.components.ScreenBody
import com.mamadrones.gcs.presentation.components.ScreenHeader
import com.mamadrones.gcs.presentation.components.RoverTlsPicker
import dagger.hilt.android.lifecycle.HiltViewModel
import io.zenoh.Config
import io.zenoh.Session
import io.zenoh.Zenoh
import io.zenoh.keyexpr.KeyExpr
import io.zenoh.pubsub.Subscriber
import java.util.Locale
import java.util.Base64
import javax.inject.Inject
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

private const val TELEMETRY_KEY = "rover/v1/telemetry"
private const val ZENOH_PORT = 7447
// 1.10.2 rejects use_public_pki:false. Keep the customer form closed until a
// pinned SDK proves private-CA-only trust in the synthetic Android gate.
private const val PRIVATE_CA_ZENOH_AVAILABLE = false

data class RoverZenohUiState(
    val host: String = "",
    val opening: Boolean = false,
    val sessionOpen: Boolean = false,
    val report: RoverZenohTelemetry? = null,
    val receivedAtMs: Long? = null,
    val accepted: Long = 0,
    val rejected: Long = 0,
    val message: String = "Secure Zenoh telemetry is unavailable in this build.",
)

@HiltViewModel
class RoverZenohTelemetryViewModel @Inject constructor() : ViewModel() {
    private val mutable = MutableStateFlow(RoverZenohUiState())
    val state = mutable.asStateFlow()
    private val connectionLock = Any()
    @Volatile private var generation = 0L
    private var session: Session? = null
    private var subscriber: Subscriber<*>? = null
    private var readJob: Job? = null

    fun setHost(value: String) {
        if (!state.value.opening && !state.value.sessionOpen && value.length <= 45)
            mutable.update { it.copy(host = value.trim()) }
    }

    fun connect(account: String, password: String, selection: RoverTlsSelection,
        resolver: ContentResolver, port: Int = ZENOH_PORT): Boolean {
        if (!PRIVATE_CA_ZENOH_AVAILABLE) return false
        return connectWithMaterial(account, password, { selection.load(resolver) }, selection.complete, port)
    }

    /** Fixture hook still follows the same TLS-only production path. */
    internal fun connectWithMaterial(account: String, password: String, loadTls: () -> com.mamadrones.gcs.data.transport.RoverTlsMaterial,
        hasTls: Boolean = true, port: Int = ZENOH_PORT): Boolean {
        require(port in 1..65535)
        val host = state.value.host
        if (state.value.opening || state.value.sessionOpen) return false
        if (!roverBridgeLocalHost(host)) {
            mutable.update { it.copy(message = "Enter a private or loopback IPv4 address.") }
            return false
        }
        if (account.isBlank() || password.isEmpty() || account.length > 128 || password.length > 128) {
            mutable.update { it.copy(message = "Enter a Zenoh account and password (1–128 characters each).") }
            return false
        }
        if (!hasTls) {
            mutable.update { it.copy(message = "Select rover CA, client certificate and key before connecting.") }
            return false
        }
        val token = ++generation
        mutable.update { it.copy(opening = true, sessionOpen = false, report = null,
            receivedAtMs = null, accepted = 0, rejected = 0, message = "Opening read-only Zenoh session…") }
        readJob = viewModelScope.launch(Dispatchers.IO) {
            var candidate: Session? = null
            var declared: Subscriber<*>? = null
            var reason = "Zenoh session closed."
            var stage = "certificate loading"
            val samples = Channel<ByteArray>(8, BufferOverflow.DROP_OLDEST)
            val rateLock = Any()
            var windowStart = SystemClock.elapsedRealtime()
            var windowCount = 0
            try {
                val tls = loadTls()
                tls.validate()
                val base64 = Base64.getEncoder()
                stage = "configuration"
                // The host has passed strict IPv4 validation; it cannot alter this JSON configuration.
                // Inline PEM avoids an app-private copy of the client key on disk. SDK-held copies
                // cannot be zeroed by the app; the session closes on background/disconnect.
                val config = Config.fromJson("""{
                    "mode":"client", "listen":{"endpoints":[]},
                    "connect":{"endpoints":["tls/$host:$port"],"exit_on_failure":true},
                    "scouting":{"multicast":{"enabled":false},"gossip":{"enabled":false}},
                    "transport":{
                        "link":{"protocols":["tls"],"tls":{
                            "root_ca_certificate_base64":"${base64.encodeToString(tls.caPem)}",
                            "connect_certificate_base64":"${base64.encodeToString(tls.clientCertPem)}",
                            "connect_private_key_base64":"${base64.encodeToString(tls.clientKeyPem)}",
                            "enable_mtls":true,"verify_name_on_connect":true,
                            "close_link_on_expiration":true,"use_public_pki":false
                        }},
                        "auth":{"usrpwd":{"user":${JSONObject.quote(account)},"password":${JSONObject.quote(password)}}}
                    }
                }""".trimIndent()).getOrThrow()
                stage = "TLS connection"
                candidate = Zenoh.open(config).getOrThrow()
                if (!isActive || token != generation) return@launch
                val active = candidate
                synchronized(connectionLock) { if (token == generation) session = active }
                val key = KeyExpr.tryFrom(TELEMETRY_KEY).getOrThrow()
                stage = "subscription"
                declared = active.declareSubscriber(key, callback = { sample ->
                    if (token == generation) {
                        val now = SystemClock.elapsedRealtime()
                        val allowed = synchronized(rateLock) {
                            if (now - windowStart >= 1000) { windowStart = now; windowCount = 0 }
                            ++windowCount <= 100
                        }
                        if (allowed) {
                            runCatching { sample.payload.toBytes() }.onSuccess { bytes ->
                                if (bytes.size <= RoverZenohTelemetryParser.MAX_BYTES)
                                    samples.trySend(bytes)
                                else mutable.update { it.copy(rejected = it.rejected + 1) }
                            }
                        }
                    }
                    Unit
                }).getOrThrow()
                synchronized(connectionLock) { if (token == generation) subscriber = declared }
                if (!isActive || token != generation) return@launch
                mutable.update { it.copy(opening = false, sessionOpen = true,
                    message = "Zenoh session open. Waiting for valid telemetry; source is unverified.") }
                var lastSourceTs: Double? = null
                while (isActive && token == generation) {
                    val bytes = withTimeoutOrNull(250) { samples.receive() }
                    if (bytes == null) {
                        val now = SystemClock.elapsedRealtime()
                        mutable.update { current ->
                            if (token == generation && roverZenohAge(now, current.receivedAtMs) == RoverZenohAge.LOST)
                                current.copy(report = null)
                            else current
                        }
                        continue
                    }
                    val parsed = RoverZenohTelemetryParser.parse(bytes)
                    if (parsed == null || (lastSourceTs != null && parsed.base.sourceEpochSeconds <= lastSourceTs)) {
                        mutable.update { it.copy(rejected = it.rejected + 1) }
                        continue
                    }
                    lastSourceTs = parsed.base.sourceEpochSeconds
                    mutable.update { it.copy(report = parsed, receivedAtMs = SystemClock.elapsedRealtime(),
                        accepted = it.accepted + 1) }
                }
            } catch (_: Exception) {
                reason = "Zenoh $stage failed."
            } finally {
                samples.close()
                runCatching { declared?.close() }
                runCatching { candidate?.close() }
                synchronized(connectionLock) {
                    if (subscriber === declared) subscriber = null
                    if (session === candidate) session = null
                }
                if (token == generation) mutable.update { it.copy(opening = false, sessionOpen = false,
                    report = null, receivedAtMs = null, message = reason) }
            }
        }
        return true
    }

    fun disconnect() = disconnectWithReason("Disconnected by operator.")

    fun closeForBackground() = disconnectWithReason("Monitoring stopped while app is in background.")

    private fun disconnectWithReason(reason: String) {
        val active = synchronized(connectionLock) {
            generation++
            Pair(subscriber, session).also { subscriber = null; session = null }
        }
        readJob?.cancel()
        runCatching { active.first?.close() }
        runCatching { active.second?.close() }
        mutable.update { it.copy(opening = false, sessionOpen = false, report = null,
            receivedAtMs = null, message = reason) }
    }

    override fun onCleared() {
        disconnect()
        super.onCleared()
    }
}

@Composable
fun RoverZenohForegroundSession(model: RoverZenohTelemetryViewModel) {
    val owner = LocalLifecycleOwner.current
    DisposableEffect(model, owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) model.closeForBackground()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer); model.disconnect() }
    }
}

@Composable
fun RoverZenohTelemetryScreen(model: RoverZenohTelemetryViewModel) {
    val state by model.state.collectAsStateWithLifecycle()
    val resolver = LocalContext.current.contentResolver
    var account by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var tlsSelection by remember { mutableStateOf(RoverTlsSelection()) }
    var documentPickerOpen by remember { mutableStateOf(false) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && !documentPickerOpen) {
                account = ""; password = ""; tlsSelection = RoverTlsSelection()
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer); account = ""; password = ""; tlsSelection = RoverTlsSelection() }
    }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(state.sessionOpen) {
        while (state.sessionOpen) { now = SystemClock.elapsedRealtime(); delay(250) }
    }
    val age = if (state.sessionOpen) roverZenohAge(now, state.receivedAtMs) else RoverZenohAge.LOST
    ScreenBody {
        ScreenHeader("Rover Zenoh telemetry", "Receive-only · rover/v1/telemetry · port 7447")
        Text("Secure Zenoh is unavailable with the pinned SDK. Its private-CA-only trust setting is unsupported; do not enter rover credentials here yet.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        val credentialsEnabled = PRIVATE_CA_ZENOH_AVAILABLE && !state.opening && !state.sessionOpen
        if (state.sessionOpen) {
            OutlinedButton(onClick = model::disconnect,
                modifier = Modifier.testTag("rover-zenoh-disconnect")) { Text("Disconnect") }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(account, { if (it.length <= 128) account = it },
                    label = { Text("Zenoh account") }, enabled = credentialsEnabled, singleLine = true,
                    modifier = Modifier.weight(1f).testTag("rover-zenoh-account"))
                OutlinedTextField(password, { if (it.length <= 128) password = it },
                    label = { Text("Zenoh password") }, enabled = credentialsEnabled, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.weight(1f).testTag("rover-zenoh-password"))
            }
            RoverTlsPicker(tlsSelection, credentialsEnabled,
                onPickingChange = { documentPickerOpen = it }, onChange = { tlsSelection = it })
            val hostField: @Composable (Modifier) -> Unit = { fieldModifier ->
                OutlinedTextField(state.host, model::setHost, label = { Text("Local rover IPv4 address") },
                    enabled = credentialsEnabled, singleLine = true,
                    modifier = fieldModifier.testTag("rover-zenoh-host"))
            }
            val controls: @Composable () -> Unit = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        if (model.connect(account, password, tlsSelection, resolver)) {
                            account = ""; password = ""; tlsSelection = RoverTlsSelection()
                        }
                    }, enabled = credentialsEnabled && account.isNotBlank() && password.isNotEmpty() && tlsSelection.complete,
                        modifier = Modifier.testTag("rover-zenoh-connect")) { Text("Connect") }
                    OutlinedButton(onClick = model::disconnect, enabled = state.opening,
                        modifier = Modifier.testTag("rover-zenoh-disconnect")) { Text("Disconnect") }
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth >= 560.dp && LocalDensity.current.fontScale < 1.5f) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        hostField(Modifier.weight(1f)); controls()
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        hostField(Modifier.fillMaxWidth()); controls()
                    }
                }
            }
        }
        Text(state.message, modifier = Modifier.testTag("rover-zenoh-status"))
        Text(when (age) {
            RoverZenohAge.WAITING -> "Waiting for telemetry"
            RoverZenohAge.FRESH -> "Recent telemetry · unverified source"
            RoverZenohAge.STALE -> "Telemetry stale · over 1 second old"
            RoverZenohAge.LOST -> "No current telemetry"
        }, style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("rover-zenoh-freshness"))
        if (age == RoverZenohAge.FRESH) state.report?.let { report ->
            val base = report.base
            val mode = when (base.mode) {
                0 -> "DISARMED"; 1 -> "MANUAL"; 2 -> "AUTO GPS + DEPTH"
                3 -> "AUTO DEPTH"; 4 -> "GUIDED"; else -> "ESTOP"
            }
            val rtk = listOf("NO FIX", "SINGLE", "FLOAT", "FIXED")[base.rtk]
            Text("Mode: $mode · ${if (base.armed) "ARMED" else "DISARMED"} · Source: ${report.modeSource}")
            Text("Emergency stop: ${if (base.estop) "REPORTED ACTIVE" else "not reported active"}")
            Text("GPS RTK: $rtk · Speed: %.2f m/s".format(Locale.ROOT, base.speedMps))
            Text("Faults: ${base.faults.ifEmpty { listOf("none reported") }.joinToString()}")
            Text("Component reports · individual freshness unknown", style = MaterialTheme.typography.titleSmall)
            val values = report.components?.values
            if (values == null) Text("No component report yet")
            else values.forEach { (name, value) -> Text("$name: $value (reported)") }
        }
        Text("Accepted samples: ${state.accepted} · Rejected samples: ${state.rejected}",
            style = MaterialTheme.typography.bodySmall)
        Text("Readings clear after 2.5 seconds without valid telemetry, on disconnect or when the app backgrounds. No commands or RTCM are sent.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
