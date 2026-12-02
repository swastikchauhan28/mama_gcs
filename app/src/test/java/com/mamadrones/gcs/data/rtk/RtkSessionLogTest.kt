package com.mamadrones.gcs.data.rtk

import com.mamadrones.gcs.domain.model.GpsFix
import com.mamadrones.gcs.domain.model.GpsState
import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class RtkSessionLogTest {
    private fun gps(fix: GpsFix, at: Long) = GpsState(fix = fix, satellites = 18, hdop = 0.9,
        latitude = 20.123456, longitude = 75.654321, lastUpdatedAtElapsedMillis = at)

    @Test fun recordsRatesGgaAndFixChangesWithoutRetainingPosition() {
        val log = RtkSessionLog(1_000)
        val stream = NtripStreamSnapshot(casterBitsPerSecond = 1_800,
            forwardedBitsPerSecond = 1_500, casterBytesTotal = 2_000,
            validatedFrames = 12, forwardedFrames = 10,
            observedGroups = setOf(RtcmSignalGroup.GPS))
        log.capture(RtkLogEvent.STARTED, stream, 1, gps(GpsFix.DGPS, 1_000), 1_000, 100_000)
        log.capture(RtkLogEvent.GGA_WRITTEN, stream, 1, gps(GpsFix.DGPS, 1_000), 2_000, 101_000)
        assertEquals(2, log.capture(null, stream, 1, gps(GpsFix.DGPS, 2_000),
            3_000, 102_000).size)
        val changed = log.capture(null, stream, 1, gps(GpsFix.RTK_FLOAT, 3_000),
            4_000, 103_000)
        assertEquals(RtkLogEvent.GPS_FIX_CHANGED, changed.last().event)
        assertEquals(GpsFix.RTK_FLOAT, changed.last().gpsFix)
        assertEquals(1, changed.last().ggaWrites)
        assertEquals(1_800L, changed.last().casterBitsPerSecond)
        assertEquals(10L, changed.last().forwardedFrames)
        assertEquals(1L, changed.last().rejectedFrames)
        assertEquals(setOf(RtcmSignalGroup.GPS), changed.last().observedGroups)
        assertEquals(103_000L, changed.last().atEpochMillis)
        assertEquals(3_000L, changed.last().elapsedMillis)
        assertFalse(changed.toString().contains("20.123456"))
        assertFalse(changed.toString().contains("75.654321"))
        assertEquals(RtkLogEvent.SAMPLE, log.capture(null, stream, 1,
            gps(GpsFix.RTK_FLOAT, 14_000), 14_000, 113_000).last().event)
    }

    @Test fun staleGpsIsMarkedUnknownAndEachAttemptHasItsOwnBoundedRows() {
        val log = RtkSessionLog(0)
        val stream = NtripStreamSnapshot()
        log.capture(RtkLogEvent.STARTED, stream, 0, gps(GpsFix.DGPS, 0), 0, 0)
        val stale = log.capture(null, stream, 0, gps(GpsFix.DGPS, 0), 6_000, 6_000)
        assertEquals(RtkLogEvent.GPS_FIX_CHANGED, stale.last().event)
        assertEquals(GpsFix.UNKNOWN, stale.last().gpsFix)
        assertFalse(stale.last().gpsFresh)
        assertNull(stale.last().satellites)
        for (index in 1..150) log.capture(RtkLogEvent.GGA_WRITTEN, stream, 0,
            gps(GpsFix.FIX_3D, index * 1_000L), index * 1_000L, index * 1_000L)
        val rows = log.capture(null, stream, 0, gps(GpsFix.FIX_3D, 151_000), 151_000, 151_000)
        assertEquals(RtkSessionLog.MAX_ENTRIES, rows.size)
        assertTrue(rows.first().elapsedMillis > 0)
        assertEquals(150, rows.last().ggaWrites)
        val next = RtkSessionLog(200_000).capture(RtkLogEvent.STARTED, stream, 0,
            gps(GpsFix.FIX_3D, 200_000), 200_000, 200_000)
        assertEquals(1, next.size)
        assertEquals(0, next.single().ggaWrites)
    }

    @Test fun errorsUseFixedCategoriesNotArbitraryExceptionText() {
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
