package com.mamadrones.gcs.presentation.screens

import android.content.ContentResolver
import android.content.Context
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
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
import com.mamadrones.gcs.data.rtk.NmeaGga
import com.mamadrones.gcs.data.rtk.RoverCorrectionLink
import com.mamadrones.gcs.data.transport.roverCorrectionCommand
import com.mamadrones.gcs.data.transport.RoverBenchBlock
import com.mamadrones.gcs.data.transport.RoverBenchCommand
import com.mamadrones.gcs.data.transport.RoverBenchControl
import com.mamadrones.gcs.data.transport.RoverBenchReport
import com.mamadrones.gcs.data.transport.RoverBenchStatus
import com.mamadrones.gcs.data.transport.CompassPoint
import com.mamadrones.gcs.data.transport.HeadingCheck
import com.mamadrones.gcs.data.transport.RoverCalibration
import com.mamadrones.gcs.data.transport.RoverCalibrationStatus
import com.mamadrones.gcs.data.transport.RoverZenohAge
import com.mamadrones.gcs.data.transport.RoverZenohTelemetry
import com.mamadrones.gcs.data.transport.RoverZenohTelemetryParser
import com.mamadrones.gcs.data.transport.RoverCommandReplyParser
import com.mamadrones.gcs.data.transport.RoverLogSnapshot
import com.mamadrones.gcs.data.transport.RoverLoginVault
import com.mamadrones.gcs.data.transport.RoverMessageFields
import com.mamadrones.gcs.data.transport.RoverMessageLog
import com.mamadrones.gcs.data.transport.RoverSourceClock
import com.mamadrones.gcs.data.transport.RoverTls
import com.mamadrones.gcs.data.transport.RoverTlsIdentity
import com.mamadrones.gcs.data.transport.RoverTlsMaterial
import com.mamadrones.gcs.data.transport.RoverTlsSelection
import com.mamadrones.gcs.data.transport.RoverTlsVault
import com.mamadrones.gcs.data.transport.roverTlsLoadFailureMessage
import com.mamadrones.gcs.data.transport.roverZenohConnectionFailureMessage
import com.mamadrones.gcs.data.transport.roverZenohTunnelClosedMessage
import com.mamadrones.gcs.data.transport.RoverZenohPrivateTunnel
import com.mamadrones.gcs.data.transport.RoverReceiveLinkGate
import com.mamadrones.gcs.data.transport.ConnectionKeepaliveService
import com.mamadrones.gcs.data.transport.roverBridgeLocalHost
import com.mamadrones.gcs.data.transport.roverZenohAge
import com.mamadrones.gcs.data.transport.validRoverToken
import com.mamadrones.gcs.data.transport.roverComponentName
import com.mamadrones.gcs.data.transport.roverFaultHelp
import com.mamadrones.gcs.data.transport.roverModeName
import com.mamadrones.gcs.data.transport.roverRtkName
import com.mamadrones.gcs.data.transport.roverSourceName
import com.mamadrones.gcs.data.transport.roverSpeedText
import com.mamadrones.gcs.data.transport.roverWords
import com.mamadrones.gcs.presentation.components.ScreenBody
import com.mamadrones.gcs.presentation.components.ScreenHeader
import com.mamadrones.gcs.presentation.components.RoverTlsPicker
import com.mamadrones.gcs.presentation.components.SavedDetailRow
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.zenoh.qos.CongestionControl
import io.zenoh.qos.Priority
import io.zenoh.qos.QoS
import io.zenoh.Config
import io.zenoh.Session
import io.zenoh.Zenoh
import io.zenoh.keyexpr.KeyExpr
import io.zenoh.pubsub.Subscriber
import java.util.Locale
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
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
private const val REPLY_KEY = "rover/v1/ack"
private const val ZENOH_PORT = 7447
private const val BENCH_TICK_MS = 50L
// Used for E-stop and its clear only. Ahead of GPS corrections. On a jammed link the send waits instead of dropping.
private val STOP_QOS = QoS(CongestionControl.BLOCK, Priority.REALTIME, express = true)
/** Counts any telemetry message, also a refused one: closing would take the app's E-STOP away. */
private const val TELEMETRY_SILENCE_CLOSE_MS = 10_000L
private const val CONNECTED_MESSAGE = "Connected."
private const val UNREADABLE_MESSAGE =
    "Connected, but the app cannot use the rover's messages. Drive is locked. E-STOP can still be sent."
// Native Zenoh connects only to our app-private socket. The selected CA and client key
// are applied by RoverZenohPrivateTunnel before any protocol bytes reach the rover.
private const val PRIVATE_CA_ZENOH_AVAILABLE = true

data class RoverZenohUiState(
    val host: String = "",
    val opening: Boolean = false,
    val sessionOpen: Boolean = false,
    val report: RoverZenohTelemetry? = null,
    val receivedAtMs: Long? = null,
    val accepted: Long = 0,
    val rejected: Long = 0,
    /** Field names only, from the latest message, including rejected ones. */
    val unknownFields: String? = null,
    /** Why the last rejected message was refused. Kept after the session ends. */
    val rejectReason: String? = null,
    /** Secure storage refused the certificates, so the files are still needed next time. */
    val certificatesNotSaved: Boolean = false,
    /** The login, address or token could not be stored, so it must be typed next time. */
    val loginNotSaved: Boolean = false,
    val message: String = "Connect to receive rover telemetry. Drive stays locked.",
)

@HiltViewModel
class RoverZenohTelemetryViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
) : ViewModel(), RoverCorrectionLink {
    private val mutable = MutableStateFlow(RoverZenohUiState())
    val state = mutable.asStateFlow()
    private val connectionLock = Any()
    // Taken before connectionLock, never the other way round. It also keeps command order.
    private val benchLock = Any()
    private val bench = RoverBenchControl()
    private val mutableBench = MutableStateFlow(RoverBenchStatus())
    val benchState = mutableBench.asStateFlow()
    private val messageLog = RoverMessageLog()
    private val mutableLog = MutableStateFlow(RoverLogSnapshot())
    /** Display-only history for the Analyze pages. */
    val logState = mutableLog.asStateFlow()
    val benchActions = RoverBenchActions(
        unlock = { typed -> val token = commandToken(typed); bench { now -> unlock(token, now); emptyList() } },
        lock = { bench { now -> lock(RoverBenchBlock.OPERATOR_LOCKED, now) } },
        // A token already used in this session wins over the saved one, which may be out of date.
        emergencyStop = { typed -> bench { now ->
            emergencyStop(if (typed.isEmpty() && status(now).canStop) "" else commandToken(typed), now) } },
        clearStop = { typed -> val token = commandToken(typed); bench { now -> clearStop(token, now) } },
        leave = { bench { now -> lock(RoverBenchBlock.LEFT_SCREEN, now) } },
        takeControl = { bench { now -> takeControl(now) } },
        arm = { bench { now -> arm(now) } },
        disarm = { bench { now -> disarm(now) } },
        manualMode = { bench { now -> manualMode(now) } },
        goTo = { latitude, longitude -> bench { now -> goTo(latitude, longitude, now) } },
        setSpeed = { speed -> bench { now -> setSpeed(speed, now) } },
        uploadMission = { points -> bench { now -> uploadMission(points, now) } },
        checkMission = { bench { now -> checkMission(now) } },
        setUpMission = { bench { now -> setUpMission(now) } },
        startHeading = { bench { now -> startHeading(now) } },
        cancelHeading = { bench { now -> cancelHeading(now) } },
        startMission = { bench { now -> startMission(now) } },
        resumeMission = { bench { now -> resumeMission(now) } },
        pauseMission = { bench { now -> pauseMission(now) } },
        abortMission = { bench { now -> abortMission(now) } },
        hold = { id, forward, turn -> bench { hold(id, forward, turn); emptyList() } },
        release = { id -> bench { release(id) } },
    )
    private val calibration = RoverCalibration()
    private val mutableCalibration = MutableStateFlow(RoverCalibrationStatus())
    val calibrationState = mutableCalibration.asStateFlow()
    private val mutableHeadingCheck = MutableStateFlow(HeadingCheck())
    /** Kept here so that changing page does not lose the readings. Never sent or saved. */
    val headingCheck = mutableHeadingCheck.asStateFlow()
    val calibrationActions = RoverCalibrationActions(
        start = { typed -> val token = savedTokenIfEmpty(typed); calibrate { now ->
            // Readings from before a calibration would no longer describe the sensor.
            start(token, now).also { if (it.isNotEmpty()) mutableHeadingCheck.value = HeadingCheck() }
        } },
        save = { calibrate { now -> save(now) } },
        stepDone = { calibrate { now -> stepDone(now) } },
        skip = { allTilting -> calibrate { skip(allTilting) } },
        repeatSteps = { calibrate { repeatSteps() } },
        cancel = { typed -> val token = savedTokenIfEmpty(typed); calibrate { now -> cancel(token, now) } },
        leave = { calibrate { now -> leave(now) } },
        record = { point ->
            freshReport()?.headingDeg?.let { heading ->
                mutableHeadingCheck.update { HeadingCheck(it.readings + (point to heading)) }
            }
        },
        clearCheck = { mutableHeadingCheck.value = HeadingCheck() },
    )
    @Volatile private var generation = 0L
    private var session: Session? = null
    private var subscriber: Subscriber<*>? = null
    private var tunnel: RoverZenohPrivateTunnel? = null
    private var readJob: Job? = null
    private var activeReservation: String? = null
    @Volatile internal var lastTunnelDiagnostic: String = "none"
        private set

    private val stopSender = Dispatchers.IO.limitedParallelism(1)
    private var correctionSequence = 0L
    private val correctionPrefix = "rtcm-" + UUID.randomUUID().toString().take(8)
    @Volatile private var correctionRefused: String? = null

    /** False for test fixtures, so that they never replace the operator's saved login. */
    @Volatile private var remembersLogin = false
    /** Typed for the last unlock or stop. Saved once the rover accepts a command, so a typo is not kept. */
    @Volatile private var typedToken: String? = null

    init { viewModelScope.launch(Dispatchers.IO) { RoverLoginVault.refresh(appContext) } }

    private fun savedTokenIfEmpty(typed: String) = typed.ifEmpty { RoverLoginVault.login.token }

    private fun commandToken(typed: String): String {
        if (typed.isNotEmpty()) typedToken = typed.takeIf { remembersLogin && validRoverToken(it) }
        return savedTokenIfEmpty(typed)
    }

    private fun saveTypedToken() {
        val token = typedToken ?: return
        typedToken = null
        if (runCatching { RoverLoginVault.update(appContext) { it.copy(token = token) } }.isFailure)
            mutable.update { it.copy(loginNotSaved = true) }
    }

    fun forgetLogin() {
        viewModelScope.launch(Dispatchers.IO) { RoverLoginVault.forget(appContext) }
    }

    override fun positionSentence(): String? {
        val report = freshReport() ?: return null
        return NmeaGga.fromRover(report.base.latitude, report.base.longitude, report.base.rtk,
            LocalTime.now(ZoneOffset.UTC))
    }

    override fun sendCorrection(token: String, frame: ByteArray): Boolean = synchronized(benchLock) {
        if (freshReport() == null) return false
        val active = synchronized(connectionLock) { session } ?: return false
        val held = savedTokenIfEmpty(token)
        // Forgotten while corrections were running.
        if (!validRoverToken(held)) return false
        val command = roverCorrectionCommand(held, frame, "$correctionPrefix-${++correctionSequence}")
        runCatching { active.put(KeyExpr.tryFrom(command.key).getOrThrow(), command.payload).getOrThrow() }.isSuccess
    }

    override fun correctionRefusal(): String? = correctionRefused

    private fun freshReport(): RoverZenohTelemetry? {
        val current = state.value
        val receivedAtMs = current.receivedAtMs ?: return null
        return current.report.takeIf { SystemClock.elapsedRealtime() - receivedAtMs in 0..2_500 }
    }

    private fun record(change: RoverMessageLog.() -> Unit) = synchronized(messageLog) {
        messageLog.change()
        mutableLog.value = messageLog.snapshot()
    }

    fun clearEvents() = record { clearEvents() }

    /** Sends calibration requests only. It shares [benchLock] so that commands keep their order. */
    private fun calibrate(action: RoverCalibration.(Long) -> List<RoverBenchCommand>) {
        synchronized(benchLock) {
            val now = SystemClock.elapsedRealtime()
            val active = synchronized(connectionLock) { session }
            val sent = calibration.action(now).all { command ->
                active != null && runCatching {
                    active.put(KeyExpr.tryFrom(command.key).getOrThrow(), command.payload).getOrThrow()
                }.isSuccess
            }
            if (!sent) calibration.sessionClosed(now)
            mutableCalibration.value = calibration.status(now)
        }
    }

    /** The only place that sends drive commands to the rover. Payloads carry the token; never log them. */
    private fun bench(action: RoverBenchControl.(Long) -> List<RoverBenchCommand>) {
        synchronized(benchLock) {
            val now = SystemClock.elapsedRealtime()
            val active = synchronized(connectionLock) { session }
            val (urgent, ordinary) = bench.action(now).partition { it.urgent }
            val sent = ordinary.all { command ->
                active != null && runCatching {
                    active.put(KeyExpr.tryFrom(command.key).getOrThrow(), command.payload).getOrThrow()
                }.isSuccess
            } && (urgent.isEmpty() || active != null)
            if (active != null) urgent.forEach { sendStop(active, it) }
            // The rover's command timeout covers what we could not send; do not keep trying to drive.
            if (!sent) bench.sessionClosed(now)
            mutableBench.value = bench.status(now)
        }
    }

    /** E-stop and its clear share this one queue, so they arrive in the order they were tapped. It may wait on a jammed link, so it runs off the screen thread and outside [benchLock]. */
    private fun sendStop(active: Session, command: RoverBenchCommand) {
        viewModelScope.launch(stopSender) {
            val sent = runCatching {
                active.put(KeyExpr.tryFrom(command.key).getOrThrow(), command.payload, qos = STOP_QOS).getOrThrow()
            }.isSuccess
            if (!sent) synchronized(benchLock) {
                if (synchronized(connectionLock) { session } !== active) return@launch
                val now = SystemClock.elapsedRealtime()
                bench.sessionClosed(now)
                mutableBench.value = bench.status(now)
            }
        }
    }

    fun setHost(value: String) {
        if (!state.value.opening && !state.value.sessionOpen && value.length <= 45)
            mutable.update { it.copy(host = value.trim()) }
    }

    fun connect(account: String, password: String, selection: RoverTlsSelection,
        resolver: ContentResolver, port: Int = ZENOH_PORT): Boolean {
        if (!PRIVATE_CA_ZENOH_AVAILABLE) return false
        // Both or neither: a typed account must not be paired with the saved password.
        val saved = RoverLoginVault.login.takeIf { account.isEmpty() && password.isEmpty() && it.hasAccount }
        return connectWithMaterial(saved?.account ?: account, saved?.password ?: password,
            { if (selection.complete) selection.load(resolver) else RoverTlsVault.load() },
            selection.usable(RoverTlsVault.saved.value), port, saveTls = { RoverTlsVault.save(it) })
    }

    /** Fixture hook still follows the same TLS-only production path. */
    internal fun connectWithMaterial(account: String, password: String, loadTls: () -> RoverTls,
        hasTls: Boolean = true, port: Int = ZENOH_PORT,
        startMonitoring: (Context, String) -> Unit = { context, owner ->
            ConnectionKeepaliveService.start(context, owner)
        }, saveTls: ((RoverTlsIdentity) -> Unit)? = null): Boolean {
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
        val reservation = "zenoh-${UUID.randomUUID()}"
        if (!RoverReceiveLinkGate.tryAcquire(reservation, RoverReceiveLinkGate.Kind.SECURE_ZENOH)) {
            mutable.update { it.copy(message = "Disconnect T12 Bluetooth before you connect to the rover.") }
            return false
        }
        try {
            startMonitoring(appContext, reservation)
        } catch (_: Exception) {
            RoverReceiveLinkGate.release(reservation)
            mutable.update { it.copy(message = "Background monitoring could not start. Check app notification and service settings.") }
            return false
        }
        synchronized(connectionLock) { activeReservation = reservation }
        val token = ++generation
        remembersLogin = saveTls != null
        typedToken = null
        correctionRefused = null
        mutable.update { it.copy(opening = true, sessionOpen = false, report = null,
            receivedAtMs = null, accepted = 0, rejected = 0, rejectReason = null, certificatesNotSaved = false, loginNotSaved = false, message = "Opening read-only Zenoh session…") }
        readJob = viewModelScope.launch(Dispatchers.IO) {
            var candidate: Session? = null
            var declared: Subscriber<*>? = null
            var replies: Subscriber<*>? = null
            val replySamples = Channel<ByteArray>(8, BufferOverflow.DROP_OLDEST)
            var localTunnel: RoverZenohPrivateTunnel? = null
            var reason = "Zenoh session closed."
            var stage = "certificate loading"
            val samples = Channel<ByteArray>(8, BufferOverflow.DROP_OLDEST)
            val rateLock = Any()
            var windowStart = SystemClock.elapsedRealtime()
            var windowCount = 0
            val lastArrivalMs = AtomicLong()
            try {
                val tls = loadTls()
                // Checked here so that a bad file or saved identity gets its own message.
                tls.sslContext()
                stage = "private socket"
                localTunnel = RoverZenohPrivateTunnel(appContext, host, port, tls)
                val privateEndpoint = requireNotNull(localTunnel).endpoint
                synchronized(connectionLock) {
                    if (token == generation) tunnel = localTunnel
                }
                if (!isActive || token != generation) return@launch
                stage = "configuration"
                // The native client reaches only this app-private socket. The tunnel verifies
                // the selected CA and server IP SAN before any Zenoh bytes reach the rover.
                val config = Config.fromJson("""{
                    "mode":"client", "listen":{"endpoints":[]},
                    "connect":{"endpoints":[${JSONObject.quote(privateEndpoint)}],"exit_on_failure":true},
                    "scouting":{"multicast":{"enabled":false},"gossip":{"enabled":false}},
                    "transport":{
                        "link":{"protocols":["unixsock-stream"]},
                        "auth":{"usrpwd":{"user":${JSONObject.quote(account)},"password":${JSONObject.quote(password)}}}
                    }
                }""".trimIndent()).getOrThrow()
                stage = "secure connection"
                candidate = Zenoh.open(config).getOrThrow()
                if (!isActive || token != generation) return@launch
                val active = candidate
                synchronized(connectionLock) { if (token == generation) session = active }
                val key = KeyExpr.tryFrom(TELEMETRY_KEY).getOrThrow()
                stage = "subscription"
                declared = active.declareSubscriber(key, callback = { sample ->
                    if (token == generation) {
                        val now = SystemClock.elapsedRealtime()
                        lastArrivalMs.set(now)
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
                // Receive only. Missing replies must not affect telemetry, so a failure is ignored.
                replies = runCatching {
                    active.declareSubscriber(KeyExpr.tryFrom(REPLY_KEY).getOrThrow(), callback = { sample ->
                        runCatching { sample.payload.toBytes() }.onSuccess { if (it.size <= RoverCommandReplyParser.MAX_BYTES) replySamples.trySend(it) }
                        Unit
                    }).getOrThrow()
                }.getOrNull()
                if (!isActive || token != generation) return@launch
                mutable.update { it.copy(opening = false, sessionOpen = true,
                    message = CONNECTED_MESSAGE) }
                record { opened() }
                val openedAtMs = SystemClock.elapsedRealtime()
                val openedAtNs = System.nanoTime()
                // Saved only after the rover accepted it. A failure keeps this session and the files usable.
                if (tls is RoverTlsMaterial && saveTls != null) launch {
                    if (runCatching { saveTls(tls.identity()) }.isFailure && token == generation)
                        mutable.update { it.copy(certificatesNotSaved = true) }
                }
                if (saveTls != null) launch {
                    if (runCatching { RoverLoginVault.update(appContext) {
                            it.copy(host = host, account = account, password = password) } }.isFailure && token == generation)
                        mutable.update { it.copy(loginNotSaved = true) }
                }
                launch {
                    while (isActive && token == generation) {
                        bench { now -> tick(now) }; calibrate { now -> tick(now) }; delay(BENCH_TICK_MS)
                    }
                }
                // Handled off the Zenoh callback thread because bench() can send while holding its lock.
                launch {
                    for (bytes in replySamples) if (token == generation)
                        RoverCommandReplyParser.parse(bytes)?.let { reply ->
                            if (!reply.ok && reply.requestId.startsWith(correctionPrefix)) correctionRefused = reply.reason
                            var ownReason: String? = null
                            bench { ownReason = ownReplyReason(reply); observeReply(reply); emptyList() }
                            if (reply.ok && ownReason != null) saveTypedToken()
                            calibrate { ownReason = ownReason ?: ownReplyReason(reply); observeReply(reply); emptyList() }
                            record { reply(REPLY_KEY, bytes.size, reply, ownReason, SystemClock.elapsedRealtime()) }
                        }
                }
                val sourceClock = RoverSourceClock()
                while (isActive && token == generation) {
                    if (SystemClock.elapsedRealtime() -
                        maxOf(lastArrivalMs.get(), openedAtMs) >= TELEMETRY_SILENCE_CLOSE_MS) {
                        reason = "No rover telemetry for 10 seconds; session closed."
                        break
                    }
                    val bytes = withTimeoutOrNull(250) { samples.receive() }
                    if (bytes == null) {
                        if (localTunnel?.isOpen != true) {
                            lastTunnelDiagnostic = localTunnel?.diagnosticStage ?: "not_created"
                            val end = localTunnel?.endSnapshot
                            val endedAtNs = end?.firstAtNs ?: System.nanoTime()
                            reason = roverZenohTunnelClosedMessage(end?.first, end?.last,
                                java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(
                                    (endedAtNs - openedAtNs).coerceAtLeast(0L)),
                                localTunnel?.forwardedToRover ?: 0L,
                                localTunnel?.outboundAgeAtMs(endedAtNs))
                            break
                        }
                        val now = SystemClock.elapsedRealtime()
                        mutable.update { current ->
                            if (token == generation && roverZenohAge(now, current.receivedAtMs) == RoverZenohAge.LOST)
                                current.copy(report = null)
                            else current
                        }
                        continue
                    }
                    val unknown = RoverZenohTelemetryParser.unknownFields(bytes)
                    mutable.update { it.copy(unknownFields = unknown) }
                    val parsed = RoverZenohTelemetryParser.parse(bytes)?.following(state.value.report)
                    val fields = RoverMessageFields.of(bytes)
                    if (parsed == null || !sourceClock.accept(parsed.base.sourceEpochSeconds, SystemClock.elapsedRealtime())) {
                        val why = RoverZenohTelemetryParser.rejectReason(bytes)
                        val now = SystemClock.elapsedRealtime()
                        mutable.update {
                            // Refused messages can arrive without a pause, so old readings are cleared here too.
                            val lost = now - (it.receivedAtMs ?: openedAtMs) > 2_000
                            if (token != generation) it else it.copy(rejected = it.rejected + 1, rejectReason = why,
                                report = it.report.takeUnless { lost },
                                message = if (lost) UNREADABLE_MESSAGE else it.message)
                        }
                        record { rejected(TELEMETRY_KEY, bytes.size, fields, why, SystemClock.elapsedRealtime()) }
                        continue
                    }
                    val receivedAtMs = SystemClock.elapsedRealtime()
                    mutable.update { if (token != generation) it else it.copy(report = parsed, receivedAtMs = receivedAtMs,
                        accepted = it.accepted + 1, message = CONNECTED_MESSAGE) }
                    record { accepted(TELEMETRY_KEY, bytes.size, fields, parsed, receivedAtMs) }
                    bench { now -> if (token == generation)
                        observe(RoverBenchReport.from(parsed, receivedAtMs), now) else emptyList() }
                    calibrate { now -> if (token == generation) observe(parsed, receivedAtMs, now) else emptyList() }
                }
            } catch (failure: Exception) {
                lastTunnelDiagnostic = localTunnel?.diagnosticStage ?: "not_created"
                reason = if (stage == "certificate loading") roverTlsLoadFailureMessage(failure)
                    else if (stage == "secure connection") roverZenohConnectionFailureMessage(lastTunnelDiagnostic)
                    else "Zenoh $stage failed."
            } finally {
                samples.close()
                replySamples.close()
                // Stop and disarm while the session can still carry it. A newer session is left alone.
                if (token == generation) {
                    bench { now -> sessionClosed(now) }
                    calibrate { now -> sessionClosed(now) }
                }
                runCatching { declared?.close() }
                runCatching { replies?.close() }
                runCatching { candidate?.close() }
                runCatching { localTunnel?.close() }
                synchronized(connectionLock) {
                    if (subscriber === declared) subscriber = null
                    if (session === candidate) session = null
                    if (tunnel === localTunnel) tunnel = null
                    if (activeReservation == reservation) activeReservation = null
                }
                RoverReceiveLinkGate.release(reservation)
                ConnectionKeepaliveService.stop(appContext, reservation)
                if (token == generation) {
                    if (state.value.sessionOpen) record { closed(reason) }
                    mutable.update { it.copy(opening = false, sessionOpen = false,
                        report = null, receivedAtMs = null, message = reason) }
                }
            }
        }
        return true
    }

    fun disconnect() = disconnectWithReason("Disconnected by operator.")

    fun notificationPermissionRequired() {
        mutable.update { it.copy(message = "Allow notifications to keep rover monitoring visible in the background.") }
    }

    private fun disconnectWithReason(reason: String) {
        bench { now -> sessionClosed(now) }
        calibrate { now -> sessionClosed(now) }
        val (active, reservation) = synchronized(connectionLock) {
            generation++
            val current = Triple(subscriber, session, tunnel)
            val held = activeReservation
            subscriber = null; session = null; tunnel = null; activeReservation = null
            current to held
        }
        readJob?.cancel()
        runCatching { active.first?.close() }
        runCatching { active.second?.close() }
        runCatching { active.third?.close() }
        reservation?.let(RoverReceiveLinkGate::release)
        reservation?.let { ConnectionKeepaliveService.stop(appContext, it) }
        if (state.value.sessionOpen) record { closed(reason) }
        mutable.update { it.copy(opening = false, sessionOpen = false, report = null,
            receivedAtMs = null, message = reason) }
    }

    override fun onCleared() {
        disconnect()
        super.onCleared()
    }
}

@Composable
fun RoverZenohTelemetryScreen(model: RoverZenohTelemetryViewModel, t12Busy: Boolean = false) {
    val state by model.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resolver = context.contentResolver
    var account by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var tlsSelection by remember { mutableStateOf(RoverTlsSelection()) }
    val tlsSaved by RoverTlsVault.saved.collectAsStateWithLifecycle()
    val loginSaved by RoverLoginVault.saved.collectAsStateWithLifecycle()
    var typingLogin by remember { mutableStateOf(false) }
    val useSavedLogin = loginSaved.account && !typingLogin
    // The rover accepted what was typed, so the saved login is now that one.
    LaunchedEffect(state.sessionOpen) { if (state.sessionOpen) typingLogin = false }
    // The address can change with the network, so it is filled in but stays editable.
    LaunchedEffect(loginSaved.host) { if (state.host.isEmpty()) model.setHost(loginSaved.host) }
    var documentPickerOpen by remember { mutableStateOf(false) }
    var notificationPromptOpen by remember { mutableStateOf(false) }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationPromptOpen = false
        if (granted) {
            if (model.connect(account, password, tlsSelection, resolver)) {
                account = ""; password = ""; tlsSelection = RoverTlsSelection()
            }
        } else model.notificationPermissionRequired()
    }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && !documentPickerOpen && !notificationPromptOpen) {
                account = ""; password = ""; tlsSelection = RoverTlsSelection()
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer); account = ""; password = ""; tlsSelection = RoverTlsSelection() }
    }
    val now = rememberZenohDisplayNow(state.sessionOpen)
    val age = if (state.sessionOpen) roverZenohAge(now, state.receivedAtMs) else RoverZenohAge.LOST
    ScreenBody {
        ScreenHeader("Rover Zenoh telemetry", "Telemetry · rover/v1/telemetry · port 7447")
        Text("Enter these once. After the first successful connection this phone keeps them, and next time you only tap Connect. Change the address if the rover gets a new one. This screen sends no commands. Bench control on Drive uses the same connection once unlocked.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        if (t12Busy) Text("Disconnect T12 Bluetooth before you connect to the rover.",
            color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.testTag("rover-zenoh-other-link"))
        val credentialsEnabled = PRIVATE_CA_ZENOH_AVAILABLE && !state.opening && !state.sessionOpen
        if (state.sessionOpen) {
            OutlinedButton(onClick = model::disconnect,
                modifier = Modifier.testTag("rover-zenoh-disconnect")) { Text("Disconnect") }
        } else {
            if (useSavedLogin) SavedDetailRow("The rover account and password are saved on this phone.",
                "rover-login", credentialsEnabled) { typingLogin = true }
            else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context,
                                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                            notificationPromptOpen = true
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else if (model.connect(account, password, tlsSelection, resolver)) {
                            account = ""; password = ""; tlsSelection = RoverTlsSelection()
                        }
                    }, enabled = credentialsEnabled && !t12Busy && (useSavedLogin || account.isNotBlank() && password.isNotEmpty()) && tlsSelection.usable(tlsSaved),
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
        if (state.loginNotSaved) Text("This phone could not save the login. You must type it again next time.",
            color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("rover-login-not-saved"))
        if (loginSaved.any) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text("Anyone who can unlock this phone and open this app can use the saved details to control the rover.",
                Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            OutlinedButton(model::forgetLogin, Modifier.testTag("rover-login-forget")) { Text("Forget saved details") }
        }
        if (state.certificatesNotSaved) Text("This phone could not save the certificates. Keep the three files for next time.",
            color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("rover-tls-not-saved"))
        Text(when (age) {
            RoverZenohAge.WAITING -> "Waiting for telemetry"
            RoverZenohAge.FRESH -> "Recent telemetry"
            RoverZenohAge.STALE -> "Telemetry stale · over 1 second old"
            RoverZenohAge.LOST -> "No current telemetry"
        }, style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("rover-zenoh-freshness"))
        if (age == RoverZenohAge.FRESH) state.report?.let { report ->
            val base = report.base
            Text("Mode: ${roverModeName(base.mode)} · Motors: ${if (base.armed) "Armed" else "Disarmed"} · Set by: ${roverSourceName(report.modeSource)}")
            Text("E-stop: ${if (base.estop) "Active" else "Not reported active"}")
            Text("GPS: ${roverRtkName(base.rtk)} · GPS speed: ${roverSpeedText(report.progress)}")
            Text("Faults: ${base.faults.joinToString { roverFaultHelp(it, report.faultMode).title }.ifEmpty { "None reported" }}")
            Text("Rover parts · the age of each value is not known", style = MaterialTheme.typography.titleSmall)
            val values = report.components?.values
            if (values == null) Text("No report on parts yet")
            else values.forEach { (name, value) -> Text("${roverComponentName(name)}: ${roverWords(value)}") }
        }
        if (state.sessionOpen && state.accepted + state.rejected > 0)
            Text("Fields this app does not know: ${state.unknownFields ?: "none"}",
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("rover-zenoh-unknown-fields"))
        state.rejectReason?.let {
            Text("Last message rejected because: $it", color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("rover-zenoh-reject-reason"))
        }
        Text("Accepted samples: ${state.accepted} · Rejected samples: ${state.rejected}",
            style = MaterialTheme.typography.bodySmall)
        Text("Readings clear after 2.5 seconds without valid telemetry or on disconnect. Monitoring continues in the background with a notification. Bench control locks when you leave Drive. RTK corrections are sent only from the NTRIP page, when you turn them on.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
