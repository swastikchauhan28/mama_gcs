package com.mamadrones.gcs.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiverRtkStateTest {
    @Test fun elapsedReceiptAgeSeparatesFreshStaleAndClockMismatch() {
        val report = ReceiverRtkState(1, 0, 2, 18, 1, 1_000)
        assertEquals(0L, report.ageMillis(1_000))
        assertTrue(report.isFresh(6_000))
        assertFalse(report.isFresh(6_001))
        assertNull(report.ageMillis(999))
        assertFalse(report.isFresh(999))
        assertFalse(report.copy(lastUpdatedAtElapsedMillis = null).isFresh(1_000))
    }
}
