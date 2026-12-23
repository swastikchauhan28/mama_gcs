package com.mamadrones.gcs.data.rtk

import org.junit.Assert.*
import org.junit.Test

class RtcmForwardingTest {
    private fun correction(payloadSize: Int): ByteArray {
        val frame = ByteArray(payloadSize + 6)
        frame[0] = 0xd3.toByte()
        frame[1] = (payloadSize shr 8).toByte()
        frame[2] = payloadSize.toByte()
        for (index in 0 until payloadSize) frame[index + 3] = (index * 37).toByte()
        val crc = Rtcm3Framer.crc24q(frame, frame.size - 3)
        frame[frame.size - 3] = (crc shr 16).toByte()
        frame[frame.size - 2] = (crc shr 8).toByte()
        frame[frame.size - 1] = crc.toByte()
        return frame
    }

    @Test fun crc24qMatchesPublishedCheckValue() {
        assertEquals(0xcde703, Rtcm3Framer.crc24q("123456789".toByteArray()))
    }

    @Test fun splitFrameAndCorruptFrameResynchronizeWithoutForwardingCorruption() {
        val parser = Rtcm3Framer()
        val valid = correction(40)
        val corrupt = valid.clone().also { it[8] = (it[8].toInt() xor 1).toByte() }
        assertTrue(parser.feed(byteArrayOf(1, 2) + valid.copyOfRange(0, 12)).isEmpty())
        assertArrayEquals(valid, parser.feed(valid.copyOfRange(12, valid.size)).single().bytes)
        assertTrue(parser.feed(corrupt).isEmpty())
        assertArrayEquals(valid, parser.feed(valid).single().bytes)
        assertTrue(parser.rejectedFrames > 0)
    }

    @Test fun oversizedRtcmIsRejected() {
        val parser = Rtcm3Framer()
        assertTrue(parser.feed(correction(715)).isEmpty()) // Full frame exceeds the framer size limit.
        assertArrayEquals(correction(714), parser.feed(correction(714)).single().bytes)
    }

    @Test fun validatedFrameCannotBeChangedAfterParsing() {
        val source = correction(12)
        val frame = Rtcm3Framer().feed(source).single()
        source[3] = 0
        val exposed = frame.bytes
        exposed[3] = 0
        assertArrayEquals(correction(12), frame.bytes)
    }

    @Test fun casterUrlIsParsedWithoutRetainingCredentialsInDisplayOrErrors() {
        val settings = NtripSettings.parse("http://demo:sample@127.0.0.1:2105/VRS_RTCM32")
        assertEquals(NtripScheme.HTTP, settings.scheme)
        assertEquals("127.0.0.1", settings.host)
        assertEquals(2105, settings.port)
        assertEquals("VRS_RTCM32", settings.mountpoint)
        assertEquals("demo", settings.username)
        assertEquals("sample", settings.password)
        assertEquals("http://127.0.0.1:2105/VRS_RTCM32", settings.displayTarget)
        assertFalse(settings.toString().contains("sample"))
        assertEquals(NtripScheme.HTTPS, NtripSettings.parse("https://caster.example:2101/MOUNT").scheme)
        assertThrows(IllegalArgumentException::class.java) { NtripCasterClient(settings, false) }
        listOf("ftp://u:p@host.test:2101/M", "http://u:p@host.test/M",
            "http://u:p@host.test:2101/../M", "http://u:p@host.test:2101/M?token=x",
            "http://u%0d:p@host.test:2101/M", "http://u:p@host.test:2101/M/next",
            "http://u:p@host..test:2101/M").forEach { invalid ->
            assertThrows(IllegalArgumentException::class.java) { NtripSettings.parse(invalid) }
        }
    }

    @Test fun casterUrlValidationNamesTheMissingPartWithoutShowingCredentials() {
        val valid = NtripSettings.parse("http://operator.77:SAMPLE_SECRET@192.0.2.4:2105/VRS_RTCM32")
        assertEquals("operator.77", valid.username)
        assertEquals("192.0.2.4", valid.host)
        val cases = mapOf(
            " http://operator.77:SAMPLE_SECRET@192.0.2.4:2105/VRS_RTCM32" to "Remove spaces and line breaks",
            "operator.77:SAMPLE_SECRET@192.0.2.4:2105/VRS_RTCM32" to "Start the NTRIP URL",
            "http://operator.77:SAMPLE_SECRET@192.0.2.4/VRS_RTCM32" to "caster port",
            "http://operator.77:SAMPLE_SECRET@192.0.2.4:2105/" to "mountpoint",
            "http://operator.77:SAMPLE_SECRET@192.0.2.4:2105/VRS_RTCM32?x=y" to "query",
        )
        cases.forEach { (input, expected) ->
            val error = assertThrows(NtripUrlFormatException::class.java) { NtripSettings.parse(input) }
            assertTrue(error.message.orEmpty().contains(expected))
            assertFalse(error.message.orEmpty().contains("SAMPLE_SECRET"))
            assertFalse(error.message.orEmpty().contains("operator.77"))
        }
    }

    @Test fun malformedCasterAuthorityGivesCredentialFreeHostGuidance() {
        val valid = NtripSettings.parse("http://operator.77:SAMPLE_SECRET@192.0.2.4:2105/VRS_RTCM32")
        assertEquals("192.0.2.4", valid.host)
        val encodedAt = NtripSettings.parse("http://operator.77:SAMPLE%40SECRET@192.0.2.4:2105/MOUNT")
        assertEquals("SAMPLE@SECRET", encodedAt.password)
        val cases = mapOf(
            "http://operator.77:SAMPLE@SECRET@192.0.2.4:2105/MOUNT" to "one @",
            "http://operator.77:SAMPLE_SECRET@192.0.2,4:2105/MOUNT" to "punctuation",
            "http://operator.77:SAMPLE_SECRET@192.0.2.4.:2105/MOUNT" to "dots",
            "http://operator.77:SAMPLE_SECRET@192.0.2.999:2105/MOUNT" to "four numbers",
        )
        cases.forEach { (input, expected) ->
            val error = assertThrows(NtripUrlFormatException::class.java) { NtripSettings.parse(input) }
            assertTrue(error.message.orEmpty().contains(expected))
            assertFalse(error.message.orEmpty().contains("SAMPLE"))
            assertFalse(error.message.orEmpty().contains("operator.77"))
        }
    }
}
