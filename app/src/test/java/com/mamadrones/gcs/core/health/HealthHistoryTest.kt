package com.mamadrones.gcs.core.health

import org.junit.Assert.*
import org.junit.Test

class HealthHistoryTest {
    @Test fun prunesByAgeAndCountAndGroupsOnlyAdjacentEqualStates() {
        val now = 2_000_000_000_000L
        val old = StoredHealthEvent(HealthKind.GPS, HealthStatus.RTK_FLOAT,
            now - HealthHistoryPolicy.MAX_AGE_MILLIS - 1, now - HealthHistoryPolicy.MAX_AGE_MILLIS - 1, 1)
        val observations = List(2_100) { i ->
            HealthObservation(HealthKind.GPS,
                if (i % 2 == 0) HealthStatus.RTK_FLOAT else HealthStatus.RTK_FIXED, now - 2_100 + i)
        }
        val result = HealthHistoryPolicy.append(listOf(old), observations, now)
        assertEquals(2_000, result.size)
        assertFalse(result.contains(old))
        assertEquals(observations.last().status, result.last().status)
        val grouped = HealthHistoryPolicy.append(result,
            listOf(HealthObservation(HealthKind.GPS, result.last().status, now)), now)
        assertEquals(2, grouped.last().count)
    }

    @Test fun codecRoundTripRejectsCorruptionAndUnboundedRows() {
        val event = StoredHealthEvent(HealthKind.CUBE_WARNING, HealthStatus.WARNING_REPORTED, 1_000, 2_000, 7)
        val bytes = HealthHistoryCodec.encode(listOf(event))
        assertEquals(listOf(event), HealthHistoryCodec.decode(bytes))
        assertThrows(IllegalArgumentException::class.java) { HealthHistoryCodec.decode(bytes.copyOfRange(0, 9)) }
        assertThrows(IllegalArgumentException::class.java) { HealthHistoryCodec.decode(bytes + 0.toByte()) }
        assertThrows(IllegalArgumentException::class.java) {
            HealthHistoryCodec.encode(List(2_001) { event })
        }
    }

    @Test fun csvContainsOnlyFixedFieldsAndUtcTimestamps() {
        val csv = HealthHistoryCsv.encode(listOf(StoredHealthEvent(HealthKind.GPS,
            HealthStatus.RTK_FLOAT, 1_000, 2_000, 3)))
        assertTrue(csv.startsWith("first_utc,last_utc,category,state,count\r\n"))
        assertTrue(csv.contains("1970-01-01T00:00:01Z,1970-01-01T00:00:02Z,GPS / RTK,RTK float,3"))
        assertFalse(csv.contains("=HYPERLINK"))
    }

    @Test fun backwardPhoneClockDoesNotEraseFutureDatedHistory() {
        val event = StoredHealthEvent(HealthKind.GPS, HealthStatus.RTK_FIXED, 5_000, 5_000, 1)
        assertEquals(listOf(event), HealthHistoryPolicy.append(listOf(event), emptyList(), 4_000))
    }

    @Test fun identicalStatesInDifferentSessionsKeepSeparateCounts() {
        val now = 2_000_000_000_000L
        val first = HealthObservation(HealthKind.GPS, HealthStatus.RTK_FLOAT, now - 1_000, 11)
        val next = HealthObservation(HealthKind.GPS, HealthStatus.RTK_FLOAT, now, 22)
        val rows = HealthHistoryPolicy.append(emptyList(), listOf(first, next), now)
        assertEquals(2, rows.size)
        assertEquals(listOf(11L, 22L), rows.map { it.sessionToken })
        assertTrue(HealthHistoryCsv.encode(rows).lines().filter { it.contains("GPS / RTK") }
            .all { it.split(',').size == 5 })
    }
}
