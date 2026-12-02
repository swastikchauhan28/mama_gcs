package com.mamadrones.gcs.data.rtk

import com.mamadrones.gcs.domain.model.GpsFix
import com.mamadrones.gcs.domain.model.GpsState
import java.io.IOException
import java.util.ArrayDeque

/** Fixed categories keep arbitrary caster/transport error text out of the diagnostic log. */
enum class RtkLogEvent {
    STARTED, CASTER_ACCEPTED, GGA_WRITTEN, FIRST_CASTER_DATA, FIRST_RTCM_FORWARDED,
    GPS_FIX_CHANGED, SAMPLE, CASTER_CLOSED, GPS_UNAVAILABLE, LINK_LOST,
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

/** Bounded, session-only history shared by the Bluetooth and TCP NTRIP workers. */
class RtkSessionLog(private val startedAtElapsedMillis: Long) {
    private val rows = ArrayDeque<RtkLogEntry>(MAX_ENTRIES)
    private var lastRowAtElapsedMillis: Long? = null
    private var lastFix: GpsFix? = null
    private var ggaWrites = 0

    @Synchronized
    fun capture(event: RtkLogEvent?, stream: NtripStreamSnapshot, rejectedFrames: Long,
        gps: GpsState, nowElapsedMillis: Long, nowEpochMillis: Long): List<RtkLogEntry> {
        val age = gps.lastUpdatedAtElapsedMillis?.let { nowElapsedMillis - it }
            ?.takeIf { it >= 0 }
        val fresh = age != null && age <= GPS_FRESH_MILLIS
        val fix = if (fresh) gps.fix else GpsFix.UNKNOWN
        if (event == RtkLogEvent.GGA_WRITTEN && ggaWrites < Int.MAX_VALUE) ggaWrites++
        val fixChanged = lastFix != null && lastFix != fix
        val due = lastRowAtElapsedMillis?.let { nowElapsedMillis - it >= SAMPLE_INTERVAL_MILLIS } ?: true
        if (event != null) append(event, stream, rejectedFrames, gps, fix, fresh, age,
            nowElapsedMillis, nowEpochMillis)
        if (fixChanged) append(RtkLogEvent.GPS_FIX_CHANGED, stream, rejectedFrames, gps, fix, fresh, age,
            nowElapsedMillis, nowEpochMillis)
        else if (event == null && due) append(RtkLogEvent.SAMPLE, stream, rejectedFrames, gps, fix,
            fresh, age, nowElapsedMillis, nowEpochMillis)
        lastFix = fix
        return rows.toList()
    }

    private fun append(event: RtkLogEvent, stream: NtripStreamSnapshot, rejectedFrames: Long,
        gps: GpsState, fix: GpsFix, fresh: Boolean, age: Long?, nowElapsedMillis: Long,
        nowEpochMillis: Long) {
        if (rows.size == MAX_ENTRIES) rows.removeFirst()
        rows.addLast(RtkLogEntry(
            atEpochMillis = nowEpochMillis,
            elapsedMillis = (nowElapsedMillis - startedAtElapsedMillis).coerceAtLeast(0),
            event = event,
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
        ))
        lastRowAtElapsedMillis = nowElapsedMillis
    }

    companion object {
        const val MAX_ENTRIES = 120
        private const val SAMPLE_INTERVAL_MILLIS = 10_000L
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
