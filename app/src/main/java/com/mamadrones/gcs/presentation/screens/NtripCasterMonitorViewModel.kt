package com.mamadrones.gcs.presentation.screens

import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mamadrones.gcs.data.rtk.NtripCasterClient
import com.mamadrones.gcs.data.rtk.NtripRequestProfile
import com.mamadrones.gcs.data.rtk.NtripScheme
import com.mamadrones.gcs.data.rtk.NtripSettings
import com.mamadrones.gcs.data.rtk.NtripStreamSnapshot
import com.mamadrones.gcs.data.rtk.NtripStreamStatus
import com.mamadrones.gcs.data.rtk.NtripUrlFormatException
import com.mamadrones.gcs.data.rtk.RoverCorrectionLink
import com.mamadrones.gcs.data.rtk.Rtcm3Framer
import com.mamadrones.gcs.data.transport.RoverLoginVault
import com.mamadrones.gcs.data.transport.validRoverToken
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.net.SocketTimeoutException
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Fixed text and timing only. Never put a URL, GGA sentence, coordinate or packet in UI state. */
data class CasterEvent(val epochMillis: Long, val label: String)

data class NtripCasterUiState(
    val connecting: Boolean = false,
    val connected: Boolean = false,
    val message: String = "NTRIP stopped.",
    val stream: NtripStreamSnapshot = NtripStreamSnapshot(),
    val rejectedFrames: Long = 0,
    val toRover: Boolean = false,
    val sentToRover: Long = 0,
    val heldBack: Long = 0,
    val positionSent: Long = 0,
    val roverRefusal: String? = null,
    val events: List<CasterEvent> = emptyList(),
)

/**
 * Receives and validates a bounded caster stream. Rover output happens only through [forward], and the
 * position leaves the phone only through [position]; both are absent unless the operator chose them.
 */
internal class NtripCasterMonitorLoop(
    private val client: NtripCasterClient,
    private val elapsedNow: () -> Long,
    private val onAccepted: (NtripStreamSnapshot) -> Unit,
    private val onSample: (NtripStreamSnapshot, Long) -> Unit,
    private val position: (() -> String?)? = null,
    private val onPositionSent: () -> Unit = {},
    private val forward: ((ByteArray) -> Boolean)? = null,
    private val onForwarded: (Boolean) -> Unit = {},
) {
    suspend fun run() {
        val status = NtripStreamStatus(elapsedNow())
        val framer = Rtcm3Framer()
        try {
            val first = position?.invoke()
            client.open(first).use { input ->
                val acceptedAt = elapsedNow()
                var positionAt: Long? = null
                if (first != null) { positionAt = acceptedAt; onPositionSent() }
                status.recordConnected(acceptedAt)
                onAccepted(status.snapshot(acceptedAt))
                val buffer = ByteArray(2048)
                var windowStarted = acceptedAt
                var windowBytes = 0
                while (currentCoroutineContext().isActive) {
                    if (positionAt?.let { elapsedNow() - it >= GGA_PERIOD_MS } != false) position?.invoke()?.let {
                        client.sendGga(it)
                        positionAt = elapsedNow()
                        onPositionSent()
                    }
                    val count = try { input.read(buffer) } catch (_: SocketTimeoutException) {
                        onSample(status.snapshot(elapsedNow()), framer.rejectedFrames)
                        continue
                    }
                    if (count < 0) throw IOException("Caster closed stream.")
                    val now = elapsedNow()
                    if (now - windowStarted >= 60_000) { windowStarted = now; windowBytes = 0 }
                    windowBytes += count
                    if (windowBytes > MAX_BYTES_PER_MINUTE)
                        throw IOException("Caster data rate limit exceeded.")
                    status.recordInput(count, now)
                    framer.feed(buffer.copyOf(count)).forEach { frame ->
                        status.recordValidated(frame)
                        forward?.let { onForwarded(it(frame.bytes)) }
                    }
                    onSample(status.snapshot(now), framer.rejectedFrames)
                }
            }
        } finally { client.close() }
    }

    private companion object {
        const val MAX_BYTES_PER_MINUTE = 256 * 1024
        const val GGA_PERIOD_MS = 5_000L
    }
}

@HiltViewModel
class NtripCasterMonitorViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
) : ViewModel() {
    private val mutable = MutableStateFlow(NtripCasterUiState())
    val state = mutable.asStateFlow()
    private val clientLock = Any()
    @Volatile private var generation = 0L
    private var client: NtripCasterClient? = null
    private var job: Job? = null

    private fun savedUrlIfEmpty(typed: String) = typed.ifEmpty { RoverLoginVault.login.casterUrl }

    /** Returns only fixed, credential-free validation guidance. */
    fun checkFormat(rawUrl: String, allowHttp: Boolean): String {
        val settings = try { NtripSettings.parse(savedUrlIfEmpty(rawUrl)) }
            catch (error: NtripUrlFormatException) { return error.message ?: "Check the NTRIP URL format." }
        return if (settings.scheme == NtripScheme.HTTP && !allowHttp)
            "URL format valid. Allow unencrypted HTTP for this session before connecting."
        else "URL format valid. No caster request was sent."
    }

    fun start(rawUrl: String, allowHttp: Boolean, compatibleRequest: Boolean,
        rover: RoverCorrectionLink? = null, roverToken: String = ""): String? {
        if (state.value.connecting || state.value.connected) return "Stop the current session first."
        val url = savedUrlIfEmpty(rawUrl)
        val settings = try { NtripSettings.parse(url) }
            catch (error: NtripUrlFormatException) { return error.message ?: "Check the NTRIP URL format." }
        if (settings.scheme == NtripScheme.HTTP && !allowHttp)
            return "Allow unencrypted HTTP for this session before connecting."
        if (rover != null && !validRoverToken(roverToken.ifEmpty { RoverLoginVault.login.token })) return "Enter a valid rover command token."
        val candidate = NtripCasterClient(settings, allowHttp,
            if (compatibleRequest) NtripRequestProfile.MISSION_PLANNER_1_3_83 else NtripRequestProfile.MAMA_GCS)
        val token = synchronized(clientLock) {
            generation++
            client = candidate
            generation
        }
        mutable.value = NtripCasterUiState(connecting = true, toRover = rover != null, message = "Connecting to caster…",
            events = listOf(event("Caster connection requested")))
        job = viewModelScope.launch(Dispatchers.IO) {
            try {
                NtripCasterMonitorLoop(candidate, SystemClock::elapsedRealtime,
                    onAccepted = { snapshot ->
                        updateCurrent(token) {
                            it.copy(connecting = false, connected = true,
                                message = "Caster accepted. Waiting for RTCM bytes.", stream = snapshot,
                                events = addEvent(it.events, "Caster accepted"))
                        }
                        // Only an address the caster accepted is kept.
                        if (runCatching { RoverLoginVault.update(appContext) { it.copy(casterUrl = url) } }.isFailure)
                            updateCurrent(token) { it.copy(events = addEvent(it.events, "Address could not be saved")) }
                    },
                    onSample = { snapshot, rejected -> updateCurrent(token) {
                        val first = it.stream.casterBytesTotal == 0L && snapshot.casterBytesTotal > 0L
                        it.copy(stream = snapshot, rejectedFrames = rejected,
                            message = when {
                                snapshot.casterBytesTotal == 0L -> it.message
                                snapshot.casterBitsPerSecond == 0L -> "Caster connected; no recent data."
                                else -> "Receiving caster data."
                            },
                            events = if (first) addEvent(it.events, "First caster bytes received") else it.events)
                    } },
                    position = rover?.let { it::positionSentence },
                    onPositionSent = { updateCurrent(token) { it.copy(positionSent = it.positionSent + 1) } },
                    forward = rover?.let { link -> { frame ->
                        // Stop or a newer session ends forwarding at once.
                        token == generation && link.sendCorrection(roverToken, frame)
                    } },
                    onForwarded = { sent -> updateCurrent(token) {
                        it.copy(sentToRover = it.sentToRover + if (sent) 1 else 0,
                            heldBack = it.heldBack + if (sent) 0 else 1,
                            roverRefusal = rover?.correctionRefusal())
                    } },
                ).run()
            } catch (_: CancellationException) {
                // Explicit Stop owns the final state.
            } catch (error: Exception) {
                updateCurrent(token) {
                    it.copy(connecting = false, connected = false,
                        message = failureText(error),
                        stream = it.stream.ended(SystemClock.elapsedRealtime()),
                        events = addEvent(it.events, "Caster session ended"))
                }
            } finally {
                candidate.close()
                synchronized(clientLock) { if (client === candidate) client = null }
            }
        }
        return null
    }

    fun stop() {
        val closing = synchronized(clientLock) {
            generation++
            client.also { client = null }
        }
        closing?.close()
        job?.cancel()
        mutable.update {
            if (!it.connecting && !it.connected) it
            else it.copy(connecting = false, connected = false,
                message = "Stopped by operator.", stream = it.stream.ended(SystemClock.elapsedRealtime()),
                events = addEvent(it.events, "Stopped by operator"))
        }
    }

    override fun onCleared() {
        stop()
        super.onCleared()
    }

    private fun updateCurrent(token: Long, transform: (NtripCasterUiState) -> NtripCasterUiState) {
        mutable.update { if (token == generation) transform(it) else it }
    }

    private fun event(label: String) = CasterEvent(System.currentTimeMillis(), label)
    private fun addEvent(events: List<CasterEvent>, label: String) =
        (events + event(label)).takeLast(24)

    private fun failureText(error: Exception): String = when (error.message) {
        "NTRIP caster returned HTTP 401." -> "Caster rejected the account (HTTP 401)."
        "NTRIP caster returned HTTP 403." -> "Caster denied this mountpoint (HTTP 403)."
        "NTRIP caster returned HTTP 404." -> "Mountpoint was not found (HTTP 404)."
        "Caster closed stream." -> "Caster closed the stream."
        "Caster data rate limit exceeded." -> "Caster stream exceeded the 256 KiB/min limit."
        else -> "Caster connection or stream failed. Check access and network, then retry."
    }
}
