package com.mamadrones.gcs.data.mavlink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GpsRtkParserTest {
    @Test fun selectedRtkFieldsMatchBothWireMessagesAndVersions() {
        val payload = ByteArray(35).apply {
            putUInt32(0, 12_345)
            putInt32(8, 123_456_789) // Baseline is deliberately not retained by the decoded model.
            this[30] = 7
            this[31] = 42
            this[32] = 2
            this[33] = 19
            this[34] = 1
        }
        val primary = MavlinkParser().feed(mavlinkTestFrame(127, payload, 25, 42, 1)).single()
            as MavlinkParseResult.Message
        val secondary = MavlinkParser().feed(mavlink1TestFrame(128, payload, 226, 42, 1)).single()
            as MavlinkParseResult.Message
        assertEquals(MavlinkWireVersion.V2, primary.wireVersion)
        assertEquals(MavlinkWireVersion.V1, secondary.wireVersion)
        val first = primary.message as MavlinkMessage.GpsRtk
        val second = secondary.message as MavlinkMessage.GpsRtk
        assertEquals(first.copy(secondary = true), second)
        assertEquals(42, first.systemId)
        assertEquals(1, first.componentId)
        assertEquals(false, first.secondary)
        assertEquals(7, first.receiverId)
        assertEquals(42, first.healthCode)
        assertEquals(2, first.baselineRateHz)
        assertEquals(19, first.satellitesUsed)
        assertEquals(setOf("systemId", "componentId", "secondary", "receiverId",
            "healthCode", "baselineRateHz", "satellitesUsed"),
            MavlinkMessage.GpsRtk::class.java.declaredFields
                .filterNot { java.lang.reflect.Modifier.isStatic(it.modifiers) }
                .map { it.name }.toSet())
    }

    @Test fun corruptCrcAndWrongVersionOneLengthCannotBecomeReceiverState() {
        val payload = ByteArray(35).apply { this[32] = 3 }
        val valid = mavlinkTestFrame(127, payload, 25)
        val corrupt = valid.clone().also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() }
        assertTrue(MavlinkParser().feed(corrupt).first() is MavlinkParseResult.InvalidChecksum)
        assertEquals(MavlinkParseResult.MalformedMessage(128),
            MavlinkParser().feed(mavlink1TestFrame(128, ByteArray(34), 226)).single())
        assertEquals(MavlinkParseResult.MalformedMessage(127),
            MavlinkParser().feed(mavlink1TestFrame(127, ByteArray(36), 25)).single())
    }
}
