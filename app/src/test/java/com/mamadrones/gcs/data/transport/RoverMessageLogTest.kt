package com.mamadrones.gcs.data.transport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoverMessageLogTest {
    private val log = RoverMessageLog { 0 }

    private fun report(mode: Int = 1, armed: Boolean = false, estop: Boolean = false, faults: List<String> = emptyList(),
        owner: String? = "app_only", esp32: String = "OK") = RoverZenohTelemetry(
        RoverJsonTelemetry(1.0, mode, armed, estop, faults, 2, 0.0, 18.5, 73.8), "zenoh_remote",
        RoverComponentReport(mapOf("esp32" to esp32)), owner)

    private fun receive(atMs: Long, report: RoverZenohTelemetry = report(), seq: Int? = null) = log.accepted("rover/v1/telemetry", 100,
        listOfNotNull(RoverMessageField("gps.lat", "18.5", 18.5), RoverMessageField("vel_mps", "0.2", 0.2),
            seq?.let { RoverMessageField("seq", "$it", it.toDouble()) }), report, atMs)

    private fun texts() = log.snapshot().events.map { it.text }

    @Test fun numbersAreReadableWithoutChangingTheirValue() {
        val utc = java.util.TimeZone.getTimeZone("UTC")
        assertEquals("06:07:14 (1798092434.683)", RoverMessageFields.numberText("ts", 1.798092434683E9, utc))
        assertEquals("1798092434.683", RoverMessageFields.numberText("other", 1.798092434683E9, utc))
        assertEquals("42", RoverMessageFields.numberText("seq", 42, utc))
        assertEquals("1.0E300", RoverMessageFields.numberText("other", 1e300, utc))
    }

    @Test fun rateGapsAndSkippedNumbersComeFromReceivedMessages() {
        receive(1_000, seq = 10); receive(1_200, seq = 11); receive(1_400, seq = 14); receive(2_900, seq = 15)
        val shown = log.snapshot()
        assertEquals(4, shown.topics.single().received)
        assertEquals(3 * 1000.0 / 1_900, shown.topics.single().perSecond, 0.001)
        assertEquals(1_500, shown.longestGapMs)
        assertEquals(1, shown.staleGaps)
        assertEquals(2L, shown.skipped)
        assertTrue("No valid telemetry for 1.5 s" in texts())
    }

    @Test fun aRestartedCounterIsNotALossAndAMissingCounterIsUnknown() {
        receive(1_000)
        assertNull(log.snapshot().skipped)
        receive(1_200, seq = 500); receive(1_400, seq = 1); receive(1_600, seq = 2)
        assertEquals(0L, log.snapshot().skipped)
    }

    @Test fun eventsRecordChangesOnceWithTheStopNewestLast() {
        receive(1_000); receive(1_200)
        val before = texts().size
        receive(1_400, report(mode = 255, armed = true, estop = true, faults = listOf("ESTOP_ACTIVE"), esp32 = "DISCONNECTED"))
        receive(1_600, report(mode = 255, armed = true, estop = true, faults = listOf("ESTOP_ACTIVE"), esp32 = "DISCONNECTED"))
        val added = log.snapshot().events.reversed().drop(before)
        assertEquals(listOf("Emergency stop is active", "Mode: E-stop", "Rover armed", "Fault: Emergency stop active",
            "Motor controller (ESP32): Disconnected"), added.map { it.text })
        assertEquals(RoverEventLevel.ALERT, added.first().level)
        receive(1_800)
        assertTrue("Emergency stop cleared" in texts() && "Fault cleared: Emergency stop active" in texts())
    }

    @Test fun chartsLeaveOutCoordinatesAndEverythingIsBounded() {
        repeat(400) { receive(1_000L + it * 200, report(armed = it % 2 == 0)) }
        val shown = log.snapshot()
        assertEquals(RoverMessageLog.MAX_SAMPLES, shown.samples.size)
        assertEquals(RoverMessageLog.MAX_EVENTS, shown.events.size)
        assertEquals(setOf("vel_mps"), shown.samples.flatMap { it.values.keys }.toSet())
    }

    @Test fun aRepeatedRejectionIsCountedButLoggedOnce() {
        repeat(3) { log.rejected("rover/v1/telemetry", 50, emptyList(), "mode = 9", 1_000L + it * 200) }
        assertEquals(3, log.snapshot().topics.single().rejected)
        assertEquals(1, texts().size)
    }

    @Test fun aNewConnectionResetsCountersButKeepsEvents() {
        log.opened(); receive(1_000, seq = 1); receive(5_000, seq = 9); log.closed("Disconnected by operator."); log.opened()
        val shown = log.snapshot()
        assertTrue(shown.topics.isEmpty() && shown.samples.isEmpty())
        assertEquals(0, shown.longestGapMs)
        assertEquals(2, texts().count { it == "Connected to the rover" })
        receive(60_000)
        assertEquals("time spent disconnected is not a dropout", 0, log.snapshot().staleGaps)
    }

    @Test fun replyTextIsShownOnlyForThisAppsOwnRequestAndNeverWithTheToken() {
        val secret = "bench-secret"
        val bench = RoverBenchControl("mine")
        val ready = RoverBenchReport(1_000, 0, armed = false, estop = false, esp32Ok = true, controlOwner = "app_only")
        bench.observe(ready, 1_000)
        assertTrue(bench.unlock(secret, 1_000))
        val own = RoverCommandReply("mine-1", "arm", false, "bad token $secret")
        val other = RoverCommandReply("other-1", "arm", false, "bad token abc")
        assertEquals("bad token [hidden]", bench.ownReplyReason(own))
        assertNull(bench.ownReplyReason(other))
        log.reply("rover/v1/ack", 80, own, bench.ownReplyReason(own), 1_100)
        log.reply("rover/v1/ack", 80, other, bench.ownReplyReason(other), 1_200)
        val shown = log.snapshot()
        assertFalse(shown.toString().contains(secret) || shown.toString().contains("abc"))
        assertEquals(listOf("Rover refused arm: bad token [hidden]"), texts())
    }
}
