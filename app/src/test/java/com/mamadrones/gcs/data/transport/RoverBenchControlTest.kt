package com.mamadrones.gcs.data.transport

import java.util.Locale
import org.junit.Assert.*
import org.junit.Test

/** Production bench rules against an in-memory fake. No network or rover, and no physical evidence. */
class RoverBenchControlTest {
    private val token = "fixture-token-not-a-rover-secret"

    /** Applies the reported rules: 0.4 s manual timeout, token check, unique request IDs. */
    private inner class FakeRover {
        var now = 0L
        var armed = false
        var mode = 0
        var estop = false
        var esp32Ok = true
        var owner: String? = "app_only"
        var acceptsArm = true
        var acceptsSource = true
        var dropDisarms = 0
        var goals = 0
        var acceptsStop = true
        var lat = 19.0
        var lon = 75.0
        val log = mutableListOf<RoverBenchCommand>()
        private val seen = mutableSetOf<String>()
        private var vx = 0.0
        private var lastManual: Long? = null

        val wheel: Double get() = if (!armed || estop || !esp32Ok || owner != "app_only" || mode != 1 ||
            lastManual?.let { now - it < 400 } != true) 0.0 else vx

        fun receive(commands: List<RoverBenchCommand>) = commands.forEach { command ->
            log += command
            val payload = command.payload
            assertTrue(payload, "\"token\":\"$token\"" in payload)
            assertTrue("duplicate req_id", seen.add(Regex("\"req_id\":\"([^\"]+)\"").find(payload)!!.groupValues[1]))
            when (command.key) {
                "rover/v1/cmd/arm" -> if ("\"arm\":true" in payload) { if (acceptsArm) armed = true }
                    else if (dropDisarms > 0) dropDisarms-- else armed = false
                "rover/v1/cmd/set_mode" -> {
                    assertTrue(payload, "\"mode\":1," in payload || "\"mode\":4," in payload)
                    mode = if ("\"mode\":4," in payload) 4 else 1
                }
                "rover/v1/cmd/goal" -> goals++
                "rover/v1/cmd/estop" -> {
                    assertTrue("the app must never clear an E-stop", "\"estop\":true" in payload)
                    if (acceptsStop) { estop = true; armed = false }
                }
                "rover/v1/cmd/ping" -> Unit
                "rover/v1/cmd/set_source" -> {
                    assertTrue("only app_only may be requested", "\"source\":\"app_only\"" in payload)
                    if (acceptsSource) owner = "app_only"
                }
                "rover/v1/cmd/manual" -> {
                    vx = Regex("\"vx\":(-?[0-9.]+)").find(payload)!!.groupValues[1].toDouble(); lastManual = now
                }
                else -> fail("unexpected key ${command.key}")
            }
        }

        fun report() = RoverBenchReport(now, mode, armed, estop, esp32Ok, owner, lat, lon)
        fun count(text: String) = log.count { text in it.payload }
    }

    private inner class Bench {
        val control = RoverBenchControl("test")
        val rover = FakeRover()

        /** 50 ms ticks with telemetry every 200 ms, as the rover reports. */
        fun run(durationMs: Long, reports: Boolean = true) {
            val end = rover.now + durationMs
            while (rover.now < end) {
                rover.now += 50
                if (reports && rover.now % 200 == 0L) report()
                rover.receive(control.tick(rover.now))
            }
        }

        fun report() = rover.receive(control.observe(rover.report(), rover.now))
        fun unlock() = control.unlock(token, rover.now)
        fun status() = control.status(rover.now)

        fun armed(): Bench {
            run(200); assertTrue(unlock())
            rover.receive(control.arm(rover.now)); run(400)
            rover.receive(control.manualMode(rover.now)); run(400)
            assertTrue(status().message, status().canDrive)
            return this
        }

        fun driving(): Bench {
            armed(); control.hold("Forward", 0.2, 0.0); run(400)
            assertEquals(0.2, rover.wheel, 0.0)
            return this
        }
    }

    private fun Bench.goTo(latitude: Double = 19.00009) =
        rover.receive(control.goTo(latitude, 75.0, 0.2, rover.now))

    private fun Bench.accept(ok: Boolean = true) {
        val id = Regex("\"req_id\":\"([^\"]+)\"")
            .find(rover.log.last { it.key == "rover/v1/cmd/goal" }.payload)!!.groupValues[1]
        control.observeReply(RoverCommandReply(id, "goal", ok, "test"))
    }

    private fun FakeRover.pings() = log.count { it.key == "rover/v1/cmd/ping" }

    @Test fun guidedModeFollowsOnlyAnAcceptedTargetAndPingsOnlyWhileItRuns() {
        val bench = Bench().armed()
        bench.run(2_000)
        assertEquals("no ping without a target", 0, bench.rover.pings())
        bench.goTo()
        bench.run(500)
        assertEquals(1, bench.rover.goals)
        assertEquals("guided mode must wait for the rover to accept", 1, bench.rover.mode)
        bench.accept()
        bench.run(500)
        assertEquals(4, bench.rover.mode)
        assertTrue(bench.status().goalRunning)
        assertFalse(bench.status().canDrive)
        bench.run(3_000)
        assertTrue(bench.rover.pings() in 3..5)
        bench.rover.receive(bench.control.disarm(bench.rover.now))
        bench.run(600)
        assertFalse(bench.rover.armed)
        val pings = bench.rover.pings()
        bench.run(3_000)
        assertEquals(pings, bench.rover.pings())
    }

    @Test fun refusedOrUnansweredTargetNeverEntersGuidedMode() {
        val refused = Bench().armed()
        refused.goTo(); refused.accept(ok = false); refused.run(4_000)
        assertEquals(1, refused.rover.mode)
        assertFalse(refused.status().goalRunning)

        val silent = Bench().armed()
        silent.goTo(); silent.run(4_000)
        assertEquals(1, silent.rover.mode)
        assertFalse("an unanswered target disarms", silent.rover.armed)
    }

    @Test fun targetIsRefusedWhenFarUnarmedOrWithoutAPosition() {
        val unarmed = Bench().apply { run(200); unlock() }
        unarmed.goTo()
        val far = Bench().armed()
        far.goTo(latitude = 19.001)
        val noFix = Bench().apply { rover.lat = 0.0; rover.lon = 0.0 }.armed()
        noFix.goTo()
        listOf(unarmed, far, noFix).forEach { assertEquals(0, it.rover.goals) }
    }

    @Test fun leavingTheScreenDuringAGoalDisarmsAndStopsPinging() {
        val bench = Bench().armed()
        bench.goTo(); bench.accept(); bench.run(500)
        bench.rover.receive(bench.control.lock(RoverBenchBlock.LEFT_SCREEN, bench.rover.now))
        assertFalse(bench.rover.armed)
        val pings = bench.rover.pings()
        bench.run(3_000)
        assertEquals(pings, bench.rover.pings())
    }

    @Test fun correctionCommandCarriesBase64AndHidesTheToken() {
        val command = roverCorrectionCommand(token, byteArrayOf(1, 2, 3), "rtcm-1")
        assertTrue("\"data\":\"AQID\"" in command.payload)
        assertFalse(token in command.toString())
    }

    private fun FakeRover.stops() = log.count { it.key == "rover/v1/cmd/estop" }

    @Test fun emergencyStopWorksLockedUnderTheRemoteAndNeedsAValidToken() {
        val bench = Bench().apply { rover.owner = "r12_only"; rover.armed = true; run(200) }
        assertFalse(bench.unlock())
        bench.rover.receive(bench.control.emergencyStop("bad\"token", bench.rover.now))
        assertEquals(0, bench.rover.stops())
        bench.rover.receive(bench.control.emergencyStop(token, bench.rover.now))
        bench.run(2_000)
        assertTrue(bench.rover.estop)
        assertEquals("confirmed, so no retry", 1, bench.rover.stops())
    }

    @Test fun emergencyStopRetriesThenSaysItWasNotConfirmed() {
        val bench = Bench().driving()
        bench.rover.acceptsStop = false
        bench.rover.receive(bench.control.emergencyStop("", bench.rover.now))
        bench.run(4_000)
        assertTrue(bench.rover.stops() in 5..7)
        assertTrue(bench.status().message.startsWith("E-stop was not confirmed"))
    }

    @Test fun onlyEmergencyStopAndItsRetriesAreUrgent() {
        val bench = Bench().driving()
        bench.rover.acceptsStop = false
        bench.rover.receive(bench.control.emergencyStop("", bench.rover.now))
        bench.run(4_000)
        assertTrue("retries were sent", bench.rover.stops() > 1)
        bench.rover.log.forEach { assertEquals(it.key, it.key == "rover/v1/cmd/estop", it.urgent) }
        assertFalse(roverCorrectionCommand(token, byteArrayOf(1), "rtcm-1").urgent)
    }

    private fun Bench.assertStoppedAndLocked() {
        assertFalse(status().unlocked)
        assertEquals(0.0, rover.wheel, 0.0)
        val sent = rover.count("\"cmd\":\"manual\"")
        run(1_000)
        assertEquals("nothing may drive after a lock", sent, rover.count("\"cmd\":\"manual\""))
    }

    @Test fun startsLockedAndSendsNothing() {
        val bench = Bench()
        bench.run(1_000)
        bench.control.hold("Forward", 0.2, 0.0)
        bench.rover.receive(bench.control.arm(bench.rover.now) + bench.control.disarm(bench.rover.now) +
            bench.control.manualMode(bench.rover.now))
        bench.run(1_000)
        assertFalse(bench.status().unlocked)
        assertTrue(bench.rover.log.isEmpty())
    }

    @Test fun unlockIsRefusedUnlessEveryLinkConditionHolds() {
        val cases = mapOf<RoverBenchBlock, FakeRover.() -> Unit>(
            RoverBenchBlock.OWNER_UNKNOWN to { owner = null },
            RoverBenchBlock.NOT_OWNER to { owner = "r12_only" },
            RoverBenchBlock.ESTOP to { estop = true },
            RoverBenchBlock.ESP32_LOST to { esp32Ok = false },
        )
        cases.forEach { (block, change) ->
            val bench = Bench().apply { rover.change(); run(200) }
            assertFalse("$block", bench.unlock())
            assertEquals(block, bench.status().linkBlock)
        }
        // `auto` may unlock so that control can be requested, but not while anything else is wrong.
        for (change in listOf<FakeRover.() -> Unit>({ estop = true }, { esp32Ok = false })) {
            val auto = Bench().apply { rover.owner = "auto"; rover.change(); run(200) }
            assertFalse(auto.unlock())
        }
        assertFalse("no report", Bench().unlock())
        val stale = Bench().apply { run(200); rover.now += 1_001 }
        assertFalse(stale.unlock())
        assertEquals(RoverBenchBlock.STALE_REPORT, stale.status().linkBlock)
        val future = RoverBenchControl("test").apply { observe(RoverBenchReport(10, 0, false, false, true, "app_only"), 9) }
        assertFalse(future.unlock(token, 9))
    }

    @Test fun takingControlFromAutoNeedsATapAndIsSentOnce() {
        val bench = Bench().apply { rover.owner = "auto"; run(200) }
        assertTrue(bench.unlock())
        bench.control.hold("Forward", 0.2, 0.0)
        bench.rover.receive(bench.control.arm(bench.rover.now) + bench.control.manualMode(bench.rover.now))
        bench.run(1_000)
        assertTrue("unlocking in auto must send nothing", bench.rover.log.isEmpty())
        bench.control.release("Forward")
        bench.rover.receive(bench.control.takeControl(bench.rover.now))
        bench.rover.receive(bench.control.takeControl(bench.rover.now))
        bench.run(1_000)
        assertEquals(1, bench.rover.count("set_source"))
        assertEquals("app_only", bench.rover.owner)
        assertTrue(bench.status().unlocked && bench.status().canArm)
        assertFalse(bench.rover.armed)
    }

    @Test fun controlIsNeverRequestedFromTheR12OrWhileArmed() {
        val r12 = Bench().apply { rover.owner = "auto"; run(200) }
        assertTrue(r12.unlock())
        r12.rover.owner = "r12_only"; r12.run(400)
        assertFalse(r12.status().unlocked)
        assertTrue(r12.control.takeControl(r12.rover.now).isEmpty())
        val armed = Bench().apply { rover.owner = "auto"; rover.armed = true; run(200) }
        assertTrue(armed.unlock())
        assertFalse(armed.status().canTakeControl)
        assertTrue(armed.control.takeControl(armed.rover.now).isEmpty())
    }

    @Test fun aRefusedOrLostControlRequestIsNotRetried() {
        val refused = Bench().apply { rover.owner = "auto"; rover.acceptsSource = false; run(200) }
        assertTrue(refused.unlock())
        refused.rover.receive(refused.control.takeControl(refused.rover.now)); refused.run(5_000)
        assertEquals(1, refused.rover.count("set_source"))
        val lost = Bench().armed()
        lost.rover.owner = "auto"; lost.run(400)
        assertFalse("losing app_only must lock", lost.status().unlocked)
        assertEquals(0, lost.rover.count("set_source"))
    }

    @Test fun unsafeTokensAreRefused() {
        val bench = Bench().apply { run(200) }
        listOf("", "a\"b", "a\\b", "a\nb", "é", "x".repeat(129)).forEach {
            assertFalse(bench.control.unlock(it, bench.rover.now))
        }
        assertTrue(bench.unlock())
    }

    @Test fun payloadsMatchTheReportedFormatInAnyLocale() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            val bench = Bench().driving()
            assertEquals("{\"cmd\":\"arm\",\"token\":\"$token\",\"arm\":true,\"req_id\":\"test-1\"}", bench.rover.log[0].payload)
            assertEquals("{\"cmd\":\"set_mode\",\"token\":\"$token\",\"mode\":1,\"req_id\":\"test-2\"}", bench.rover.log[1].payload)
            assertEquals("{\"cmd\":\"manual\",\"token\":\"$token\",\"vx\":0.200,\"vy\":0.000,\"omega\":0.000,\"req_id\":\"test-3\"}",
                bench.rover.log[2].payload)
            assertFalse(token in bench.rover.log[0].toString())
        } finally { Locale.setDefault(previous) }
    }

    @Test fun unlockAloneNeverArmsOrMoves() {
        val bench = Bench().apply { run(200); unlock() }
        bench.control.hold("Forward", 0.2, 0.0)
        bench.run(2_000)
        assertTrue(bench.rover.log.isEmpty())
    }

    @Test fun aRoverArmedElsewhereCannotBeDrivenUntilDisarmedAndArmedHere() {
        val bench = Bench().apply { rover.armed = true; rover.mode = 1; run(200); unlock() }
        bench.control.hold("Forward", 0.2, 0.0)
        bench.run(500)
        assertEquals(RoverBenchBlock.NOT_ARMED_HERE, bench.status().driveBlock)
        assertTrue(bench.control.arm(bench.rover.now).isEmpty())
        assertEquals(0.0, bench.rover.wheel, 0.0)
        bench.control.release("Forward")
        bench.rover.receive(bench.control.disarm(bench.rover.now)); bench.run(400)
        assertFalse(bench.rover.armed)
        bench.rover.receive(bench.control.arm(bench.rover.now)); bench.run(400)
        assertTrue(bench.status().canDrive)
    }

    @Test fun armIsRefusedInAutonomousModes() {
        listOf(2, 3, 4).forEach { mode ->
            val bench = Bench().apply { rover.mode = mode; run(200); unlock() }
            assertTrue(bench.control.arm(bench.rover.now).isEmpty())
        }
    }

    @Test fun unconfirmedArmIsWithdrawn() {
        val bench = Bench().apply { rover.acceptsArm = false; run(200); unlock() }
        bench.rover.receive(bench.control.arm(bench.rover.now))
        bench.run(2_900)
        assertEquals(0, bench.rover.count("\"arm\":false"))
        bench.run(200)
        assertEquals(1, bench.rover.count("\"arm\":false"))
        assertTrue(bench.status().message, "did not report armed" in bench.status().message)
    }

    @Test fun holdStreamsAtTenHertzAndReleaseSendsOneZero() {
        val bench = Bench().armed()
        bench.control.hold("Forward", 0.2, 0.0)
        bench.run(1_000)
        assertEquals(10, bench.rover.count("\"vx\":0.200"))
        bench.rover.receive(bench.control.release("Forward"))
        assertEquals(0.0, bench.rover.wheel, 0.0)
        bench.run(1_000)
        assertEquals(1, bench.rover.count("\"vx\":0.000"))
        assertTrue("release does not disarm or lock", bench.rover.armed && bench.status().unlocked)
    }

    @Test fun aSecondFingerIsIgnored() {
        val bench = Bench().driving()
        bench.control.hold("Reverse", -0.2, 0.0)
        assertTrue(bench.control.release("Reverse").isEmpty())
        bench.run(200)
        assertEquals(0.2, bench.rover.wheel, 0.0)
        bench.rover.receive(bench.control.release("Forward"))
        bench.run(500)
        assertEquals(0.0, bench.rover.wheel, 0.0)
    }

    @Test fun lostTelemetryStopsDisarmsAndLocks() {
        val bench = Bench().driving()
        bench.run(1_200, reports = false)
        assertFalse(bench.rover.armed)
        bench.assertStoppedAndLocked()
    }

    @Test fun usbLossDisarmsSoAReplugCannotRestartMotion() {
        val bench = Bench().driving()
        bench.rover.esp32Ok = false
        bench.run(400)
        assertFalse(bench.rover.armed)
        bench.rover.esp32Ok = true
        bench.assertStoppedAndLocked()
    }

    /** Known limit: the app cannot react to a loss that no telemetry report showed. */
    @Test fun briefUsbReplugBetweenReportsIsInvisibleToTheApp() {
        val bench = Bench().driving()
        bench.rover.esp32Ok = false
        bench.run(100)
        bench.rover.esp32Ok = true
        bench.run(200)
        assertEquals("only a latch on the rover can stop this", 0.2, bench.rover.wheel, 0.0)
    }

    @Test fun estopAndTakeoverLockWithoutSendingAnythingMore() {
        val changes = listOf<FakeRover.() -> Unit>({ estop = true }, { owner = "r12_only" }, { owner = "auto" }, { owner = null })
        changes.forEach { change ->
            val bench = Bench().driving()
            bench.rover.change()
            bench.rover.receive(bench.control.release("nobody"))
            val before = bench.rover.log.size
            bench.report()
            bench.run(1_000)
            assertEquals(before, bench.rover.log.size)
            assertFalse(bench.status().unlocked)
        }
    }

    @Test fun leavingTheScreenAndOperatorLockStopAndDisarm() {
        listOf(RoverBenchBlock.LEFT_SCREEN, RoverBenchBlock.OPERATOR_LOCKED).forEach { reason ->
            val bench = Bench().driving()
            bench.rover.receive(bench.control.lock(reason, bench.rover.now))
            assertFalse(bench.rover.armed)
            bench.assertStoppedAndLocked()
        }
    }

    @Test fun closingTheSessionSendsZeroThenDisarmThenNothing() {
        val bench = Bench().driving()
        val commands = bench.control.sessionClosed(bench.rover.now)
        assertEquals(listOf("rover/v1/cmd/manual", "rover/v1/cmd/arm"), commands.map { it.key })
        bench.run(4_000, reports = false)
        assertFalse(bench.status().unlocked)
        assertEquals("no retry without a session", 1, commands.count { "\"arm\":false" in it.payload })
        assertEquals(0, bench.rover.count("\"arm\":false"))
    }

    @Test fun aFingerHeldThroughALockCannotDriveAfterUnlockingAgain() {
        val bench = Bench().driving()
        bench.rover.receive(bench.control.lock(RoverBenchBlock.LEFT_SCREEN, bench.rover.now))
        bench.run(400)
        assertTrue(bench.unlock())
        bench.rover.receive(bench.control.arm(bench.rover.now)); bench.run(600)
        assertTrue(bench.status().canDrive)
        assertEquals(0.0, bench.rover.wheel, 0.0)
        bench.control.release("Forward"); bench.control.hold("Forward", 0.2, 0.0); bench.run(200)
        assertEquals(0.2, bench.rover.wheel, 0.0)
    }

    @Test fun stalledAppStopsUntilReleased() {
        val bench = Bench().driving()
        bench.rover.now += 350
        bench.report()
        bench.rover.receive(bench.control.tick(bench.rover.now))
        assertEquals(1, bench.rover.count("\"vx\":0.000"))
        bench.run(1_000)
        assertEquals(0.0, bench.rover.wheel, 0.0)
        bench.control.release("Forward"); bench.control.hold("Forward", 0.2, 0.0); bench.run(200)
        assertEquals(0.2, bench.rover.wheel, 0.0)
    }

    @Test fun inputOutsideTheBenchLimitsIsRefusedNotClamped() {
        listOf(Double.NaN to 0.0, 0.351 to 0.0, -0.351 to 0.0, 0.0 to 0.501, 0.0 to Double.POSITIVE_INFINITY).forEach { (vx, turn) ->
            val bench = Bench().armed()
            bench.control.hold("Forward", vx, turn)
            bench.run(500)
            assertEquals(0, bench.rover.count("\"cmd\":\"manual\""))
            bench.control.release("Forward"); bench.control.hold("Forward", BENCH_MAX_SPEED_MPS, 0.0); bench.run(200)
            assertEquals(BENCH_MAX_SPEED_MPS, bench.rover.wheel, 0.0)
        }
    }

    @Test fun lostDisarmIsRetriedAndFailureIsShown() {
        val retried = Bench().armed()
        retried.rover.dropDisarms = 2
        retried.rover.receive(retried.control.disarm(retried.rover.now))
        retried.run(1_500)
        assertFalse(retried.rover.armed)
        assertEquals(3, retried.rover.count("\"arm\":false"))

        val failed = Bench().armed()
        failed.rover.dropDisarms = 100
        failed.rover.receive(failed.control.disarm(failed.rover.now))
        failed.run(3_200)
        assertTrue(failed.status().message, "R12 E-stop" in failed.status().message)
        val sent = failed.rover.count("\"arm\":false")
        failed.run(2_000)
        assertEquals("retries are bounded", sent, failed.rover.count("\"arm\":false"))
    }

    @Test fun disarmRetriesEndWhenTheR12TakesOver() {
        val bench = Bench().armed()
        bench.rover.dropDisarms = 100
        bench.rover.receive(bench.control.lock(RoverBenchBlock.OPERATOR_LOCKED, bench.rover.now))
        bench.rover.owner = "r12_only"
        bench.run(400)
        val sent = bench.rover.log.size
        bench.run(3_000)
        assertEquals(sent, bench.rover.log.size)
    }

    @Test fun aRefusalIsShownForOwnRequestsOnlyAndChangesNothingSent() {
        val bench = Bench().apply { rover.acceptsArm = false; run(200) }
        assertTrue(bench.unlock())
        bench.rover.receive(bench.control.arm(bench.rover.now))
        val id = Regex("\"req_id\":\"([^\"]+)\"").find(bench.rover.log.last().payload)!!.groupValues[1]
        val sent = bench.rover.log.size
        bench.control.observeReply(RoverCommandReply("other-1", "arm", false, "not ours"))
        assertNull(bench.status().refusal)
        bench.control.observeReply(RoverCommandReply(id, "arm", false, "sticks not centered $token"))
        assertEquals("arm: sticks not centered [hidden]", bench.status().refusal)
        assertEquals(sent, bench.rover.log.size)
        // The automatic disarm is acknowledged under the same name and must not hide the refusal.
        bench.control.observeReply(RoverCommandReply("test-99", "arm", true, "disarmed"))
        assertNotNull(bench.status().refusal)
        assertFalse(bench.status().canDrive)
    }

    @Test fun aRoverLatchedEsp32StopLocksAndSendsNoDisarm() {
        // The rover clears its latch on arm=false, so an automatic disarm here would undo the stop.
        val bench = Bench().driving()
        val sent = bench.rover.count("\"arm\":false")
        bench.rover.estop = true; bench.rover.mode = 255; bench.rover.armed = false
        bench.run(4_000)
        assertFalse(bench.status().unlocked)
        assertEquals(sent, bench.rover.count("\"arm\":false"))
        assertEquals(0.0, bench.rover.wheel, 0.0)
    }

    @Test fun telemetryMappingTreatsMissingFieldsAsUnsafe() {
        val base = RoverJsonTelemetry(1.0, 1, true, false, emptyList(), 0, 0.0, 0.0, 0.0)
        fun map(value: RoverJsonTelemetry, esp32: String? = "OK") = RoverBenchReport.from(
            RoverZenohTelemetry(value, "zenoh_remote", esp32?.let { RoverComponentReport(mapOf("esp32" to it)) }), 0)
        assertFalse(map(base).estop)
        assertNull(map(base).controlOwner)
        assertFalse(map(base, null).esp32Ok)
        assertFalse(map(base, "DISCONNECTED").esp32Ok)
        assertTrue(map(base.copy(estop = true)).estop)
        assertTrue(map(base.copy(mode = 255)).estop)
        assertTrue(map(base.copy(faults = listOf("ESTOP_ACTIVE"))).estop)
        assertEquals("control_owner", RoverZenohTelemetryParser.CONTROL_OWNER_FIELD)
    }
}
