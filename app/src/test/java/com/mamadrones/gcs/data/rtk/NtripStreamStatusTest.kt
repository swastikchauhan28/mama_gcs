package com.mamadrones.gcs.data.rtk

import org.junit.Assert.*
import org.junit.Test

class NtripStreamStatusTest {
    private fun frame(type: Int, station: Int = 7): ByteArray {
        val payload = ByteArray(19)
        payload[0] = (type shr 4).toByte()
        payload[1] = (((type and 15) shl 4) or (station shr 8)).toByte()
        payload[2] = station.toByte()
        val bytes = ByteArray(payload.size + 6)
        bytes[0] = 0xd3.toByte()
        bytes[2] = payload.size.toByte()
        payload.copyInto(bytes, 3)
        val crc = Rtcm3Framer.crc24q(bytes, bytes.size - 3)
        bytes[bytes.size - 3] = (crc shr 16).toByte()
        bytes[bytes.size - 2] = (crc shr 8).toByte()
        bytes[bytes.size - 1] = crc.toByte()
        return bytes
    }

    @Test fun validatedTypesAndBaseIdComeOnlyFromCrcCheckedFrames() {
        val parser = Rtcm3Framer()
        val status = NtripStreamStatus(0)
        val damaged = frame(1005).also { it[8] = 1 }
        assertTrue(parser.feed(damaged).isEmpty())
        assertEquals(0, status.snapshot(0).validatedFrames)
        listOf(1005, 1077, 1087, 1097, 1127).forEach { type ->
            val validated = parser.feed(frame(type)).single()
            assertEquals(type, validated.messageType)
            status.recordValidated(validated)
        }
        val result = status.snapshot(0)
        assertEquals(5, result.validatedFrames)
        assertEquals(7, result.baseStationId)
        RtcmSignalGroup.entries.forEach { assertTrue(result.observed(it)) }
        assertEquals(1L, result.typeCounts[1005])
        assertEquals(0, result.forwardedFrames)
    }

    @Test fun fiveSecondRatesRepresentInputAndSuccessfulForwardingSeparately() {
        val status = NtripStreamStatus(0)
        val correction = Rtcm3Framer().feed(frame(1077)).single()
        status.recordInput(100, 0)
        status.recordValidated(correction)
        assertEquals(800, status.snapshot(0).casterBitsPerSecond)
        assertEquals(0, status.snapshot(0).forwardedBitsPerSecond)
        status.recordForwarded(correction, 0)
        assertEquals(correction.sizeBytes * 8L, status.snapshot(0).forwardedBitsPerSecond)
        assertEquals(1, status.snapshot(0).forwardedFrames)
        assertEquals(0, status.snapshot(6_000).casterBitsPerSecond)
        assertEquals(0, status.snapshot(6_000).forwardedBitsPerSecond)
    }

    @Test fun cumulativeCasterBytesRemainAfterTheFiveSecondRateFallsToZero() {
        val status = NtripStreamStatus(1_000)
        status.recordConnected(1_500)
        status.recordInput(120, 2_500)
        status.recordInput(80, 3_000)

        val live = status.snapshot(3_000)
        assertEquals(200L, live.casterBytesTotal)
        assertEquals(1_000L, live.firstCasterByteDelayMillis)
        assertTrue(live.casterBitsPerSecond > 0L)

        val quiet = status.snapshot(9_000)
        assertEquals(0L, quiet.casterBitsPerSecond)
        assertEquals(200L, quiet.casterBytesTotal)
        assertEquals(1_000L, quiet.firstCasterByteDelayMillis)
    }

    @Test fun firstCasterByteTimingStartsAtAcceptedConnectionNotAttemptStart() {
        val status = NtripStreamStatus(1_000)
        status.recordConnected(4_000)
        assertNull(status.snapshot(5_000).firstCasterByteDelayMillis)

        status.recordInput(0, 5_000)
        assertNull(status.snapshot(5_000).firstCasterByteDelayMillis)
        status.recordInput(7, 6_500)

        assertEquals(2_500L, status.snapshot(6_500).firstCasterByteDelayMillis)
        assertEquals(7L, status.snapshot(6_500).casterBytesTotal)
    }

    @Test fun endedSessionPreservesZeroByteEvidenceAndConnectionDuration() {
        val status = NtripStreamStatus(0)
        status.recordConnected(1_000)
        val ended = status.snapshot(31_000).ended(31_000)

        assertTrue(ended.sessionEnded)
        assertEquals(0L, ended.casterBytesTotal)
        assertNull(ended.firstCasterByteDelayMillis)
        assertEquals(30_000L, ended.endedAfterConnectMillis)
    }

    @Test fun newNtripSessionDoesNotInheritPriorCasterEvidence() {
        val first = NtripStreamStatus(0)
        first.recordConnected(100)
        first.recordInput(9, 200)
        val finished = first.snapshot(300).ended(300)
        assertEquals(9L, finished.casterBytesTotal)
        assertTrue(finished.sessionEnded)

        val next = NtripStreamStatus(1_000).snapshot(1_000)
        assertEquals(0L, next.casterBytesTotal)
        assertNull(next.firstCasterByteDelayMillis)
        assertNull(next.endedAfterConnectMillis)
        assertFalse(next.sessionEnded)
    }

    @Test fun truncatedBaseMessageDoesNotClaimAReferenceStation() {
        // Recalculate CRC on a genuinely short message rather than passing a truncated frame.
        val payload = byteArrayOf((1005 shr 4).toByte(), ((1005 and 15) shl 4).toByte(), 7)
        val bytes = ByteArray(payload.size + 6)
        bytes[0] = 0xd3.toByte()
        bytes[2] = payload.size.toByte()
        payload.copyInto(bytes, 3)
        val crc = Rtcm3Framer.crc24q(bytes, bytes.size - 3)
        bytes[bytes.size - 3] = (crc shr 16).toByte()
        bytes[bytes.size - 2] = (crc shr 8).toByte()
        bytes[bytes.size - 1] = crc.toByte()
        val status = NtripStreamStatus(0)
        status.recordValidated(Rtcm3Framer().feed(bytes).single())
        assertNull(status.snapshot(0).baseStationId)
        assertFalse(status.snapshot(0).observed(RtcmSignalGroup.BASE))
    }

    @Test fun typeStorageIsBoundedAndNewSessionStartsEmpty() {
        val parser = Rtcm3Framer()
        val first = NtripStreamStatus(0)
        (1200..1233).forEach { first.recordValidated(parser.feed(frame(it)).single()) }
        first.recordValidated(parser.feed(frame(1077)).single())
        assertEquals(32, first.snapshot(0).typeCounts.size)
        assertEquals(3, first.snapshot(0).otherTypeFrames)
        assertEquals(35, first.snapshot(0).validatedFrames)
        assertTrue(first.snapshot(0).observed(RtcmSignalGroup.GPS))
        assertTrue(NtripStreamStatus(2_000).snapshot(2_000).typeCounts.isEmpty())
    }
}
