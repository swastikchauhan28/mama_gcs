package com.mamadrones.gcs.data.rtk

import com.mamadrones.gcs.domain.model.GpsFix
import com.mamadrones.gcs.domain.model.GpsState
import java.io.IOException
import java.util.ArrayDeque

/** Fixed categories keep arbitrary caster/transport error text out of the diagnostic log. */
enum class RtkLogEvent {
    STARTED, CASTER_ACCEPTED, GGA_WRITTEN, FIRST_CASTER_DATA, FIRST_RTCM_FORWARDED,
    GPS_FIX_CHANGED, SAMPLE, CASTER_IDLE, CASTER_RESUMED, RTCM_OUTPUT_IDLE,
    RTCM_OUTPUT_RESUMED, CASTER_CLOSED, GPS_UNAVAILABLE, LINK_LOST,
    INPUT_LIMIT, CASTER_REJECTED, CONNECTION_FAILED, STOPPED,
}

/** One numeric observation. It deliberately has no URL, position, packet or free-text field. */
data class RtkLogEntry(
    val atEpochMillis: Long,
    val elapsedMillis: Long,
    val event: RtkLogEvent,
    val casterBitsPerSecond: Long,
    val forwardedBitsPerSecond: Long,
    val casterBytesTotal: Long,
    val validatedFrames: Long,
    val forwardedFrames: Long,
    val rejectedFrames: Long,
    val gpsFix: GpsFix,
    val gpsFresh: Boolean,
    val satellites: Int?,
    val hdop: Double?,
    val gpsAgeMillis: Long?,
    val ggaWrites: Int,
    val observedGroups: Set<RtcmSignalGroup>,
)

/** Immutable UI handoff. Both histories are bounded and disappear with this NTRIP attempt. */
data class RtkSessionSnapshot(
    val latest: RtkLogEntry? = null,
    val events: List<RtkLogEntry> = emptyList(),
    val samples: List<RtkLogEntry> = emptyList(),
    val droppedEvents: Long = 0,
    val droppedSamples: Long = 0,
    val currentFixDurationMillis: Long = 0,
    val casterAccepted: Boolean = false,
)

/** Separating routine samples from events prevents frequent GGA writes from evicting fix changes. */
class RtkSessionLog(private val startedAtElapsedMillis: Long) {
    private val events = ArrayDeque<RtkLogEntry>(MAX_EVENTS)
    private val samples = ArrayDeque<RtkLogEntry>(MAX_SAMPLES)
    private var eventView: List<RtkLogEntry> = emptyList()
    private var sampleView: List<RtkLogEntry> = emptyList()
    private var droppedEvents = 0L
    private var droppedSamples = 0L
    private var lastSampleAt: Long? = null
    private var lastFix: GpsFix? = null
    private var fixSince = startedAtElapsedMillis
    private var ggaWrites = 0
    private var acceptedAt: Long? = null
    private var lastCasterBytes = 0L
    private var lastCasterDataAt: Long? = null
    private var casterIdle = false
    private var lastForwardedFrames = 0L
    private var lastForwardedAt: Long? = null
    private var outputIdle = false

    @Synchronized
    fun capture(event: RtkLogEvent?, stream: NtripStreamSnapshot, rejectedFrames: Long,
        gps: GpsState, nowElapsedMillis: Long, nowEpochMillis: Long): RtkSessionSnapshot {
        val age = gps.lastUpdatedAtElapsedMillis?.let { nowElapsedMillis - it }
            ?.takeIf { it >= 0 }
        val fresh = age != null && age <= GPS_FRESH_MILLIS
        val fix = if (fresh) gps.fix else GpsFix.UNKNOWN
        if (event == RtkLogEvent.GGA_WRITTEN && ggaWrites < Int.MAX_VALUE) ggaWrites++
        val observation = RtkLogEntry(
            atEpochMillis = nowEpochMillis,
            elapsedMillis = (nowElapsedMillis - startedAtElapsedMillis).coerceAtLeast(0),
            event = event ?: RtkLogEvent.SAMPLE,
            casterBitsPerSecond = stream.casterBitsPerSecond.coerceAtLeast(0),
            forwardedBitsPerSecond = stream.forwardedBitsPerSecond.coerceAtLeast(0),
            casterBytesTotal = stream.casterBytesTotal.coerceAtLeast(0),
            validatedFrames = stream.validatedFrames.coerceAtLeast(0),
            forwardedFrames = stream.forwardedFrames.coerceAtLeast(0),
            rejectedFrames = rejectedFrames.coerceAtLeast(0),
            gpsFix = fix,
            gpsFresh = fresh,
            satellites = gps.satellites?.takeIf { fresh && it in 0..99 },
            hdop = gps.hdop?.takeIf { fresh && it.isFinite() && it in 0.0..99.9 },
            gpsAgeMillis = age,
            ggaWrites = ggaWrites,
            observedGroups = stream.observedGroups.toSet(),
        )
        if (event == RtkLogEvent.CASTER_ACCEPTED) {
            acceptedAt = nowElapsedMillis
            lastCasterDataAt = nowElapsedMillis
        }
        // Only the first GGA write needs an event; the counter remains visible in every sample.
        if (event != null && (event != RtkLogEvent.GGA_WRITTEN || ggaWrites == 1))
            appendEvent(observation)
        if (lastFix != null && lastFix != fix)
            appendEvent(observation.copy(event = RtkLogEvent.GPS_FIX_CHANGED))
        if (lastFix != fix) fixSince = nowElapsedMillis
        lastFix = fix

        if (observation.casterBytesTotal > lastCasterBytes) {
            if (casterIdle) appendEvent(observation.copy(event = RtkLogEvent.CASTER_RESUMED))
            lastCasterDataAt = nowElapsedMillis
            casterIdle = false
        }
        lastCasterBytes = maxOf(lastCasterBytes, observation.casterBytesTotal)
        if (observation.forwardedFrames > lastForwardedFrames) {
            if (outputIdle) appendEvent(observation.copy(event = RtkLogEvent.RTCM_OUTPUT_RESUMED))
            lastForwardedAt = nowElapsedMillis
            outputIdle = false
        }
        lastForwardedFrames = maxOf(lastForwardedFrames, observation.forwardedFrames)

        val casterAge = lastCasterDataAt?.let { nowElapsedMillis - it }
        val terminal = when (event) {
            RtkLogEvent.CASTER_CLOSED, RtkLogEvent.GPS_UNAVAILABLE, RtkLogEvent.LINK_LOST,
            RtkLogEvent.INPUT_LIMIT, RtkLogEvent.CASTER_REJECTED,
            RtkLogEvent.CONNECTION_FAILED, RtkLogEvent.STOPPED -> true
            else -> false
        }
        // A terminal event must remain the newest explanation; do not append a late idle marker.
        if (!terminal && acceptedAt != null && !casterIdle &&
            casterAge != null && casterAge >= IDLE_MILLIS) {
            appendEvent(observation.copy(event = RtkLogEvent.CASTER_IDLE))
            casterIdle = true
        }
        val outputAge = lastForwardedAt?.let { nowElapsedMillis - it }
        if (!terminal && acceptedAt != null && !casterIdle && !outputIdle && outputAge != null && outputAge >= IDLE_MILLIS &&
            casterAge != null && casterAge < IDLE_MILLIS) {
            appendEvent(observation.copy(event = RtkLogEvent.RTCM_OUTPUT_IDLE))
            outputIdle = true
        }

        if (lastSampleAt?.let { nowElapsedMillis - it >= SAMPLE_INTERVAL_MILLIS } != false) {
            appendSample(observation.copy(event = RtkLogEvent.SAMPLE))
            lastSampleAt = nowElapsedMillis
        }
        return RtkSessionSnapshot(observation, eventView, sampleView,
            droppedEvents, droppedSamples, (nowElapsedMillis - fixSince).coerceAtLeast(0),
            acceptedAt != null)
    }

    private fun appendEvent(entry: RtkLogEntry) {
        if (events.size == MAX_EVENTS) { events.removeFirst(); droppedEvents++ }
        events.addLast(entry)
        eventView = events.toList() // Only copy when history changes, not on every RTCM read.
    }

    private fun appendSample(entry: RtkLogEntry) {
        if (samples.size == MAX_SAMPLES) { samples.removeFirst(); droppedSamples++ }
        samples.addLast(entry)
        sampleView = samples.toList()
    }

    companion object {
        const val MAX_EVENTS = 60
        const val MAX_SAMPLES = 120
        private const val SAMPLE_INTERVAL_MILLIS = 10_000L
        private const val IDLE_MILLIS = 15_000L
        private const val GPS_FRESH_MILLIS = 5_000L

        /** Map only known fixed messages; never retain a system exception's arbitrary text. */
        fun failureEvent(error: Exception): RtkLogEvent = when (error.message) {
            "NTRIP caster closed the stream." -> RtkLogEvent.CASTER_CLOSED
            "Fresh Cube GPS position unavailable for VRS GGA." -> RtkLogEvent.GPS_UNAVAILABLE
            "Cube heartbeat or Bluetooth link lost.", "Cube heartbeat or TCP link lost." -> RtkLogEvent.LINK_LOST
            "NTRIP stream exceeded the 256 KiB/min safety limit." -> RtkLogEvent.INPUT_LIMIT
            else -> if (error is IOException && error.message?.startsWith("NTRIP caster returned HTTP ") == true)
                RtkLogEvent.CASTER_REJECTED else RtkLogEvent.CONNECTION_FAILED
        }
    }
}
