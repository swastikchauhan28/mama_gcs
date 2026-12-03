package com.mamadrones.gcs.presentation.screens

import androidx.lifecycle.*
import com.mamadrones.gcs.data.mavlink.MavlinkSessionFactory
import com.mamadrones.gcs.data.repository.VehicleRepositoryImpl
import com.mamadrones.gcs.data.rtk.MavlinkRtcmEncoder
import com.mamadrones.gcs.data.rtk.NmeaGga
import com.mamadrones.gcs.data.rtk.NtripCasterClient
import com.mamadrones.gcs.data.rtk.NtripScheme
import com.mamadrones.gcs.data.rtk.NtripSettings
import com.mamadrones.gcs.data.rtk.NtripRequestProfile
import com.mamadrones.gcs.data.rtk.NtripUrlFormatException
import com.mamadrones.gcs.data.rtk.Rtcm3Framer
import com.mamadrones.gcs.data.rtk.NtripStreamSnapshot
import com.mamadrones.gcs.data.rtk.NtripStreamStatus
import com.mamadrones.gcs.data.rtk.RtkSessionSnapshot
import com.mamadrones.gcs.data.rtk.RtkLogEvent
import com.mamadrones.gcs.data.rtk.RtkSessionLog
import com.mamadrones.gcs.data.transport.TelemetryLinkGate
import com.mamadrones.gcs.data.transport.bluetooth.*
import com.mamadrones.gcs.domain.model.TelemetryLinkKind
import com.mamadrones.gcs.domain.model.TransportStatus
import com.mamadrones.gcs.domain.model.ConnectionState
import com.mamadrones.gcs.domain.model.VehicleState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import java.io.IOException
import java.net.SocketTimeoutException
import java.time.LocalTime
import java.time.ZoneOffset
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class ClassicNtripState(
    val active: Boolean = false,
    val status: String = "Stopped",
    val target: String? = null,
    val sendsGga: Boolean = false,
    val requestProfile: NtripRequestProfile = NtripRequestProfile.MAMA_GCS,
    val sent: Long = 0,
    val rejected: Long = 0,
    val stream: NtripStreamSnapshot = NtripStreamSnapshot(),
    val logEntries: RtkSessionSnapshot = RtkSessionSnapshot(),
)

/** A receipt from an earlier socket or another active link cannot open correction forwarding. */
internal fun freshClassicCorrectionSource(active: Boolean, connection: ConnectionState,
    vehicle: VehicleState, nowElapsedMillis: Long): Boolean {
    val opened = connection.connectedAtElapsedMillis ?: return false
    val heartbeatAt = vehicle.lastHeartbeatAtElapsedMillis ?: return false
    return active && connection.status == TransportStatus.OPEN && vehicle.connected &&
        vehicle.systemId?.let { it in 1..255 } == true && vehicle.mavlinkDiagnostics.active &&
        vehicle.mavlinkDiagnostics.linkKind == TelemetryLinkKind.CLASSIC &&
        heartbeatAt >= opened && nowElapsedMillis - heartbeatAt in 0..5_000
}

data class ClassicBluetoothUiState(
    val peers: List<ClassicBluetoothPeer> = emptyList(),
    val loaded: Boolean = false,
    val error: String? = null,
    val link: ClassicLinkState = ClassicLinkState(),
    val ntrip: ClassicNtripState = ClassicNtripState(),
)

@HiltViewModel
class ClassicBluetoothViewModel @Inject constructor(
    private val devices: ClassicBluetoothDevices,
    sessionFactory: MavlinkSessionFactory,
    gate: TelemetryLinkGate,
    private val vehicleRepository: VehicleRepositoryImpl,
) : ViewModel(), DefaultLifecycleObserver {
    private val controller = ClassicTelemetryController(devices::createTransport, sessionFactory, viewModelScope, gate)
    private val discovery = MutableStateFlow(ClassicBluetoothUiState())
    private val ntrip = MutableStateFlow(ClassicNtripState())
    val state = combine(discovery, controller.state, ntrip) { discoveryState, link, corrections ->
        discoveryState.copy(link = link, ntrip = corrections)
    }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ClassicBluetoothUiState())
    @Volatile private var ntripAttempt = 0L
    @Volatile private var ntripJob: Job? = null
    @Volatile private var caster: NtripCasterClient? = null
    @Volatile private var activeNtripLog: RtkSessionLog? = null

    init {
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
        viewModelScope.launch {
            controller.state.collect { link ->
                if (!link.active && ntrip.value.active) stopNtrip()
            }
        }
    }

    fun refresh() {
        try {
            discovery.value = ClassicBluetoothUiState(peers = devices.pairedDevices(), loaded = true)
        } catch (error: Exception) {
            discovery.value = ClassicBluetoothUiState(loaded = true,
                error = error.message ?: "Could not list paired Bluetooth devices.")
        }
    }

    fun permissionDenied() {
        discovery.value = ClassicBluetoothUiState(error = "Nearby devices permission was denied. Allow it in Android app settings to use Bluetooth Classic.")
    }

    fun connect(peer: ClassicBluetoothPeer) {
        if (discovery.value.peers.none { it == peer }) return
        discovery.update { it.copy(error = null) }
        try { controller.connect(peer) }
        catch (error: Exception) { discovery.update { it.copy(error = error.message ?: "Cannot open Bluetooth link.") } }
    }

    private fun hasFreshClassicHeartbeat(link: BluetoothTransport): Boolean {
        return controller.currentCorrectionLink() === link && freshClassicCorrectionSource(
            controller.state.value.active, link.connectionState.value,
            vehicleRepository.vehicleState.value, android.os.SystemClock.elapsedRealtime())
    }

    private fun currentGga(link: BluetoothTransport): String? {
        if (!hasFreshClassicHeartbeat(link)) return null
        val gps = vehicleRepository.vehicleState.value.gps
        val opened = link.connectionState.value.connectedAtElapsedMillis ?: return null
        if ((gps.lastUpdatedAtElapsedMillis ?: return null) < opened) return null
        return NmeaGga.fromCube(gps, android.os.SystemClock.elapsedRealtime(), LocalTime.now(ZoneOffset.UTC))
    }

    /** Raw caster URL lives only in the prompt and this call; state holds a credential-free target. */
    fun startNtrip(remoteUrl: String, allowPlainHttp: Boolean, sendGga: Boolean,
        useMissionPlannerProfile: Boolean): String? {
        if (ntrip.value.active) return "NTRIP is already active."
        // Syntax is checked locally so an operator can correct it without opening any link.
        val settings = try { NtripSettings.parse(remoteUrl) }
            catch (error: NtripUrlFormatException) { return error.message }
        if (settings.scheme == NtripScheme.HTTP && !allowPlainHttp)
            return "HTTP sends the caster password without encryption. Check the session opt-in to continue."
        val link = controller.currentCorrectionLink()
            ?: return "Connect Bluetooth Classic and wait for a fresh Cube heartbeat first."
        if (!hasFreshClassicHeartbeat(link)) return "Wait for a fresh Cube heartbeat on this Bluetooth session."
        val initialGga = if (sendGga) currentGga(link)
            ?: return "Fresh Cube GPS 3D fix is required to send VRS GGA." else null
        val attempt = ++ntripAttempt
        val requestProfile = if (useMissionPlannerProfile) NtripRequestProfile.MISSION_PLANNER_1_3_83
            else NtripRequestProfile.MAMA_GCS
        val client = NtripCasterClient(settings, allowPlainHttp, requestProfile)
        caster = client
        val startedAt = android.os.SystemClock.elapsedRealtime()
        val log = RtkSessionLog(startedAt)
        activeNtripLog = log
        val firstRows = log.capture(RtkLogEvent.STARTED, NtripStreamSnapshot(), 0,
            vehicleRepository.vehicleState.value.gps, startedAt, System.currentTimeMillis())
        ntrip.value = ClassicNtripState(active = true, status = "Connecting to NTRIP caster",
            target = settings.displayTarget, sendsGga = sendGga, requestProfile = requestProfile,
            logEntries = firstRows)
        val job = viewModelScope.launch(Dispatchers.IO, start = CoroutineStart.LAZY) {
            val framer = Rtcm3Framer()
            val encoder = MavlinkRtcmEncoder()
            val stream = NtripStreamStatus(android.os.SystemClock.elapsedRealtime())
            try {
                client.open(initialGga).use { input ->
                    if (attempt != ntripAttempt) return@use
                    val connectedAt = android.os.SystemClock.elapsedRealtime()
                    stream.recordConnected(connectedAt)
                    val connectedSnapshot = stream.snapshot(connectedAt)
                    var rows = log.capture(RtkLogEvent.CASTER_ACCEPTED, connectedSnapshot, 0,
                        vehicleRepository.vehicleState.value.gps, connectedAt, System.currentTimeMillis())
                    if (sendGga) rows = log.capture(RtkLogEvent.GGA_WRITTEN, connectedSnapshot, 0,
                        vehicleRepository.vehicleState.value.gps, connectedAt, System.currentTimeMillis())
                    ntrip.update { if (attempt == ntripAttempt) it.copy(
                        status = "Caster connected; waiting for validated RTCM",
                        stream = connectedSnapshot, logEntries = rows) else it }
                    val buffer = ByteArray(2048)
                    var windowStarted = android.os.SystemClock.elapsedRealtime()
                    var windowBytes = 0
                    var lastGgaAt = windowStarted
                    while (isActive && attempt == ntripAttempt && hasFreshClassicHeartbeat(link)) {
                        val now = android.os.SystemClock.elapsedRealtime()
                        if (sendGga && now - lastGgaAt >= 10_000) {
                            client.sendGga(currentGga(link)
                                ?: throw IOException("Fresh Cube GPS position unavailable for VRS GGA."))
                            lastGgaAt = now
                            val ggaRows = log.capture(RtkLogEvent.GGA_WRITTEN, stream.snapshot(now),
                                framer.rejectedFrames, vehicleRepository.vehicleState.value.gps,
                                now, System.currentTimeMillis())
                            ntrip.update { if (attempt == ntripAttempt) it.copy(logEntries = ggaRows) else it }
                        }
                        val count = try { input.read(buffer) } catch (_: SocketTimeoutException) {
                            val idleAt = android.os.SystemClock.elapsedRealtime()
                            val idleSnapshot = stream.snapshot(idleAt)
                            val idleRows = log.capture(null, idleSnapshot, framer.rejectedFrames,
                                vehicleRepository.vehicleState.value.gps, idleAt, System.currentTimeMillis())
                            ntrip.update { if (attempt == ntripAttempt) it.copy(stream = idleSnapshot,
                                logEntries = idleRows) else it }
                            continue
                        }
                        if (count < 0) throw IOException("NTRIP caster closed the stream.")
                        val receivedAt = android.os.SystemClock.elapsedRealtime()
                        val firstData = stream.snapshot(receivedAt).casterBytesTotal == 0L
                        stream.recordInput(count, receivedAt)
                        if (firstData && count > 0) {
                            val firstDataRows = log.capture(RtkLogEvent.FIRST_CASTER_DATA,
                                stream.snapshot(receivedAt), framer.rejectedFrames,
                                vehicleRepository.vehicleState.value.gps, receivedAt, System.currentTimeMillis())
                            ntrip.update { if (attempt == ntripAttempt) it.copy(logEntries = firstDataRows) else it }
                        }
                        if (receivedAt - windowStarted >= 60_000) { windowStarted = receivedAt; windowBytes = 0 }
                        windowBytes += count
                        if (windowBytes > MAX_NTRIP_BYTES_PER_MINUTE)
                            throw IOException("NTRIP stream exceeded the 256 KiB/min safety limit.")
                        framer.feed(buffer.copyOf(count)).forEach { frame ->
                            stream.recordValidated(frame)
                            if (attempt != ntripAttempt || !hasFreshClassicHeartbeat(link))
                                throw IOException("Cube heartbeat or Bluetooth link lost.")
                            if (sendGga && currentGga(link) == null)
                                throw IOException("Fresh Cube GPS position unavailable for VRS GGA.")
                            link.sendCorrection(frame, encoder)
                            stream.recordForwarded(frame, android.os.SystemClock.elapsedRealtime())
                            if (stream.snapshot(receivedAt).forwardedFrames == 1L) {
                                val firstForwardRows = log.capture(RtkLogEvent.FIRST_RTCM_FORWARDED,
                                    stream.snapshot(receivedAt), framer.rejectedFrames,
                                    vehicleRepository.vehicleState.value.gps, receivedAt, System.currentTimeMillis())
                                ntrip.update { if (attempt == ntripAttempt) it.copy(logEntries = firstForwardRows) else it }
                            }
                            ntrip.update { if (attempt == ntripAttempt) it.copy(sent = it.sent + 1,
                                status = "Forwarding validated RTCM; Cube acceptance unverified") else it }
                        }
                        val sampleAt = android.os.SystemClock.elapsedRealtime()
                        val sample = stream.snapshot(sampleAt)
                        val sampleRows = log.capture(null, sample, framer.rejectedFrames,
                            vehicleRepository.vehicleState.value.gps, sampleAt, System.currentTimeMillis())
                        ntrip.update { if (attempt == ntripAttempt) it.copy(rejected = framer.rejectedFrames,
                            stream = sample, logEntries = sampleRows) else it }
                    }
                    if (isActive) throw IOException("Cube heartbeat or Bluetooth link lost.")
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) {
                val failedAt = android.os.SystemClock.elapsedRealtime()
                val failedRows = log.capture(RtkSessionLog.failureEvent(error), stream.snapshot(failedAt),
                    framer.rejectedFrames, vehicleRepository.vehicleState.value.gps,
                    failedAt, System.currentTimeMillis())
                ntrip.update { if (attempt == ntripAttempt) it.copy(status =
                    if (error is IOException) error.message ?: "NTRIP stopped." else "NTRIP connection failed.",
                    logEntries = failedRows) else it }
            } finally {
                client.close()
                if (caster === client) caster = null
                if (activeNtripLog === log) activeNtripLog = null
                if (attempt == ntripAttempt) ntripJob = null
                val endedAt = android.os.SystemClock.elapsedRealtime()
                ntrip.update { if (attempt == ntripAttempt) it.copy(active = false,
                    stream = stream.snapshot(endedAt).ended(endedAt)) else it }
            }
        }
        ntripJob = job
        job.start()
        return null
    }

    fun stopNtrip() {
        val stoppedAt = android.os.SystemClock.elapsedRealtime()
        ++ntripAttempt
        ntripJob?.cancel(); ntripJob = null
        caster?.close(); caster = null
        val log = activeNtripLog
        activeNtripLog = null
        ntrip.update { it.copy(active = false, status = "Stopped", target = null, sendsGga = false,
            stream = if (it.active) it.stream.ended(stoppedAt) else it.stream,
            logEntries = if (it.active && log != null) log.capture(RtkLogEvent.STOPPED, it.stream,
                it.rejected, vehicleRepository.vehicleState.value.gps, stoppedAt,
                System.currentTimeMillis()) else it.logEntries) }
    }

    fun disconnect() { stopNtrip(); controller.disconnect() }
    override fun onStop(owner: LifecycleOwner) = disconnect()
    override fun onCleared() {
        ProcessLifecycleOwner.get().lifecycle.removeObserver(this)
        disconnect()
    }

    private companion object { const val MAX_NTRIP_BYTES_PER_MINUTE = 256 * 1024 }
}
