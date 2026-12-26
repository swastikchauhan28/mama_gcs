package com.mamadrones.gcs.data.transport

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoverSourceClockTest {
    private val clock = RoverSourceClock()

    /** Sends a 5 Hz stream starting at [source] and returns the delay before the first acceptance. */
    private fun recovery(source: Double, fromMs: Long): Long? =
        (0..40).firstOrNull { clock.accept(source + it * 0.2, fromMs + it * 200L) }?.let { it * 200L }

    @Test fun refusesRepeatedAndOlderMessages() {
        assertTrue(clock.accept(100.0, 0))
        assertFalse(clock.accept(100.0, 200))
        assertFalse(clock.accept(99.0, 400))
        assertTrue(clock.accept(100.2, 600))
    }

    @Test fun oneFutureTimeDoesNotBlockTheRestOfTheSession() {
        assertTrue(clock.accept(100.0, 0))
        assertTrue(clock.accept(Double.MAX_VALUE, 200))
        assertTrue(recovery(100.4, 400) == RoverSourceClock.RESYNC_MS)
        assertTrue(clock.accept(200.0, 20_000))
    }

    @Test fun recoveryTakesLongerThanTheFreshnessLimitSoControlLocksFirst() {
        assertTrue(RoverSourceClock.RESYNC_MS > 2_000)
    }

    @Test fun aReplayedMessageNeverBecomesCurrent() {
        assertTrue(clock.accept(100.0, 0))
        repeat(100) { assertFalse(clock.accept(50.0, 200L + it * 200)) }
    }
}
