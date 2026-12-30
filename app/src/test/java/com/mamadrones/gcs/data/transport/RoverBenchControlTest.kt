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
        /** Everything except pings and speeds, which the app sends by itself after an unlock. */
        val log = mutableListOf<RoverBenchCommand>()
        val pingTimes = mutableListOf<Long>()
        val speeds = mutableListOf<RoverBenchCommand>()
        /** Null: no answer. */
        var acceptsSpeed: Boolean? = true
        var clears = 0
        var acceptsClear = true
        var goalState: String? = null
        var missionState: String? = null
        var missionId = "none"
        var speedSet: Double? = null
        var headingSource: String? = "gps_cog+gyro"
        var headingState = "idle"
        var answersHeading = true
        var rtk = 3
        var remoteOk = true
        var imuOk = true
        var gpsOk = true
        var headingReady: Boolean? = null
        var answersMissions = true
        val actions = mutableListOf<String>()
        val replies = mutableListOf<RoverCommandReply>()
        /** Newer rover software may report mode 0 until it is armed. */
        var hidesModeWhileDisarmed = false
        private val seen = mutableSetOf<String>()
        private var vx = 0.0
        private var lastManual: Long? = null

        val wheel: Double get() = if (!armed || estop || !esp32Ok || owner != "app_only" || mode != 1 ||
            lastManual?.let { now - it < 400 } != true) 0.0 else vx

        fun receive(commands: List<RoverBenchCommand>) = commands.forEach { command ->
            when (command.key) {
                "rover/v1/cmd/ping" -> pingTimes += now
                "rover/v1/cmd/set_speed" -> speeds += command
                else -> log += command
            }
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
                "rover/v1/cmd/estop" -> if ("\"estop\":true" in payload) {
                    if (acceptsStop) { estop = true; armed = false }
                } else {
                    assertTrue(payload, "\"estop\":false" in payload)
                    clears++
                    if (acceptsClear) estop = false
                }
                "rover/v1/cmd/ping" -> Unit
                "rover/v1/cmd/mission" -> mission(payload)
                "rover/v1/cmd/set_heading" -> if (answersHeading) {
                    val start = "\"action\":\"start\"" in payload
                    if (start) { headingState = "running"; headingSource = null }
                    else { assertTrue(payload, "\"action\":\"cancel\"" in payload); headingState = "failed" }
                    replies += RoverCommandReply(Regex("\"req_id\":\"([^\"]+)\"").find(payload)!!.groupValues[1],
                        "set_heading", true, "test")
                }
                "rover/v1/cmd/set_speed" -> acceptsSpeed?.let { ok ->
                    val speed = Regex("\"speed\":([0-9.]+)").find(payload)!!.groupValues[1].toDouble()
                    if (ok) speedSet = speed
                    replies += RoverCommandReply(Regex("\"req_id\":\"([^\"]+)\"").find(payload)!!.groupValues[1],
                        "set_speed", ok, "test", speedMps = speed.takeIf { ok })
                }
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

        /** Rules reported by the builder on 2026-12-26: a start or resume needs mode 4 and armed. */
        private fun mission(payload: String) {
            fun field(name: String) = Regex("\"$name\":\"([^\"]+)\"").find(payload)?.groupValues?.get(1)
            val action = field("action")!!
            actions += action
            if (!answersMissions) return
            val moves = armed && mode == 4 && !estop
            val ok = when (action) {
                "upload" -> { missionId = field("id")!!; missionState = "ready"; true }
                "start", "resume" -> moves.also { if (it) missionState = "running" }
                "pause" -> { missionState = "paused"; true }
                "abort" -> { missionState = "aborted"; true }
                else -> true
            }
            replies += RoverCommandReply(field("req_id")!!, "mission", ok, "test",
                if (action == "get") RoverMissionPlan(missionId, 2, speedSet) else null)
        }

        fun report() = RoverBenchReport(now, if (hidesModeWhileDisarmed && !armed) 0 else mode, armed, estop,
            esp32Ok, owner, lat, lon, RoverProgress(goalState, mission =
                missionState?.let { RoverMissionReport(missionId, it) }, speedSetMps = speedSet,
                headingSource = headingSource, headingDrive = RoverHeadingDrive(headingState),
                headingReady = headingReady), rtk, remoteOk, imuOk, gpsOk)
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
                rover.replies.toList().also { rover.replies.clear() }.forEach(control::observeReply)
            }
        }

        fun report() = rover.receive(control.observe(rover.report(), rover.now))
        /** One report period, so that the first speed is sent and answered. */
        fun unlock() = control.unlock(token, rover.now).also { if (it) run(200) }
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
        rover.receive(control.goTo(latitude, 75.0, rover.now))

    private fun Bench.accept(ok: Boolean = true) {
        val id = Regex("\"req_id\":\"([^\"]+)\"")
            .find(rover.log.last { it.key == "rover/v1/cmd/goal" }.payload)!!.groupValues[1]
        control.observeReply(RoverCommandReply(id, "goal", ok, "test"))
    }

    private fun FakeRover.pings() = pingTimes.size

    @Test fun guidedModeFollowsOnlyAnAcceptedTarget() {
        val bench = Bench().armed()
        bench.goTo()
        bench.run(500)
        assertEquals(1, bench.rover.goals)
        assertEquals("guided mode must wait for the rover to accept", 1, bench.rover.mode)
        bench.accept()
        bench.run(500)
        assertEquals(4, bench.rover.mode)
        assertTrue(bench.status().goalRunning)
        assertFalse(bench.status().canDrive)
        bench.rover.goalState = "arrived"
        bench.run(500)
        assertTrue(bench.status().message, "arrived" in bench.status().message)
        assertTrue("arriving does not end the ping or disarm", bench.rover.armed)
        bench.rover.receive(bench.control.disarm(bench.rover.now))
        bench.run(600)
        assertFalse(bench.rover.armed)
        assertFalse(bench.status().goalRunning)
    }

    @Test fun pingsEverySecondWhileUnlockedWithAppControlOnly() {
        val bench = Bench().apply { run(1_000) }
        assertEquals("locked", 0, bench.rover.pings())
        bench.unlock(); bench.run(10_000)
        assertTrue("disarmed and idle", bench.rover.pings() in 9..11)
        bench.rover.receive(bench.control.arm(bench.rover.now)); bench.run(400)
        bench.control.hold("Forward", 0.2, 0.0); bench.run(5_000)
        assertTrue(bench.rover.pingTimes.zipWithNext().all { (a, b) -> b - a in 1_000..1_100 })
        bench.rover.receive(bench.control.lock(RoverBenchBlock.LEFT_SCREEN, bench.rover.now))
        val sent = bench.rover.pings()
        bench.run(3_000)
        assertEquals(sent, bench.rover.pings())

        val auto = Bench().apply { rover.owner = "auto"; run(200) }
        assertTrue(auto.unlock()); auto.run(3_000)
        assertEquals("the remote may be driving", 0, auto.rover.pings())
    }

    /** Moves the rover north in 0.05 m steps, one per report. */
    private fun Bench.moveNorth(metres: Double) = repeat(Math.round(metres / 0.05).toInt()) {
        rover.lat += 0.05 / 111_320.0
        run(200)
    }

    @Test fun travelledDistanceCountsOnlyTheDriveToTheTargetAndIsKeptAfterwards() {
        val bench = Bench().armed()
        bench.moveNorth(1.0)
        assertEquals(null, bench.status().travelledM)
        bench.goTo(bench.rover.lat + 0.0001); bench.accept(); bench.run(600)
        assertEquals(0.0, bench.status().travelledM!!, 0.0)
        bench.moveNorth(3.0)
        // Driving back adds to it: this is distance driven, not distance from the start.
        bench.rover.lat -= 1.0 / 111_320.0; bench.run(200)
        assertEquals(4.0, bench.status().travelledM!!, 0.11)
        bench.rover.receive(bench.control.disarm(bench.rover.now)); bench.run(600)
        val total = bench.status().travelledM!!
        bench.moveNorth(1.0)
        assertEquals("nothing is added after the target ends", total, bench.status().travelledM!!, 0.0)
        bench.rover.receive(bench.control.arm(bench.rover.now)); bench.run(400)
        bench.rover.receive(bench.control.manualMode(bench.rover.now)); bench.run(400)
        bench.goTo(bench.rover.lat)
        assertEquals("a new target starts again", null, bench.status().travelledM)
    }

    @Test fun gpsNoiseAndPositionsWithoutRtkAddNoDistance() {
        for ((rtk, noise) in listOf(3 to 0.04, 2 to 0.2)) {
            val bench = Bench().armed().apply { rover.rtk = rtk }
            bench.goTo(); bench.accept(); bench.run(600)
            val lat = bench.rover.lat
            repeat(50) { bench.rover.lat = lat + (if (it % 2 == 0) noise else -noise) / 111_320.0; bench.run(200) }
            assertEquals(0.0, bench.status().travelledM!!, 0.0)
        }
        val coarse = Bench().armed().apply { rover.rtk = 1 }
        coarse.goTo(); coarse.accept(); coarse.run(600); coarse.moveNorth(2.0)
        assertEquals("not measured is not zero", null, coarse.status().travelledM)
    }

    private fun Bench.acceptMode(ok: Boolean = true) {
        val id = Regex("\"req_id\":\"([^\"]+)\"")
            .find(rover.log.last { it.key == "rover/v1/cmd/set_mode" }.payload)!!.groupValues[1]
        control.observeReply(RoverCommandReply(id, "set_mode", ok, "test"))
    }

    @Test fun aTargetSentWhileDisarmedWaitsForTheOperatorToArm() {
        for (hidden in listOf(false, true)) {
            val bench = Bench().apply { rover.hidesModeWhileDisarmed = hidden; run(200); unlock() }
            bench.goTo(); bench.accept(); bench.run(100); bench.acceptMode(); bench.run(5_000)
            assertEquals(listOf("goal", "set_mode"), bench.rover.log.map { it.key.substringAfterLast('/') })
            assertTrue(bench.status().targetReady && bench.status().canArm)
            assertFalse("the app never arms by itself", bench.rover.armed)
            bench.rover.receive(bench.control.arm(bench.rover.now)); bench.run(5_000)
            assertTrue(bench.rover.armed && bench.status().goalRunning)
            assertFalse(bench.status().targetReady)
        }
    }

    @Test fun aTargetSetUpWhileDisarmedEndsSafelyWhenAStepFails() {
        fun ready() = Bench().apply { run(200); unlock(); goTo(); accept(); run(500) }
        val refused = Bench().apply { run(200); unlock(); goTo(); accept(ok = false); run(4_000) }
        assertEquals(listOf("rover/v1/cmd/goal"), refused.rover.log.map { it.key })
        assertTrue(refused.status().canArm && !refused.status().targetReady)

        val expired = ready().apply { run(61_000) }
        assertFalse(expired.status().targetReady || expired.status().canArm)
        assertEquals("the rover is told to drop it", 1, expired.rover.count("\"arm\":false"))

        val left = ready()
        left.rover.receive(left.control.lock(RoverBenchBlock.LEFT_SCREEN, left.rover.now))
        assertEquals(1, left.rover.count("\"arm\":false"))

        val armedElsewhere = ready().apply { rover.armed = true; run(500) }
        assertFalse(armedElsewhere.rover.armed || armedElsewhere.status().goalRunning)

        // Rover software that forgets the mode on arming must not leave an armed rover waiting.
        val wrongMode = ready()
        wrongMode.rover.receive(wrongMode.control.arm(wrongMode.rover.now))
        wrongMode.rover.mode = 1; wrongMode.run(4_000)
        assertFalse(wrongMode.rover.armed)
    }

    @Test fun armIsRefusedWhileATargetIsBeingSetUp() {
        val bench = Bench().apply { run(200); unlock(); goTo() }
        assertTrue(bench.control.arm(bench.rover.now).isEmpty())
    }

    private val route = listOf(RoverPoint(19.00001, 75.0), RoverPoint(19.00004, 75.0))

    private fun Bench.missionReady(): Bench {
        rover.missionState = "none"; run(200); assertTrue(unlock())
        rover.receive(control.uploadMission(route, rover.now)); run(400)
        rover.receive(control.setUpMission(rover.now)); run(400)
        assertTrue(status().message, status().targetReady && status().forMission)
        return this
    }

    private fun Bench.missionRunning(): Bench {
        missionReady()
        rover.receive(control.arm(rover.now)); run(600)
        assertEquals("arming alone must not start a mission", "ready", rover.missionState)
        rover.receive(control.startMission(rover.now)); run(400)
        assertEquals("running", rover.missionState)
        return this
    }

    @Test fun missionUploadMatchesTheBuildersFormatInAnyLocale() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            val bench = Bench().apply { rover.missionState = "none"; run(200); unlock() }
            bench.rover.receive(bench.control.uploadMission(route, bench.rover.now))
            val id = bench.rover.missionId
            assertEquals("{\"cmd\":\"mission\",\"token\":\"$token\",\"action\":\"upload\",\"id\":\"$id\",\"speed\":0.35," +
                "\"on_link_loss\":\"stop\",\"rtk_fixed\":true,\"waypoints\":[{\"lat\":19.0000100,\"lon\":75.0000000}," +
                "{\"lat\":19.0000400,\"lon\":75.0000000}],\"req_id\":\"N\"}",
                bench.rover.log.single().payload.replace(Regex("\"req_id\":\"[^\"]+\""), "\"req_id\":\"N\""))
        } finally { Locale.setDefault(previous) }
    }

    @Test fun aMissionTakesSeparateStepsAndPauseOrDisarmStopsIt() {
        val bench = Bench().missionRunning()
        assertFalse(bench.status().canDrive)
        bench.rover.receive(bench.control.pauseMission(bench.rover.now)); bench.run(4_000)
        assertEquals("paused", bench.rover.missionState)
        assertTrue("a confirmed pause keeps the rover armed", bench.rover.armed)
        assertTrue("start would go back to point 1", bench.control.startMission(bench.rover.now).isEmpty())
        bench.rover.receive(bench.control.resumeMission(bench.rover.now)); bench.run(400)
        assertEquals(listOf("upload", "start", "pause", "resume"), bench.rover.actions)
        bench.rover.receive(bench.control.disarm(bench.rover.now)); bench.rover.missionState = "paused"; bench.run(600)
        assertTrue(bench.control.resumeMission(bench.rover.now).isEmpty())
        assertNull("it can be set up again", bench.status().missionSetUpBlock)
    }

    @Test fun anUnconfirmedPauseOrAbortDisarms() {
        for (stop in listOf<RoverBenchControl.(Long) -> List<RoverBenchCommand>>({ pauseMission(it) }, { abortMission(it) })) {
            val bench = Bench().missionRunning()
            bench.rover.answersMissions = false
            bench.rover.receive(bench.control.stop(bench.rover.now)); bench.run(1_500)
            assertTrue(bench.rover.armed)
            bench.run(1_000)
            assertFalse(bench.rover.armed)
        }
    }

    @Test fun onlyAKnownMissionAtTheConfirmedSpeedMayMove() {
        val changes = listOf<FakeRover.() -> Unit>({ missionId = "other" }, { speedSet = 0.6 }, { missionState = null })
        for (change in changes) {
            val bench = Bench().missionReady()
            bench.rover.receive(bench.control.arm(bench.rover.now)); bench.run(600)
            assertNull(bench.status().missionStartBlock)
            bench.rover.change(); bench.run(200)
            assertTrue(bench.control.startMission(bench.rover.now).isEmpty())
        }
        // A mission left on the rover is unknown until it is read back. The unlock already replaced its speed.
        val bench = Bench().apply { rover.missionState = "paused"; rover.missionId = "field-1"; rover.speedSet = 0.6; run(200); unlock(); guided() }
        assertTrue(bench.control.resumeMission(bench.rover.now).isEmpty())
        bench.rover.receive(bench.control.checkMission(bench.rover.now)); bench.run(400)
        assertNull(bench.status().missionResumeBlock)
    }

    /** Guided mode and armed, without a target or a mission. */
    private fun Bench.guided() {
        rover.receive(control.setUpMission(rover.now)); run(400)
        rover.receive(control.arm(rover.now)); run(600)
        assertTrue(status().message, status().forMission && rover.armed)
    }

    private fun withoutHeading() = Bench().apply { rover.headingSource = "none"; rover.missionState = "none"; run(200); unlock() }

    @Test fun targetsAndMissionsWaitForAGpsHeading() {
        val target = withoutHeading()
        target.goTo()
        assertEquals(0, target.rover.goals)
        val bench = withoutHeading()
        bench.rover.receive(bench.control.uploadMission(route, bench.rover.now)); bench.run(400)
        assertTrue("needs guided mode and arm", bench.control.startHeading(bench.rover.now).isEmpty())
        bench.guided()
        assertTrue(bench.control.startMission(bench.rover.now).isEmpty())
        bench.rover.receive(bench.control.startHeading(bench.rover.now))
        assertEquals("{\"cmd\":\"set_heading\",\"token\":\"$token\",\"action\":\"start\",\"req_id\":\"N\"}",
            bench.rover.log.last().payload.replace(Regex("\"req_id\":\"[^\"]+\""), "\"req_id\":\"N\""))
        bench.run(5_000)
        assertTrue("an answered start is left to run", bench.rover.armed && bench.rover.headingState == "running")
        assertTrue(bench.control.startMission(bench.rover.now).isEmpty())
        bench.rover.headingState = "done"; bench.run(400)
        assertTrue("done is not enough without the GPS source", bench.control.startMission(bench.rover.now).isEmpty())
        bench.rover.headingSource = "gps_cog+gyro"; bench.run(600)
        assertFalse("disarmed once the heading is set", bench.rover.armed)
        bench.guided()
        bench.rover.receive(bench.control.startMission(bench.rover.now)); bench.run(400)
        assertEquals("running", bench.rover.missionState)
        assertTrue("not during a mission", bench.control.startHeading(bench.rover.now).isEmpty())
    }

    @Test fun theRoversOwnHeadingReadyDecidesWhenItIsReported() {
        val other = withoutHeading().apply { rover.headingReady = true; run(200) }
        assertNull("set in another way than the drive", other.status().goBlock)
        val lost = withoutHeading().apply { rover.headingSource = "gps_cog+gyro"; rover.headingReady = false; run(200) }
        assertNotNull(lost.status().goBlock)
    }

    @Test fun aCompletedMissionDisarmsButAnOlderCompleteDoesNot() {
        val bench = Bench().missionRunning()
        bench.rover.missionState = "complete"; bench.run(600)
        assertFalse(bench.rover.armed)
        // The rover still reports the last run as complete while the next one is set up.
        bench.guided(); bench.run(1_000)
        assertTrue(bench.rover.armed)
    }

    @Test fun sensorsAndTheRemoteAreNeededBeforeMoving() {
        val noRemote = Bench().apply { rover.remoteOk = false; run(200); unlock() }
        assertTrue(noRemote.control.arm(noRemote.rover.now).isEmpty())
        val driving = Bench().driving().apply { rover.remoteOk = false; run(400) }
        assertEquals(0.0, driving.rover.wheel, 0.0)
        for (change in listOf<FakeRover.() -> Unit>({ imuOk = false }, { gpsOk = false })) {
            val bench = Bench().missionReady()
            bench.rover.receive(bench.control.arm(bench.rover.now)); bench.run(600)
            bench.rover.change(); bench.run(200)
            assertTrue(bench.control.startMission(bench.rover.now).isEmpty())
        }
    }

    @Test fun stopAndDisarmStillWorkAfterALockButNothingElseDoes() {
        val bench = Bench().armed().apply { rover.dropDisarms = 100 }
        bench.rover.receive(bench.control.lock(RoverBenchBlock.OPERATOR_LOCKED, bench.rover.now)); bench.run(4_000)
        assertTrue("the disarm was lost", bench.rover.armed && bench.status().canDisarm && bench.status().canStop)
        assertTrue(bench.control.arm(bench.rover.now).isEmpty() && bench.control.manualMode(bench.rover.now).isEmpty())
        bench.rover.dropDisarms = 0
        bench.rover.receive(bench.control.disarm(bench.rover.now)); bench.run(400)
        assertFalse(bench.rover.armed)
        assertTrue("nothing to disarm", bench.control.disarm(bench.rover.now).isEmpty())
        bench.rover.owner = "r12_only"; bench.rover.armed = true; bench.run(200)
        assertTrue("the remote has control", bench.control.disarm(bench.rover.now).isEmpty())
        bench.rover.receive(bench.control.emergencyStop("", bench.rover.now))
        assertTrue(bench.rover.estop)
        bench.run(400)
        assertTrue("a disarm could clear a latched stop", bench.control.disarm(bench.rover.now).isEmpty())
        bench.control.sessionClosed(bench.rover.now)
        assertTrue(bench.control.emergencyStop("", bench.rover.now).isEmpty())
    }

    @Test fun theHeadingDriveNeedsRtkFixed() {
        val bench = withoutHeading().apply { rover.rtk = 2; guided() }
        assertTrue(bench.control.startHeading(bench.rover.now).isEmpty())
        bench.rover.rtk = 3; bench.run(200)
        assertFalse(bench.control.startHeading(bench.rover.now).isEmpty())
    }

    @Test fun anUnconfirmedHeadingCancelOrStartDisarms() {
        val cancelled = withoutHeading().apply { guided(); rover.receive(control.startHeading(rover.now)); run(400) }
        cancelled.rover.receive(cancelled.control.cancelHeading(cancelled.rover.now)); cancelled.run(4_000)
        assertEquals("failed", cancelled.rover.headingState)
        assertTrue("a confirmed cancel keeps the rover armed", cancelled.rover.armed)

        val ignored = withoutHeading().apply { guided(); rover.receive(control.startHeading(rover.now)); run(400) }
        ignored.rover.answersHeading = false
        ignored.rover.receive(ignored.control.cancelHeading(ignored.rover.now)); ignored.run(2_500)
        assertFalse(ignored.rover.armed)

        val silent = withoutHeading().apply { guided(); rover.answersHeading = false }
        silent.rover.receive(silent.control.startHeading(silent.rover.now)); silent.run(6_000)
        assertEquals("one start, one cancel", 2, silent.rover.log.count { it.key.endsWith("set_heading") })
        assertFalse(silent.rover.armed)
    }

    @Test fun theStartSpeedIsSentAfterEveryUnlockAndTargetsWaitForIt() {
        val silent = Bench().apply { rover.acceptsSpeed = null; rover.missionState = "none"; run(200); unlock() }
        assertEquals("{\"cmd\":\"set_speed\",\"token\":\"$token\",\"speed\":0.35,\"req_id\":\"N\"}",
            silent.rover.speeds.single().payload.replace(Regex("\"req_id\":\"[^\"]+\""), "\"req_id\":\"N\""))
        silent.goTo(); silent.run(4_000); silent.goTo()
        assertTrue(silent.control.uploadMission(route, silent.rover.now).isEmpty())
        assertEquals(0, silent.rover.goals)
        assertEquals("not repeated by itself", 1, silent.rover.speeds.size)
        assertNull(silent.status().autoSpeedMps)
        silent.rover.acceptsSpeed = true
        silent.rover.receive(silent.control.setSpeed(0.35, silent.rover.now)); silent.run(100); silent.goTo()
        assertEquals(1, silent.rover.goals)
        silent.rover.receive(silent.control.lock(RoverBenchBlock.OPERATOR_LOCKED, silent.rover.now)); silent.run(600)
        assertTrue(silent.unlock())
        assertEquals(3, silent.rover.speeds.size)

        val auto = Bench().apply { rover.owner = "auto"; run(200); unlock(); run(500) }
        assertTrue("not without app control", auto.rover.speeds.isEmpty())
    }

    @Test fun theOperatorsSpeedIsUsedOnceTheRoverAcceptsIt() {
        val bench = Bench().missionRunning()
        bench.rover.receive(bench.control.setSpeed(1.2, bench.rover.now)); bench.run(400)
        assertEquals("changed while driving", 1.2, bench.rover.speedSet!!, 0.0)
        assertEquals("running", bench.rover.missionState)
        assertEquals(1.2, bench.status().autoSpeedMps!!, 0.0)
        bench.rover.acceptsSpeed = false
        bench.rover.receive(bench.control.setSpeed(0.5, bench.rover.now)); bench.run(200)
        assertEquals("a refusal keeps the old speed", 1.2, bench.status().autoSpeedMps!!, 0.0)
        val sent = bench.rover.speeds.size
        listOf(0.09, 1.21, Double.NaN).forEach { assertTrue(bench.control.setSpeed(it, bench.rover.now).isEmpty()) }
        assertEquals(sent, bench.rover.speeds.size)

        val target = Bench().armed()
        target.rover.receive(target.control.setSpeed(0.8, target.rover.now))
        target.goTo()
        assertEquals("not while a change is unanswered", 0, target.rover.goals)
        target.run(100); target.goTo()
        assertTrue("\"speed\":0.80" in target.rover.log.last().payload)
        assertTrue("manual keeps its own limit", BENCH_MAX_SPEED_MPS == 0.35)
    }

    @Test fun uploadIsRefusedForABadRouteOrState() {
        fun ready(change: FakeRover.() -> Unit = {}) = Bench().apply { rover.missionState = "none"; rover.change(); run(200); unlock() }
        val far = RoverPoint(19.001, 75.0)
        val bad = listOf(emptyList(), listOf(far), listOf(route[0], RoverPoint(19.02, 75.0)), List(501) { route[0] },
            listOf(RoverPoint(Double.NaN, 75.0)))
        bad.forEach { points -> ready().run { assertTrue(control.uploadMission(points, rover.now).isEmpty()) } }
        val states = listOf<FakeRover.() -> Unit>({ missionState = null }, { missionState = "running" }, { armed = true },
            { goalState = "active" }, { lat = 0.0; lon = 0.0 })
        states.forEach { ready(it).run { assertTrue(control.uploadMission(route, rover.now).isEmpty()) } }
        ready().run { assertFalse(control.uploadMission(route, rover.now).isEmpty()) }
    }

    @Test fun aMissionThatStartsOnArmingIsDisarmed() {
        val bench = Bench().missionReady()
        bench.rover.receive(bench.control.arm(bench.rover.now))
        bench.rover.missionState = "running"; bench.run(1_000)
        assertFalse(bench.rover.armed)
    }

    @Test fun aLockedAppSendsNoMissionCommand() {
        val control = RoverBenchControl("test")
        assertTrue((control.uploadMission(route, 0) + control.checkMission(0) + control.setUpMission(0) + control.startMission(0) +
            control.startHeading(0) + control.cancelHeading(0) +
            control.resumeMission(0) + control.pauseMission(0) + control.abortMission(0)).isEmpty())
    }

    @Test fun anUnauthorizedReplyWithoutAnIdIsShownButChangesNothing() {
        val bench = Bench().armed()
        bench.control.observeReply(RoverCommandReply("", "request", false, "unauthorized"))
        assertTrue("token" in bench.status().refusal!!)
        assertTrue(bench.status().canDrive)
    }

    private fun stopped(change: FakeRover.() -> Unit = {}) =
        Bench().apply { rover.estop = true; rover.mode = 255; rover.change(); run(200) }

    @Test fun clearingAnEmergencyStopIsSentOnceAndLeavesTheAppLocked() {
        for (owner in listOf("app_only", "auto")) {
            val bench = stopped { this.owner = owner }
            assertNull(bench.status().clearBlock)
            bench.rover.receive(bench.control.clearStop(token, bench.rover.now))
            assertEquals("{\"cmd\":\"estop\",\"token\":\"$token\",\"estop\":false,\"req_id\":\"test-1\"}",
                bench.rover.log.single().payload)
            assertTrue("must share the E-stop queue to keep the order", bench.rover.log.single().urgent)
            bench.run(4_000)
            assertEquals(1, bench.rover.clears)
            assertFalse(bench.rover.estop || bench.rover.armed || bench.status().unlocked)
            assertTrue(bench.status().message, "cleared" in bench.status().message)
        }
    }

    @Test fun clearIsRefusedUnlessTheRoverIsStoppedDisarmedAndNotTheRemotes() {
        val changes = listOf<FakeRover.() -> Unit>({ estop = false; mode = 0 }, { owner = "r12_only" }, { owner = null },
            { esp32Ok = false }, { armed = true })
        changes.forEach { change ->
            val bench = stopped(change)
            assertNotNull(bench.status().clearBlock)
            assertTrue(bench.control.clearStop(token, bench.rover.now).isEmpty())
        }
        val stale = stopped().apply { rover.now += 2_001 }
        assertTrue(stale.control.clearStop(token, stale.rover.now).isEmpty())
        assertTrue(stopped().run { control.clearStop("", rover.now).isEmpty() })
        assertTrue("no report", RoverBenchControl("test").clearStop(token, 0).isEmpty())
    }

    @Test fun aFailedClearIsNotRepeatedAndAnEmergencyStopWins() {
        val refused = stopped { acceptsClear = false }
        refused.rover.receive(refused.control.clearStop(token, refused.rover.now))
        assertTrue("one at a time", refused.control.clearStop(token, refused.rover.now).isEmpty())
        refused.run(10_000)
        assertEquals(1, refused.rover.clears)
        assertTrue(refused.status().message, "not cleared" in refused.status().message)

        val again = stopped()
        again.rover.receive(again.control.clearStop(token, again.rover.now))
        again.rover.receive(again.control.emergencyStop(token, again.rover.now))
        assertTrue("wait for the stop first", again.control.clearStop(token, again.rover.now).isEmpty())
        again.run(4_000)
        assertTrue(again.rover.estop)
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

    @Test fun targetIsRefusedWhenFarArmedElsewhereOrWithoutAPosition() {
        val elsewhere = Bench().apply { rover.armed = true; rover.mode = 1; run(200); unlock() }
        elsewhere.goTo()
        val far = Bench().armed()
        far.goTo(latitude = 19.001)
        val noFix = Bench().apply { rover.lat = 0.0; rover.lon = 0.0 }.armed()
        noFix.goTo()
        listOf(elsewhere, far, noFix).forEach { assertEquals(0, it.rover.goals) }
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
        val stale = Bench().apply { run(200); rover.now += 2_001 }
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
            fun sent(index: Int) = bench.rover.log[index].payload.replace(Regex("test-[0-9]+"), "test-N")
            assertEquals("{\"cmd\":\"arm\",\"token\":\"$token\",\"arm\":true,\"req_id\":\"test-N\"}", sent(0))
            assertEquals("{\"cmd\":\"set_mode\",\"token\":\"$token\",\"mode\":1,\"req_id\":\"test-N\"}", sent(1))
            assertEquals("{\"cmd\":\"manual\",\"token\":\"$token\",\"vx\":0.200,\"vy\":0.000,\"omega\":0.000,\"req_id\":\"test-N\"}",
                sent(2))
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
        assertEquals("motion ends after 1 second", 0.0, bench.rover.wheel, 0.0)
        bench.run(1_000, reports = false)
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
        assertFalse(map(base.copy(faults = listOf("ESP32_DISCONNECTED"))).esp32Ok)
        assertTrue(map(base.copy(mode = 255)).estop)
        assertTrue(map(base.copy(faults = listOf("ESTOP_ACTIVE"))).estop)
        assertEquals("control_owner", RoverZenohTelemetryParser.CONTROL_OWNER_FIELD)
    }
}
