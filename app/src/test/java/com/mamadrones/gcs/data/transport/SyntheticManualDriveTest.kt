package com.mamadrones.gcs.data.transport

import com.mamadrones.gcs.core.security.DriveSafetyGate
import java.io.File
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test

/** Offline manual-drive rules against an in-memory fake. No network, rover or production sender. */
class SyntheticManualDriveTest {
    private val token = "fixture-token-not-a-rover-secret"

    private inner class Bench(policy: RoverPolicy = RoverPolicy.REPORTED) {
        val sender = ManualDriveSender(token)
        val rover = FakeManualRover(token, policy)
        var now = 0L

        /** Runs both sides in 50 ms steps; [reports] false models lost telemetry. */
        fun run(durationMs: Long, reports: Boolean = true) {
            val end = now + durationMs
            while (now < end) {
                now += 50
                rover.advanceTo(now)
                if (reports) sender.observe(rover.report())
                rover.manual(sender.tick(now))
            }
        }

        fun drive() {
            sender.hold(0.2)
            run(500)
            assertEquals(0.2, rover.wheelVx, 0.0)
        }
    }

    @Test fun payloadMatchesReportedFormatInAnyLocale() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            val sender = ManualDriveSender(token)
            sender.observe(DriveReport(0))
            sender.hold(0.2, -0.1)
            assertEquals("{\"token\":\"$token\",\"vx\":0.200,\"vy\":0.000,\"omega\":-0.100,\"req_id\":\"m-1\"}",
                sender.tick(0))
            assertEquals("rover/v1/cmd/manual", MANUAL_KEY)
        } finally { Locale.setDefault(previous) }
    }

    @Test fun everyMissingConditionPreventsTheFirstCommand() {
        val ready = DriveReport(0)
        val cases = mapOf(
            null to DriveBlock.NO_REPORT,
            ready.copy(receivedAtMs = -1_001) to DriveBlock.STALE_REPORT,
            ready.copy(receivedAtMs = 1) to DriveBlock.STALE_REPORT,
            ready.copy(mode = 0) to DriveBlock.NOT_MANUAL,
            ready.copy(mode = 2) to DriveBlock.NOT_MANUAL,
            ready.copy(armed = false) to DriveBlock.NOT_ARMED,
            ready.copy(estop = true) to DriveBlock.ESTOP,
            ready.copy(esp32Ok = false) to DriveBlock.ESP32_LOST,
            ready.copy(controlOwner = "r12_only") to DriveBlock.NOT_OWNER,
            ready.copy(controlOwner = "auto") to DriveBlock.NOT_OWNER,
            // Current app telemetry cannot report the owner, so today this always blocks.
            ready.copy(controlOwner = null) to DriveBlock.NOT_OWNER,
        )
        cases.forEach { (report, expected) ->
            val sender = ManualDriveSender(token)
            report?.let(sender::observe)
            sender.hold(0.2)
            assertNull("$report", sender.tick(0))
            assertEquals("$report", expected, sender.lastBlock)
        }
    }

    @Test fun nothingIsSentUntilTheControlIsHeld() {
        val bench = Bench()
        bench.run(1_000)
        assertNull(bench.sender.release())
        assertEquals(0, bench.rover.received)
    }

    @Test fun heldControlStreamsAtTenHertz() {
        val bench = Bench()
        bench.sender.hold(0.2)
        bench.run(1_000)
        assertEquals(10, bench.rover.received)
    }

    @Test fun releaseSendsOneZeroThenSilence() {
        val bench = Bench()
        bench.drive()
        val before = bench.rover.received
        bench.rover.manual(bench.sender.release())
        assertEquals(0.0, bench.rover.wheelVx, 0.0)
        bench.run(1_000)
        assertEquals(before + 1, bench.rover.received)
    }

    @Test fun vanishedPhoneReliesOnRoverWatchdog() {
        val bench = Bench()
        val sent = bench.sender.run { observe(DriveReport(0)); hold(0.2); tick(0) }
        bench.rover.manual(sent)
        bench.rover.advanceTo(399)
        assertEquals(0.2, bench.rover.wheelVx, 0.0)
        bench.rover.advanceTo(400)
        assertEquals(0.0, bench.rover.wheelVx, 0.0)
    }

    @Test fun lostTelemetryStopsAndDoesNotResumeWhileStillHeld() {
        val bench = Bench()
        bench.drive()
        bench.run(1_100, reports = false)
        assertEquals(DriveBlock.STALE_REPORT, bench.sender.lastBlock)
        assertEquals(0.0, bench.rover.wheelVx, 0.0)
        assertNoResumeUntilReleased(bench)
    }

    @Test fun r12TakeoverStopsAppCommandsAndReturnOfOwnershipDoesNotResume() {
        val bench = Bench()
        bench.drive()
        bench.rover.r12Takeover()
        assertEquals(0.0, bench.rover.wheelVx, 0.0)
        val before = bench.rover.received
        bench.run(500)
        assertEquals(DriveBlock.NOT_OWNER, bench.sender.lastBlock)
        assertEquals("no command after takeover is seen", before, bench.rover.received)
        assertTrue(bench.rover.setSource(token, "app_only"))
        assertNoResumeUntilReleased(bench)
    }

    @Test fun estopStopsAndClearingItDoesNotResume() {
        val bench = Bench()
        bench.drive()
        bench.rover.pressEstop()
        assertEquals(0.0, bench.rover.wheelVx, 0.0)
        bench.run(500)
        assertEquals(DriveBlock.ESTOP, bench.sender.lastBlock)
        bench.rover.clearEstop()
        assertNoResumeUntilReleased(bench)
    }

    @Test fun backgroundingStopsAndDoesNotResume() {
        val bench = Bench()
        bench.drive()
        bench.rover.manual(bench.sender.background())
        assertEquals(0.0, bench.rover.wheelVx, 0.0)
        assertNoResumeUntilReleased(bench)
    }

    @Test fun stalledAppSendsZeroInsteadOfABurst() {
        val bench = Bench()
        bench.drive()
        val before = bench.rover.received
        bench.now += 350
        bench.run(50)
        assertEquals(DriveBlock.APP_STALLED, bench.sender.lastBlock)
        assertEquals(before + 1, bench.rover.received)
        assertEquals(0.0, bench.rover.wheelVx, 0.0)
        assertNoResumeUntilReleased(bench)
    }

    @Test fun invalidOrExcessiveInputIsRefusedNotClamped() {
        val inputs = listOf(Double.NaN to 0.0, Double.POSITIVE_INFINITY to 0.0, 0.351 to 0.0,
            -0.351 to 0.0, 0.0 to Double.NaN, 0.0 to 0.501)
        inputs.forEach { (vx, omega) ->
            val sender = ManualDriveSender(token)
            sender.observe(DriveReport(0))
            sender.hold(vx, omega)
            assertNull("$vx $omega", sender.tick(0))
            assertEquals(DriveBlock.INVALID_INPUT, sender.lastBlock)
        }
        val bench = Bench()
        bench.drive()
        bench.sender.hold(5.0)
        bench.run(50)
        assertEquals(0.0, bench.rover.wheelVx, 0.0)
        bench.sender.hold(0.2)
        assertNoResumeUntilReleased(bench)
    }

    @Test fun wrongTokenAndR12OnlyAreSilentlyIgnored() {
        val rover = FakeManualRover(token, RoverPolicy.REPORTED)
        fun command(value: String) = ManualDriveSender(value).run { observe(DriveReport(0)); hold(0.2); tick(0) }
        rover.manual(command("wrong"))
        assertEquals(0.0, rover.wheelVx, 0.0)
        rover.r12Takeover()
        rover.manual(command(token))
        assertEquals(0.0, rover.wheelVx, 0.0)
        assertEquals(2, rover.received)
    }

    /** Records the open rover gap: the app can miss a brief unplug, so only the rover can fix this. */
    @Test fun briefUsbReplugResumesMotionUnlessTheRoverLatches() {
        for ((policy, expected) in listOf(RoverPolicy.REPORTED to 0.2, RoverPolicy.REQUESTED to 0.0)) {
            val bench = Bench(policy)
            bench.drive()
            bench.rover.unplugUsb()
            assertEquals(0.0, bench.rover.wheelVx, 0.0)
            bench.rover.replugUsb()
            bench.run(200)
            assertEquals("$policy", expected, bench.rover.wheelVx, 0.0)
        }
    }

    @Test fun usbLossSeenInTelemetryStopsAppAndDoesNotResume() {
        val bench = Bench()
        bench.drive()
        bench.rover.unplugUsb()
        bench.run(500)
        assertEquals(DriveBlock.ESP32_LOST, bench.sender.lastBlock)
        bench.rover.replugUsb()
        assertNoResumeUntilReleased(bench)
    }

    /** Records the reported gap: r12_only does not yet block set_source. */
    @Test fun setSourceCanRemoveR12OwnershipUnlessTheRoverBlocksIt() {
        for ((policy, expected) in listOf(RoverPolicy.REPORTED to "app_only", RoverPolicy.REQUESTED to "r12_only")) {
            val rover = FakeManualRover(token, policy)
            rover.r12Takeover()
            rover.setSource(token, "app_only")
            assertEquals(expected, rover.owner)
        }
    }

    @Test fun onlyBenchControlAndCalibrationHoldACommandKeyAndFieldDrivingStaysLocked() {
        val main = File("src/main/java")
        assertTrue("run from the app module", main.isDirectory)
        val hits = main.walkTopDown().filter { it.extension == "kt" }.filter { file ->
            val text = file.readText()
            "rover/v1/cmd" in text || "declarePublisher" in text || "ManualDriveSender" in text
        }.map { it.name }.sorted().toList()
        assertEquals(listOf("RoverBenchControl.kt", "RoverCalibration.kt"), hits)
        // Calibration may hold one key only, which cannot move, arm or change the mode of the rover.
        val calibration = main.walkTopDown().first { it.name == "RoverCalibration.kt" }.readText()
        assertEquals(listOf("rover/v1/cmd/calibrate"),
            Regex("rover/v1/[A-Za-z_/$]+").findAll(calibration).map { it.value }.toList())
        val senders = main.walkTopDown().filter { it.extension == "kt" && ".put(KeyExpr" in it.readText() }
            .map { it.name }.toList()
        assertEquals(listOf("RoverZenohTelemetryScreen.kt"), senders)
        // The owner approved one request only: app_only, on a tap, from auto, while disarmed.
        val setsSource = main.walkTopDown().filter { it.extension == "kt" }
            .flatMap { file -> file.readLines().filter { "set_source" in it }.map { file.name to it.trim() } }.toList()
        assertEquals(listOf("RoverBenchControl.kt" to
            "return listOf(command(held, \"set_source\", \"\\\"source\\\":\\\"app_only\\\"\"))"), setsSource)
        assertEquals(12, DriveSafetyGate.assess().blockers.size)
        assertFalse(DriveSafetyGate.assess().mayAcceptDriveIntent)
    }

    private fun assertNoResumeUntilReleased(bench: Bench) {
        val before = bench.rover.received
        bench.run(1_000)
        assertEquals("held control must not resume", before, bench.rover.received)
        assertEquals(0.0, bench.rover.wheelVx, 0.0)
        assertNull(bench.sender.release())
        bench.sender.hold(0.2)
        bench.run(200)
        assertEquals("release and press again resumes", 0.2, bench.rover.wheelVx, 0.0)
    }
}
