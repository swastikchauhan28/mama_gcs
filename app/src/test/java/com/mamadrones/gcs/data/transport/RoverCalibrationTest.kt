package com.mamadrones.gcs.data.transport

import org.junit.Assert.*
import org.junit.Test

/** Production calibration rules against an in-memory fake. No network, rover or sensor. */
class RoverCalibrationTest {
    private val token = "fixture-token-not-a-rover-secret"

    private inner class Bench {
        val control = RoverCalibration("cal-test")
        var now = 0L
        var supported = true
        var phase = RoverCalibrationPhase.IDLE
        var accuracy = 0
        var armed = false
        var estop = false
        var answers = true
        var accel: List<Double>? = null
        val log = mutableListOf<String>()

        fun receive(commands: List<RoverBenchCommand>) = commands.forEach {
            assertEquals("rover/v1/cmd/calibrate", it.key)
            assertFalse(it.urgent)
            assertTrue(it.payload, "\"cmd\":\"calibrate\",\"token\":\"$token\",\"sensor\":\"compass\"" in it.payload)
            val action = Regex("\"action\":\"([a-z]+)\"").find(it.payload)!!.groupValues[1]
            log += action
            if (answers) phase = when (action) {
                "start" -> RoverCalibrationPhase.RUNNING
                "save" -> RoverCalibrationPhase.SAVED
                else -> RoverCalibrationPhase.IDLE
            }
        }

        fun report() = receive(control.observe(RoverZenohTelemetry(
            RoverJsonTelemetry(1.0, 0, armed, estop, emptyList(), 0, 0.0, 0.0, 0.0), "init", null,
            calibration = RoverCalibrationReport(phase, accuracy, accel = accel).takeIf { supported }), now, now))

        fun run(ms: Long) {
            val end = now + ms
            while (now < end) {
                now += 50
                if (now % 200 == 0L) report()
                receive(control.tick(now))
            }
        }

        fun status() = control.status(now)
        fun start() = receive(control.start(token, now))
        fun running(): Bench { run(200); start(); run(400); assertTrue(status().own); return this }
        fun finishSteps() { while (status().step != null) receive(control.stepDone(now)) }
        fun lastId() = "cal-test-${log.size}"
    }

    @Test fun olderRoverSoftwareIsNeverSentTheCommand() {
        val bench = Bench().apply { supported = false; run(200); start(); run(5_000) }
        assertFalse(bench.status().supported)
        assertTrue(bench.log.isEmpty())
    }

    @Test fun startIsRefusedWhileArmedStoppedStaleBusyOrWithoutAToken() {
        for (change in listOf<Bench.() -> Unit>({ armed = true }, { estop = true }, { phase = RoverCalibrationPhase.RUNNING })) {
            val bench = Bench().apply { change(); run(200); start() }
            assertTrue(bench.log.isEmpty())
            assertNotNull(bench.status().startBlock)
        }
        val stale = Bench().apply { run(200); now += 1_001; start() }
        assertTrue(stale.log.isEmpty())
        val bench = Bench().apply { run(200); receive(control.start("bad\"token", now)) }
        assertTrue(bench.log.isEmpty())
    }

    @Test fun saveWaitsForHighAccuracyAndTelemetryConfirmsIt() {
        val bench = Bench().running()
        bench.accuracy = 2; bench.run(400)
        assertFalse(bench.status().canSave)
        bench.receive(bench.control.save(bench.now))
        assertEquals(listOf("start"), bench.log)
        bench.accuracy = 3; bench.run(400)
        assertFalse("the guided steps come first", bench.status().canSave)
        bench.finishSteps()
        assertTrue(bench.status().canSave)
        bench.receive(bench.control.save(bench.now))
        assertTrue("an unconfirmed save is not success", bench.status().waiting)
        bench.run(400)
        assertEquals(listOf("start", "save"), bench.log)
        assertTrue(bench.status().message.startsWith("Saved"))
        assertFalse(bench.status().own)
    }

    @Test fun anUnansweredSaveIsReportedAsNotConfirmed() {
        val bench = Bench().running().apply { accuracy = 3; run(400); finishSteps(); answers = false; receive(control.save(now)); run(6_000) }
        assertTrue(bench.status().message, "not confirmed" in bench.status().message)
        assertEquals(1, bench.log.count { it == "save" })
    }

    @Test fun anUnansweredStartIsWithdrawn() {
        val bench = Bench().apply { answers = false; run(200); start(); run(3_500) }
        assertEquals("cancel", bench.log[1])
        assertFalse(bench.log.count { it == "start" } > 1)
    }

    @Test fun leavingArmingOrAnEstopCancelsOnce() {
        for (change in listOf<Bench.() -> Unit>({ receive(control.leave(now)) }, { armed = true }, { estop = true })) {
            val bench = Bench().running().apply { change(); run(2_000) }
            assertEquals(listOf("start", "cancel"), bench.log)
            assertFalse(bench.status().own)
        }
        val idle = Bench().apply { run(200); receive(control.leave(now)) }
        assertTrue("closing an idle page sends nothing", idle.log.isEmpty())
    }

    @Test fun aLostCancelIsRetriedForThreeSecondsOnly() {
        val bench = Bench().running().apply { answers = false; receive(control.cancel("", now)); run(10_000) }
        assertEquals(3, bench.log.count { it == "cancel" })
        assertTrue("not confirmed" in bench.status().message)
    }

    @Test fun someoneElsesCalibrationNeedsTheTokenToCancel() {
        val bench = Bench().apply { phase = RoverCalibrationPhase.RUNNING; run(200) }
        assertFalse(bench.status().own)
        bench.receive(bench.control.cancel("", bench.now))
        assertTrue(bench.log.isEmpty())
        bench.receive(bench.control.cancel(token, bench.now))
        assertEquals(listOf("cancel"), bench.log)
    }

    @Test fun refusalEndsTheRequestWithoutShowingTheToken() {
        val bench = Bench().apply { answers = false; run(200); start() }
        bench.control.observeReply(RoverCommandReply("other-1", "calibrate", false, "no"))
        assertTrue(bench.status().waiting)
        bench.control.observeReply(RoverCommandReply(bench.lastId(), "calibrate", false, "bad $token"))
        assertEquals("The rover refused: bad [hidden]", bench.status().message)
        bench.run(5_000)
        assertEquals(listOf("start"), bench.log)
    }

    @Test fun closingTheSessionCancelsAndDoesNotClaimAResult() {
        val bench = Bench().running()
        bench.receive(bench.control.sessionClosed(bench.now))
        assertEquals(listOf("start", "cancel"), bench.log)
        assertTrue("not known" in bench.status().message)
        assertFalse(bench.status().supported)
    }

    @Test fun stepsFollowMissionPlannersOrderAndSendNothing() {
        val bench = Bench().running()
        val seen = mutableListOf<CalibrationStep>()
        while (true) { seen += bench.status().step ?: break; bench.receive(bench.control.stepDone(bench.now)) }
        assertEquals(CalibrationStep.entries.toList(), seen)
        assertEquals(listOf("start"), bench.log)
        bench.receive(bench.control.repeatSteps())
        assertEquals(CalibrationStep.LEVEL, bench.status().step)
    }

    @Test fun aReportedPositionMustMatchAndBeHeldStill() {
        val bench = Bench().running()
        bench.accel = listOf(0.0, 0.0, 9.8); bench.run(400)
        assertTrue(bench.status().inPosition)
        bench.receive(bench.control.stepDone(bench.now))
        assertEquals("the operator cannot claim it early", CalibrationStep.LEVEL, bench.status().step)
        bench.accel = listOf(0.0, 0.0, 14.0); bench.run(400)
        assertFalse("moving is not still", bench.status().inPosition)
        bench.accel = listOf(0.0, 0.0, 9.8); bench.run(2_600)
        assertEquals(CalibrationStep.LEFT_SIDE, bench.status().step)
        for ((step, accel) in listOf(CalibrationStep.LEFT_SIDE to listOf(0.5, -9.7, 0.3), CalibrationStep.RIGHT_SIDE to listOf(0.0, 9.8, 0.0),
            CalibrationStep.NOSE_DOWN to listOf(-9.8, 0.0, 0.0), CalibrationStep.NOSE_UP to listOf(9.8, 0.0, 0.0),
            CalibrationStep.ON_BACK to listOf(0.0, 0.0, -9.8))) {
            assertEquals(step, bench.status().step)
            bench.run(3_000)
            assertEquals("the last position does not count", step, bench.status().step)
            bench.accel = accel; bench.run(2_600)
        }
        assertEquals(CalibrationStep.NORTH, bench.status().step)
        assertFalse("directions are confirmed by the operator", bench.status().checksPosition)
    }

    @Test fun tiltingCanBeSkippedAtOnceAndANewStartClearsTheSteps() {
        val bench = Bench().running()
        bench.receive(bench.control.stepDone(bench.now))
        bench.receive(bench.control.skip(true))
        assertEquals(CalibrationStep.NORTH, bench.status().step)
        assertEquals(5, bench.status().skipped.size)
        bench.receive(bench.control.cancel("", bench.now)); bench.run(400)
        bench.running()
        assertEquals(CalibrationStep.LEVEL, bench.status().step)
        assertTrue(bench.status().skipped.isEmpty())
    }

    private fun check(n: Double, e: Double, s: Double, w: Double) = HeadingCheck(mapOf(
        CompassPoint.NORTH to n, CompassPoint.EAST to e, CompassPoint.SOUTH to s, CompassPoint.WEST to w))

    @Test fun directionCheckSeparatesGoodOffsetAndUnevenHeadings() {
        assertEquals(HeadingVerdict.INCOMPLETE, HeadingCheck(mapOf(CompassPoint.NORTH to 0.0)).verdict)
        assertEquals(HeadingVerdict.GOOD, check(355.0, 95.0, 180.0, 262.0).verdict)
        assertEquals(HeadingVerdict.SAME_OFFSET, check(30.0, 120.0, 212.0, 299.0).verdict)
        assertEquals("a sensor mounted backwards", HeadingVerdict.SAME_OFFSET, check(178.0, 272.0, 1.0, 89.0).verdict)
        // The owner's hand test of 2026-12-25.
        val owner = check(329.57, 61.08, 208.06, 299.06)
        assertEquals(HeadingVerdict.UNEVEN, owner.verdict)
        assertEquals(-30.43, owner.error(CompassPoint.NORTH)!!, 0.001)
        assertEquals(30.43, owner.worst!!, 0.001)
    }
}
