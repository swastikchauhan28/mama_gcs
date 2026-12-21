package com.mamadrones.gcs.presentation.screens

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
import com.mamadrones.gcs.data.rtk.Rtcm3Framer
import dagger.hilt.android.lifecycle.HiltViewModel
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
    val events: List<CasterEvent> = emptyList(),
)

/** Receives and validates a bounded caster stream. This class has no rover output. */
internal class NtripCasterMonitorLoop(
    private val client: NtripCasterClient,
    private val elapsedNow: () -> Long,
    private val onAccepted: (NtripStreamSnapshot) -> Unit,
    private val onSample: (NtripStreamSnapshot, Long) -> Unit,
) {
    suspend fun run() {
        val status = NtripStreamStatus(elapsedNow())
        val framer = Rtcm3Framer()
        try {
            client.open().use { input ->
                val acceptedAt = elapsedNow()
                status.recordConnected(acceptedAt)
                onAccepted(status.snapshot(acceptedAt))
                val buffer = ByteArray(2048)
                var windowStarted = acceptedAt
                var windowBytes = 0
                while (currentCoroutineContext().isActive) {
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
                    framer.feed(buffer.copyOf(count)).forEach(status::recordValidated)
                    onSample(status.snapshot(now), framer.rejectedFrames)
                }
            }
        } finally { client.close() }
    }

    private companion object { const val MAX_BYTES_PER_MINUTE = 256 * 1024 }
}

@HiltViewModel
class NtripCasterMonitorViewModel @Inject constructor() : ViewModel() {
    private val mutable = MutableStateFlow(NtripCasterUiState())
    val state = mutable.asStateFlow()
    private val clientLock = Any()
    @Volatile private var generation = 0L
    private var client: NtripCasterClient? = null
    private var job: Job? = null

    /** Returns only fixed, credential-free validation guidance. */
    fun checkFormat(rawUrl: String, allowHttp: Boolean): String {
        val settings = try { NtripSettings.parse(rawUrl) }
            catch (error: NtripUrlFormatException) { return error.message ?: "Check the NTRIP URL format." }
        return if (settings.scheme == NtripScheme.HTTP && !allowHttp)
            "URL format valid. Allow unencrypted HTTP for this session before connecting."
        else "URL format valid. No caster request was sent."
    }

    fun start(rawUrl: String, allowHttp: Boolean, compatibleRequest: Boolean): String? {
        if (state.value.connecting || state.value.connected) return "Stop the current session first."
        val settings = try { NtripSettings.parse(rawUrl) }
            catch (error: NtripUrlFormatException) { return error.message ?: "Check the NTRIP URL format." }
        if (settings.scheme == NtripScheme.HTTP && !allowHttp)
            return "Allow unencrypted HTTP for this session before connecting."
        val candidate = NtripCasterClient(settings, allowHttp,
            if (compatibleRequest) NtripRequestProfile.MISSION_PLANNER_1_3_83 else NtripRequestProfile.MAMA_GCS)
        val token = synchronized(clientLock) {
            generation++
            client = candidate
            generation
        }
        mutable.value = NtripCasterUiState(connecting = true, message = "Connecting to caster…",
            events = listOf(event("Caster connection requested")))
        job = viewModelScope.launch(Dispatchers.IO) {
            try {
                NtripCasterMonitorLoop(candidate, SystemClock::elapsedRealtime,
                    onAccepted = { snapshot -> updateCurrent(token) {
                        it.copy(connecting = false, connected = true,
                            message = "Caster accepted. Waiting for RTCM bytes.", stream = snapshot,
                            events = addEvent(it.events, "Caster accepted"))
                    } },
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
