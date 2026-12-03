package com.mamadrones.gcs.data.rtk

import com.mamadrones.gcs.domain.model.GpsFix
import com.mamadrones.gcs.domain.model.GpsState
import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class RtkSessionLogTest {
    private fun gps(fix: GpsFix, at: Long) = GpsState(fix = fix, satellites = 18, hdop = 0.9,
        latitude = 20.123456, longitude = 75.654321, lastUpdatedAtElapsedMillis = at)

    @Test fun separatesFixEventsFromRoutineSamplesWithoutRetainingPosition() {
        val log = RtkSessionLog(1_000)
        val stream = NtripStreamSnapshot(casterBitsPerSecond = 1_800,
            forwardedBitsPerSecond = 1_500, casterBytesTotal = 2_000,
            validatedFrames = 12, forwardedFrames = 10,
            observedGroups = setOf(RtcmSignalGroup.GPS))
        log.capture(RtkLogEvent.STARTED, stream, 1, gps(GpsFix.DGPS, 1_000), 1_000, 100_000)
        log.capture(RtkLogEvent.GGA_WRITTEN, stream, 1, gps(GpsFix.DGPS, 1_000), 2_000, 101_000)
        val changed = log.capture(null, stream, 1, gps(GpsFix.RTK_FLOAT, 3_000),
            4_000, 103_000)
        assertEquals(RtkLogEvent.GPS_FIX_CHANGED, changed.events.last().event)
        assertEquals(GpsFix.RTK_FLOAT, changed.latest?.gpsFix)
        assertEquals(1, changed.latest?.ggaWrites)
        assertEquals(1_800L, changed.latest?.casterBitsPerSecond)
        assertEquals(10L, changed.latest?.forwardedFrames)
        assertEquals(1L, changed.latest?.rejectedFrames)
        assertEquals(setOf(RtcmSignalGroup.GPS), changed.latest?.observedGroups)
        assertEquals(103_000L, changed.latest?.atEpochMillis)
        assertEquals(3_000L, changed.latest?.elapsedMillis)
        assertEquals(0L, changed.currentFixDurationMillis)
        assertEquals(1, changed.samples.size)
        assertFalse(changed.toString().contains("20.123456"))
        assertFalse(changed.toString().contains("75.654321"))
        val later = log.capture(null, stream, 1, gps(GpsFix.RTK_FLOAT, 14_000),
            14_000, 113_000)
        assertEquals(2, later.samples.size)
        assertEquals(10_000L, later.currentFixDurationMillis)
    }

    @Test fun frequentGgaDoesNotDisplaceEventsOrDelaySamples() {
        val log = RtkSessionLog(0)
        val stream = NtripStreamSnapshot()
        log.capture(RtkLogEvent.STARTED, stream, 0, gps(GpsFix.DGPS, 0), 0, 0)
        for (index in 1..150) log.capture(RtkLogEvent.GGA_WRITTEN, stream, 0,
            gps(GpsFix.DGPS, index * 1_000L), index * 1_000L, index * 1_000L)
        val result = log.capture(null, stream, 0, gps(GpsFix.DGPS, 151_000),
            151_000, 151_000)
        assertEquals(150, result.latest?.ggaWrites)
        assertEquals(2, result.events.size)
        assertEquals(16, result.samples.size)
        assertEquals(0L, result.droppedEvents)
        assertEquals(0L, result.droppedSamples)
        val next = RtkSessionLog(200_000).capture(RtkLogEvent.STARTED, stream, 0,
            gps(GpsFix.FIX_3D, 200_000), 200_000, 200_000)
        assertEquals(1, next.events.size)
        assertEquals(1, next.samples.size)
        assertEquals(0, next.latest?.ggaWrites)
    }

    @Test fun reportsCasterAndOutputIdleThenResumedAsObservedEvents() {
        val log = RtkSessionLog(0)
        val empty = NtripStreamSnapshot()
        log.capture(RtkLogEvent.CASTER_ACCEPTED, empty, 0, gps(GpsFix.FIX_3D, 0), 0, 0)
        val idle = log.capture(null, empty, 0, gps(GpsFix.FIX_3D, 15_000),
            15_000, 15_000)
        assertEquals(RtkLogEvent.CASTER_IDLE, idle.events.last().event)
        val received = NtripStreamSnapshot(casterBytesTotal = 100,
            validatedFrames = 1, forwardedFrames = 1)
        val resumed = log.capture(RtkLogEvent.FIRST_RTCM_FORWARDED, received, 0,
            gps(GpsFix.RTK_FLOAT, 16_000), 16_000, 16_000)
        assertTrue(resumed.events.any { it.event == RtkLogEvent.CASTER_RESUMED })
        val moreCaster = received.copy(casterBytesTotal = 200)
        val outputIdle = log.capture(null, moreCaster, 0, gps(GpsFix.RTK_FLOAT, 31_000),
            31_000, 31_000)
        assertEquals(RtkLogEvent.RTCM_OUTPUT_IDLE, outputIdle.events.last().event)
        val outputResumed = log.capture(null, moreCaster.copy(forwardedFrames = 2), 0,
            gps(GpsFix.RTK_FLOAT, 32_000), 32_000, 32_000)
        assertEquals(RtkLogEvent.RTCM_OUTPUT_RESUMED, outputResumed.events.last().event)
    }

    @Test fun terminalEventIsNotHiddenByAConcurrentIdleThreshold() {
        val log = RtkSessionLog(0)
        val stream = NtripStreamSnapshot()
        log.capture(RtkLogEvent.CASTER_ACCEPTED, stream, 0, gps(GpsFix.FIX_3D, 0), 0, 0)
        val ended = log.capture(RtkLogEvent.CASTER_CLOSED, stream, 0,
            gps(GpsFix.FIX_3D, 20_000), 20_000, 20_000)
        assertEquals(RtkLogEvent.CASTER_CLOSED, ended.events.last().event)
        assertFalse(ended.events.any { it.event == RtkLogEvent.CASTER_IDLE })
    }

    @Test fun boundsBothHistoriesAndReportsLossWithoutRetainingLocation() {
        val log = RtkSessionLog(0)
        val stream = NtripStreamSnapshot()
        log.capture(RtkLogEvent.STARTED, stream, 0, gps(GpsFix.DGPS, 0), 0, 0)
        for (index in 1..130) {
            val at = index * 10_000L
            val fix = if (index % 2 == 0) GpsFix.DGPS else GpsFix.RTK_FLOAT
            log.capture(null, stream, 0, gps(fix, at), at, at)
        }
        val result = log.capture(null, stream, 0, gps(GpsFix.DGPS, 1_300_000),
            1_300_000, 1_300_000)
        assertEquals(RtkSessionLog.MAX_EVENTS, result.events.size)
        assertEquals(RtkSessionLog.MAX_SAMPLES, result.samples.size)
        assertTrue(result.droppedEvents > 0)
        assertTrue(result.droppedSamples > 0)
        assertFalse(result.toString().contains("20.123456"))
        assertFalse(result.toString().contains("75.654321"))
    }

    @Test fun staleGpsAndErrorsRemainExplicitAndFixed() {
        val log = RtkSessionLog(0)
        val stream = NtripStreamSnapshot()
        log.capture(RtkLogEvent.STARTED, stream, 0, gps(GpsFix.DGPS, 0), 0, 0)
        val stale = log.capture(null, stream, 0, gps(GpsFix.DGPS, 0), 6_000, 6_000)
        assertEquals(RtkLogEvent.GPS_FIX_CHANGED, stale.events.last().event)
        assertEquals(GpsFix.UNKNOWN, stale.latest?.gpsFix)
        assertFalse(stale.latest!!.gpsFresh)
        assertNull(stale.latest!!.satellites)
        assertEquals(RtkLogEvent.CASTER_CLOSED,
            RtkSessionLog.failureEvent(IOException("NTRIP caster closed the stream.")))
        assertEquals(RtkLogEvent.GPS_UNAVAILABLE,
            RtkSessionLog.failureEvent(IOException("Fresh Cube GPS position unavailable for VRS GGA.")))
        assertEquals(RtkLogEvent.CASTER_REJECTED,
            RtkSessionLog.failureEvent(IOException("NTRIP caster returned HTTP 401.")))
        assertEquals(RtkLogEvent.CONNECTION_FAILED,
            RtkSessionLog.failureEvent(IOException("arbitrary-system-error")))
    }
}
