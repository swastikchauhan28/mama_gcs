package com.mamadrones.gcs

import android.app.NotificationManager
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mamadrones.gcs.data.transport.RoverCalibrationPhase
import com.mamadrones.gcs.data.transport.RoverCalibrationReport
import com.mamadrones.gcs.data.transport.RoverZenohTelemetryParser
import com.mamadrones.gcs.data.transport.RoverCommandReply
import com.mamadrones.gcs.data.transport.RoverCommandReplyParser
import com.mamadrones.gcs.data.transport.RoverHeadingDrive
import com.mamadrones.gcs.data.transport.RoverMissionPlan
import com.mamadrones.gcs.data.transport.RoverMissionReport
import com.mamadrones.gcs.data.transport.RoverProgress
import com.mamadrones.gcs.data.transport.roverReasonList
import com.mamadrones.gcs.data.transport.roverSpeedText
import com.mamadrones.gcs.data.transport.RoverTlsSelection
import com.mamadrones.gcs.data.transport.RoverReceiveLinkGate
import com.mamadrones.gcs.presentation.screens.RoverZenohTelemetryScreen
import com.mamadrones.gcs.presentation.screens.RoverZenohStatusChip
import com.mamadrones.gcs.presentation.screens.RoverZenohUiState
import com.mamadrones.gcs.presentation.screens.RoverZenohTelemetryViewModel
import com.mamadrones.gcs.presentation.screens.ControlScreen
import com.mamadrones.gcs.presentation.screens.MapWorkspace
import com.mamadrones.gcs.presentation.theme.MamaGcsTheme
import com.mamadrones.gcs.domain.model.VehicleState
import io.zenoh.Config
import io.zenoh.Zenoh
import io.zenoh.keyexpr.KeyExpr
import java.io.File
import java.util.UUID
import java.nio.charset.StandardCharsets
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoverZenohTelemetryTest {
    @get:Rule val compose = createAndroidComposeRule<FixtureTestActivity>()
    private fun newModel() = RoverZenohTelemetryViewModel(compose.activity.applicationContext)
    private val fixtureAccount = "fixture_gcs"
    private val fixturePassword = "fixture_password"
    private val sample = """{"ts":1797591655.585,"mode":0,"armed":false,"estop":false,"mode_source":"init","faults":["SBUS_UNAVAILABLE"],"gps":{"lat":0.0,"lon":0.0,"rtk":0},"vel_mps":0.0,"components":{"overall":"FAULT","imu":"DISCONNECTED","gps":"DISCONNECTED","sbus":"DISCONNECTED","esp32":"DISCONNECTED","depth_cam":"DISCONNECTED","ekf":"DISCONNECTED"}}"""

    @Test fun publicConnectRequiresSelectedTlsMaterial() {
        val model = newModel()
        model.setHost("127.0.0.1")
        assertFalse(model.connect(fixtureAccount, fixturePassword, RoverTlsSelection(),
            compose.activity.contentResolver))
        assertFalse(model.state.value.opening)
        assertFalse(model.state.value.sessionOpen)
        assertEquals("Select rover CA, client certificate and key before connecting.", model.state.value.message)
    }

    @Test fun receiveOnlyFormIsAvailableButCannotConnectWithoutTlsFiles() {
        val model = newModel()
        compose.setContent { MamaGcsTheme { RoverZenohTelemetryScreen(model) } }
        compose.onNodeWithTag("rover-zenoh-host").assertIsEnabled()
        compose.onNodeWithTag("rover-zenoh-account").assertIsEnabled()
        compose.onNodeWithTag("rover-zenoh-password").assertIsEnabled()
        compose.onNodeWithTag("rover-zenoh-connect").assertIsNotEnabled()
        compose.onNodeWithText("This screen sends no commands.", substring = true).assertExists()
    }

    @Test fun pinnedSdkRejectsDirectPrivateTrustAndAcceptsPrivateUnixProfile() {
        assertTrue("Direct TLS still cannot enforce private-roots-only trust in pinned SDK",
            runCatching { Config.fromJson("""{"mode":"client","connect":{"endpoints":["tls/127.0.0.1:7447"]},
                "listen":{"endpoints":[]},"transport":{"link":{"tls":{"use_public_pki":false}}}}""")
                .getOrThrow() }.isFailure)
        assertTrue("Pinned SDK must accept the app-private Unix profile",
            runCatching { Config.fromJson("""{"mode":"client","listen":{"endpoints":[]},
                "connect":{"endpoints":["unixsock-stream//data/user/0/com.mamadrones.gcs/cache/zen-test.sock"]},
                "scouting":{"multicast":{"enabled":false},"gossip":{"enabled":false}},
                "transport":{"link":{"protocols":["unixsock-stream"]}}}""").getOrThrow() }.isSuccess)
    }

    @Test fun driveShowsUnverifiedReceiveStatusWithoutUnlockingCommands() {
        val status = mutableStateOf(RoverZenohUiState())
        val opened = mutableStateOf(false)
        compose.setContent { MamaGcsTheme {
            ControlScreen(VehicleState(), zenohState = status.value,
                onZenohDetails = { opened.value = true })
        } }
        compose.onNodeWithText("Rover not connected").assertExists()
        compose.runOnIdle { status.value = RoverZenohUiState(
            sessionOpen = true, receivedAtMs = android.os.SystemClock.elapsedRealtime(),
            report = RoverZenohTelemetryParser.parse(sample.toByteArray(StandardCharsets.UTF_8))) }
        compose.onNodeWithText("Rover data live").assertExists()
        compose.onNodeWithTag("zenoh-observation").assertExists()
        compose.onNodeWithTag("drive-zenoh-status").performClick()
        compose.runOnIdle { assertTrue(opened.value) }
        compose.onNodeWithText("Forward").performScrollTo().assertIsNotEnabled()
    }

    @Test fun mapStatusShowsReportedPointThenClearsOnStaleOrDisconnect() {
        val status = mutableStateOf(RoverZenohUiState())
        val located = sample.replace("\"lat\":0.0,\"lon\":0.0,\"rtk\":0",
            "\"lat\":18.5204,\"lon\":73.8567,\"rtk\":2")
            .replace("\"gps\":\"DISCONNECTED\"", "\"gps\":\"RTK_FLOAT\"")
        val report = RoverZenohTelemetryParser.parse(located.toByteArray(StandardCharsets.UTF_8))!!
        compose.setContent { MamaGcsTheme {
            MapWorkspace(VehicleState(), Modifier.fillMaxSize(), mapStyleUrl = null,
                zenohState = status.value)
        } }
        compose.runOnIdle { status.value = RoverZenohUiState(sessionOpen = true,
            report = report, receivedAtMs = android.os.SystemClock.elapsedRealtime()) }
        compose.onNodeWithTag("operation-position-status")
            .assertTextContains("Reported 18.5204000, 73.8567000 · GPS source age unverified")
        compose.runOnIdle { status.value = status.value.copy(
            receivedAtMs = android.os.SystemClock.elapsedRealtime() - 2_501) }
        compose.onNodeWithTag("operation-position-status")
            .assertTextContains("Reported position unavailable")
        compose.runOnIdle { status.value = status.value.copy(sessionOpen = false) }
        compose.onNodeWithTag("operation-position-status")
            .assertTextContains("Reported position unavailable")
    }

    @Test fun parsesBuilderShapeAndRejectsUnsafeVariants() {
        val parsed = RoverZenohTelemetryParser.parse(sample.toByteArray(StandardCharsets.UTF_8))
        assertNotNull(parsed)
        assertEquals("init", parsed!!.modeSource)
        assertEquals("FAULT", parsed.components!!.values["overall"])
        assertNull(RoverZenohTelemetryParser.parse(sample.replace("\"overall\":\"FAULT\"", "\"overall\":\"UNKNOWN\"").toByteArray()))
        assertEquals("gcs_estop", RoverZenohTelemetryParser.parse(
            sample.replace("\"mode_source\":\"init\"", "\"mode_source\":\"gcs_estop\"").toByteArray())!!.modeSource)
        assertNull(RoverZenohTelemetryParser.parse(sample.replace("\"mode_source\":\"init\"", "\"mode_source\":\"not a word\"").toByteArray()))
        assertNull(RoverZenohTelemetryParser.parse(byteArrayOf(0xC3.toByte(), 0x28)))
        assertNull(RoverZenohTelemetryParser.parse(ByteArray(4097) { 'x'.code.toByte() }))
        val withoutHealth = sample.substringBefore("\"components\":") + "\"components\":{}}"
        assertNull(RoverZenohTelemetryParser.parse(withoutHealth.toByteArray())!!.components)
    }

    /** The builder's own examples from 2026-12-26, blocked by a lost RTK fix in the second form. */
    private val missionSample = """{"seq":46,"ts":1798267373.844,"mode":4,"armed":true,"estop":false,"mode_source":"zenoh_remote","mode_reason":"armed","control_owner":"app_only","last_req_id":"r4","app_ok":true,"faults":["DEPTH_UNHEALTHY"],"gps":{"lat":12.0,"lon":77.0000098,"rtk":3},"vel_mps":0.0,"heading_deg":90.0,"heading_source":"gps_cog+gyro","heading_drive":{"state":"idle","reason":"","dist_m":0.0,"target_m":2.0},"speed_set_mps":0.35,"gps_speed_mps":null,"imu_heading_deg":90.0,"target_bearing_deg":90.0,"heading_err_deg":0.0,"dist_m":1.971,"goal_state":"none","blocked_by":[],"mission":{"id":"field-1","state":"running","reason":"","wp":1,"total":2,"reached":0,"dist_to_wp_m":1.97,"dist_left_m":7.0,"off_path_m":0.0,"on_link_loss":"stop"},"calibration":{"sensor":"compass","state":"idle","accuracy":null},"components":{"overall":"DEGRADED","imu":"OK","gps":"RTK_FIXED","sbus":"OK","esp32":"OK","depth_cam":"DISCONNECTED","ekf":"DISCONNECTED"}}"""

    @Test fun missionTelemetryFromTheBuilderIsRead() {
        fun parse(json: String) = RoverZenohTelemetryParser.parse(json.toByteArray())
        assertEquals(RoverProgress("none", 1.971, emptyList(),
            RoverMissionReport("field-1", "running", null, 1, 2, 1.97, 7.0), 0.35, null, "gps_cog+gyro",
            RoverHeadingDrive("idle", null, 0.0)), parse(missionSample)!!.progress)
        val blocked = parse(missionSample.replace("\"blocked_by\":[]", "\"blocked_by\":[\"rtk_below_minimum\",\"no_goal\",\"new reason\"]")
            .replace("\"dist_m\":1.971", "\"dist_m\":null").replace("\"DEPTH_UNHEALTHY\"", "\"ESP32_DISCONNECTED\""))!!
        assertEquals(listOf("rtk_below_minimum", "new reason"), blocked.progress!!.blockedBy)
        assertNull(blocked.progress!!.distanceM)
        val failed = parse(missionSample.replace("\"state\":\"idle\",\"reason\":\"\",\"dist_m\":0.0", "\"state\":\"failed\",\"reason\":\"rtk_not_fixed, new_word\",\"dist_m\":0.5"))!!
        assertEquals(RoverHeadingDrive("failed", "rtk_not_fixed, new_word", 0.5), failed.progress!!.headingDrive)
        assertEquals("GPS is not RTK fixed, new word", roverReasonList(failed.progress!!.headingDrive!!.reason!!))
        assertTrue(parse(missionSample)!!.progress!!.headingUsable)
        assertFalse(parse(missionSample.replace("\"heading_source\"", "\"heading_ready\":false,\"heading_source\""))!!.progress!!.headingUsable)
        assertEquals("a missing speed is not zero", "--", roverSpeedText(blocked.progress))
        assertEquals("0.42 m/s", roverSpeedText(parse(missionSample.replace("\"gps_speed_mps\":null", "\"gps_speed_mps\":0.42"))!!.progress))
        assertEquals(listOf("ESP32_DISCONNECTED"), blocked.base.faults)
    }

    @Test fun progressFieldsAreOptionalAndNeverHideTelemetry() {
        fun parse(extra: String) = RoverZenohTelemetryParser.parse(sample.replaceFirst("{", "{$extra,").toByteArray())
        assertNull(RoverZenohTelemetryParser.parse(sample.toByteArray())!!.progress)
        assertEquals("an unreadable reason must not look like no reason", 1,
            parse(""""blocked_by":[{"a":1}]""")!!.progress!!.blockedBy.size)
        for (bad in listOf(""""goal_state":7""", """"dist_m":-1""", """"dist_m":"far"""", """"mission":null""", """"mission":[1]"""))
            assertEquals(bad, RoverProgress(), parse(bad)!!.progress)
        assertEquals(RoverMissionReport(), parse(""""mission":{"id":7,"state":null,"wp":1.5}""")!!.progress!!.mission)
    }

    @Test fun missionRepliesFromTheBuilderAreRead() {
        fun parse(json: String) = RoverCommandReplyParser.parse(json.toByteArray())
        val stored = parse("""{"ack":"mission","action":"upload","ok":true,"msg":"Mission stored: 2 waypoints","mission":{"id":"field-1","state":"ready","reason":"","wp":1,"total":2,"reached":0,"dist_to_wp_m":null},"req_id":"r1"}""")!!
        assertEquals(RoverCommandReply("r1", "mission", true, "Mission stored: 2 waypoints"), stored)
        val points = (1..500).joinToString(",") { """{"lat":12.0000449,"lon":77.0000276}""" }
        val plan = parse("""{"ack":"mission","action":"get","ok":true,"msg":"","plan":{"id":"field-1","waypoints":[$points],"speed":0.35,"rtk_fixed":true,"on_link_loss":"stop"},"req_id":"r6"}""")!!
        assertEquals(RoverMissionPlan("field-1", 500, 0.35), plan.plan)
        assertEquals("", parse("""{"ok":false,"error":"unauthorized"}""")!!.requestId)
        assertEquals(0.5, parse("""{"ack":"set_speed","ok":true,"msg":"Speed set to 0.50 m/s","speed":0.5,"req_id":"r1"}""")!!.speedMps!!, 0.0)
        assertNull("other replies need a command and an ID", parse("""{"ok":false,"error":"busy"}"""))
    }

    @Test fun calibrationReportIsOptionalAndNeverHidesTelemetry() {
        fun parse(extra: String) = RoverZenohTelemetryParser.parse(sample.replaceFirst("{", "{$extra,").toByteArray())
        val running = parse(""""calibration":{"sensor":"compass","state":"running","accuracy":2},"imu_heading_deg":329.57""")!!
        assertEquals(RoverCalibrationReport(RoverCalibrationPhase.RUNNING, 2), running.calibration)
        assertEquals(329.57, running.headingDeg!!, 0.0)
        assertNull(RoverZenohTelemetryParser.parse(sample.toByteArray())!!.calibration)
        assertNull(parse(""""calibration":{"sensor":"compass","state":"running","accuracy":7}""")!!.calibration!!.accuracy)
        assertEquals(91.0, parse(""""heading_deg":91.0,"imu_heading_deg":12.0""")!!.headingDeg!!, 0.0)
        assertNull("no heading yet", parse(""""heading_deg":null,"imu_heading_deg":12.0""")!!.headingDeg)
        val full = parse(""""calibration":{"sensor":"compass","state":"running","accuracy":2,"accel_accuracy":3,"accel":[0,0.1,9.8]}""")!!.calibration!!
        assertEquals(3, full.accelAccuracy)
        assertEquals(listOf(0.0, 0.1, 9.8), full.accel)
        assertNull(parse(""""calibration":{"sensor":"compass","state":"running","accuracy":2,"accel":[0,"x",9.8]}""")!!.calibration!!.accel)
        for (bad in listOf(""""calibration":true""", """"calibration":{"sensor":"gyro","state":"idle"}""",
            """"calibration":{"sensor":"compass","state":"done"}""", """"imu_heading_deg":null""", """"imu_heading_deg":400""")) {
            val report = parse(bad)
            assertNotNull(bad, report)
            assertNull(bad, report!!.calibration)
            assertNull(bad, report.headingDeg)
        }
    }

    @Test fun missingCredentialsNeverOpenReceiveSession() {
        val model = newModel()
        model.setHost("127.0.0.1")
        assertFalse(model.connectWithMaterial("", "", { SyntheticTlsFixture.client() }, port = 7488))
        assertFalse(model.state.value.opening)
        assertFalse(model.state.value.sessionOpen)
        assertNull(model.state.value.report)
        assertTrue(model.state.value.message.contains("account and password"))
        assertFalse(model.connectWithMaterial("x".repeat(129), "fixture_password", { SyntheticTlsFixture.client() }, port = 7488))
        assertFalse(model.state.value.opening)
        assertEquals(0L, model.state.value.accepted)
    }

    @Test fun missingTlsMaterialNeverOpensReceiveSession() {
        val model = newModel()
        model.setHost("127.0.0.1")
        assertFalse(model.connectWithMaterial(fixtureAccount, fixturePassword,
            { error("TLS loader must not run") }, hasTls = false, port = 7489))
        assertFalse(model.state.value.opening)
        assertFalse(model.state.value.sessionOpen)
        assertTrue(model.state.value.message.contains("Select rover CA"))
    }

    @Test fun failedMonitoringServiceStartReleasesReceiveReservation() {
        val model = newModel()
        model.setHost("127.0.0.1")
        assertFalse(model.connectWithMaterial(fixtureAccount, fixturePassword,
            { error("TLS loader should not run") }, startMonitoring = { _, _ ->
                throw IllegalStateException("Synthetic service failure")
            }))
        assertFalse(model.state.value.sessionOpen)
        assertEquals("Background monitoring could not start. Check app notification and service settings.",
            model.state.value.message)
        val nextOwner = "test-after-service-failure"
        assertTrue(RoverReceiveLinkGate.tryAcquire(nextOwner, RoverReceiveLinkGate.Kind.SECURE_ZENOH))
        RoverReceiveLinkGate.release(nextOwner)
    }

    @Test fun activeT12ReservationRejectsSecureTcpBeforeLoadingCredentials() {
        val reservation = "fixture-t12-${UUID.randomUUID()}"
        assertTrue(RoverReceiveLinkGate.tryAcquire(reservation, RoverReceiveLinkGate.Kind.T12_BLUETOOTH))
        try {
            val model = newModel()
            model.setHost("127.0.0.1")
            assertFalse(model.connectWithMaterial(fixtureAccount, fixturePassword,
                { error("TLS material must not be loaded while T12 owns the link") }, port = 7489))
            assertEquals("Disconnect T12 Bluetooth before you connect to the rover.", model.state.value.message)
            assertFalse(model.state.value.opening)
            assertFalse(model.state.value.sessionOpen)
        } finally { RoverReceiveLinkGate.release(reservation) }
    }

    @Test(timeout = 30_000) fun wrongCaCannotOpenSyntheticTlsRouter() {
        withFakeRouter(7489) {
        val model = newModel()
            try {
                model.setHost("127.0.0.1")
                assertTrue(model.connectWithMaterial(fixtureAccount, fixturePassword,
                    { SyntheticTlsFixture.wrongCaClient() }, port = 7489))
                await { !model.state.value.opening }
                assertFalse(model.state.value.sessionOpen)
                assertEquals("Wrong CA must fail after private-socket setup",
                    "Zenoh secure connection failed.", model.state.value.message)
                assertNull(model.state.value.report)
            } finally { model.disconnect() }
        }
    }

    @Test(timeout = 30_000) fun fakeLoopbackPeerFeedsOnlyTheTelemetryScreen() {
        val port = 7468
        val telemetryKey = KeyExpr.tryFrom("rover/v1/telemetry").getOrThrow()
        val commandKey = KeyExpr.tryFrom("rover/v1/cmd/**").getOrThrow()
        withFakeRouter(port) { peer ->
            val commands = ArrayBlockingQueue<String>(2)
            peer.declareSubscriber(commandKey, callback = { message ->
                commands.offer(message.payload.toString()); Unit
            }).getOrThrow().use {
        val model = newModel()
                try {
                    model.setHost("127.0.0.1")
                    model.connectWithMaterial(fixtureAccount, fixturePassword, { SyntheticTlsFixture.client() }, port = port)
                    await { model.state.value.sessionOpen }
                    repeat(8) {
                        if (model.state.value.accepted == 0L) {
                            peer.put(telemetryKey, sample).getOrThrow()
                            Thread.sleep(100)
                        }
                    }
                    await { model.state.value.accepted >= 1 }
                    assertEquals("FAULT", model.state.value.report!!.components!!.values["overall"])
                    assertNull(commands.poll(300, TimeUnit.MILLISECONDS))
                } finally {
                    model.disconnect()
                    assertNull(model.state.value.report)
                }
            }
        }
    }

    @Test(timeout = 30_000) fun timestampedRouterFeedsReadOnlyTelemetryScreen() {
        val port = 7487
        val telemetryKey = KeyExpr.tryFrom("rover/v1/telemetry").getOrThrow()
        withFakeRouter(port) { session ->
        val model = newModel()
            try {
                compose.setContent { MamaGcsTheme { RoverZenohTelemetryScreen(model) } }
                model.setHost("127.0.0.1")
                model.connectWithMaterial(fixtureAccount, "wrong_fixture_password", { SyntheticTlsFixture.client() }, port = port)
                await { !model.state.value.opening }
                assertFalse("Wrong password must not open a session", model.state.value.sessionOpen)
                assertNull(model.state.value.report)
                model.connectWithMaterial(fixtureAccount, fixturePassword, { SyntheticTlsFixture.client() }, port = port)
                await { model.state.value.sessionOpen || (!model.state.value.opening && model.state.value.message.contains("failed")) }
                assertTrue(model.state.value.message + " tunnel=" + model.lastTunnelDiagnostic,
                    model.state.value.sessionOpen)
                publishUntilAccepted(session, telemetryKey, model, sample, 1)
                assertEquals("FAULT", model.state.value.report!!.components!!.values["overall"])
                compose.onNodeWithText("Recent telemetry").assertExists()
            } finally {
                model.disconnect()
                assertNull(model.state.value.report)
            }
        }
    }

    @Test(timeout = 45_000) fun invalidSamplesAgeOutAndAValidSampleRestoresTheDisplay() {
        val port = 7469
        val telemetryKey = KeyExpr.tryFrom("rover/v1/telemetry").getOrThrow()
        withFakeRouter(port) { peer ->
        val model = newModel()
            try {
                model.setHost("127.0.0.1")
                model.connectWithMaterial(fixtureAccount, fixturePassword, { SyntheticTlsFixture.client() }, port = port)
                await { model.state.value.sessionOpen }
                repeat(8) {
                    if (model.state.value.rejected < 2) {
                        peer.put(telemetryKey, "{bad json").getOrThrow()
                        peer.put(telemetryKey, "x".repeat(RoverZenohTelemetryParser.MAX_BYTES + 1)).getOrThrow()
                        Thread.sleep(100)
                    }
                }
                await { model.state.value.rejected >= 2 }
                assertNull(model.state.value.report)
                publishUntilAccepted(peer, telemetryKey, model, sample, 1)
                await { model.state.value.report == null }
                assertTrue("Silence must not claim a current reading", model.state.value.sessionOpen)
                publishUntilAccepted(peer, telemetryKey, model,
                    sample.replace("1797591655.585", "1797591656.585"), 2)
                assertNotNull(model.state.value.report)
            } finally {
                model.disconnect()
            }
        }
    }

    @Test(timeout = 45_000) fun burstDisconnectAndReconnectDiscardOldSessionSamples() {
        val port = 7470
        val telemetryKey = KeyExpr.tryFrom("rover/v1/telemetry").getOrThrow()
        withFakeRouter(port) { peer ->
        val model = newModel()
            try {
                model.setHost("127.0.0.1")
                model.connectWithMaterial(fixtureAccount, fixturePassword, { SyntheticTlsFixture.client() }, port = port)
                await { model.state.value.sessionOpen }
                publishUntilAccepted(peer, telemetryKey, model, sample, 1)
                // The burst is intentionally larger than the callback queue and one-second rate cap.
                repeat(160) { peer.put(telemetryKey, sample).getOrThrow() }
                model.disconnect()
                val stopped = model.state.value
                assertFalse(stopped.sessionOpen)
                assertNull(stopped.report)
                peer.put(telemetryKey, sample.replace("1797591655.585", "1797591657.585")).getOrThrow()
                Thread.sleep(350)
                assertEquals("Old callback must not change accepted count", stopped.accepted, model.state.value.accepted)
                assertNull(model.state.value.report)
                model.connectWithMaterial(fixtureAccount, fixturePassword, { SyntheticTlsFixture.client() }, port = port)
                await { model.state.value.sessionOpen }
                publishUntilAccepted(peer, telemetryKey, model,
                    sample.replace("1797591655.585", "1797591658.585"), 1)
                assertEquals(1L, model.state.value.accepted)
            } finally {
                model.disconnect()
            }
        }
    }

    @Test(timeout = 40_000) fun remoteRouterClosureOrSilenceClearsReceiveState() {
        val port = 7473
        val telemetryKey = KeyExpr.tryFrom("rover/v1/telemetry").getOrThrow()
        val model = newModel()
        try {
            withFakeRouter(port) { peer ->
                model.setHost("127.0.0.1")
                assertTrue(model.connectWithMaterial(fixtureAccount, fixturePassword,
                    { SyntheticTlsFixture.client() }, port = port))
                await { model.state.value.sessionOpen }
                publishUntilAccepted(peer, telemetryKey, model, sample, 1)
                assertNotNull(model.state.value.report)
            }
            awaitFor(15_000) { !model.state.value.sessionOpen && model.state.value.report == null }
            assertTrue(model.state.value.message.startsWith("Secure Zenoh stream ended. First: ") ||
                model.state.value.message == "No rover telemetry for 10 seconds; session closed.")
        } finally { model.disconnect() }
    }

    @Test(timeout = 45_000) fun refusedMessagesKeepTheSessionOpenAndTelemetryRecovers() {
        val port = 7474
        val telemetryKey = KeyExpr.tryFrom("rover/v1/telemetry").getOrThrow()
        withFakeRouter(port) { peer ->
            val model = newModel()
            try {
                model.setHost("127.0.0.1")
                assertTrue(model.connectWithMaterial(fixtureAccount, fixturePassword,
                    { SyntheticTlsFixture.client() }, port = port))
                await { model.state.value.sessionOpen }
                // One absurd future time, then normal messages that look old next to it.
                publishUntilAccepted(peer, telemetryKey, model, sample.replace("1797591655.585", "9797591655.585"), 1)
                repeat(65) {
                    peer.put(telemetryKey, "{broken").getOrThrow()
                    Thread.sleep(200)
                }
                assertTrue("Refused messages must not close the session", model.state.value.sessionOpen)
                assertNull(model.state.value.report)
                assertTrue(model.state.value.message.contains("E-STOP can still be sent"))
                repeat(20) {
                    peer.put(telemetryKey, sample.replace("1797591655.585", "${1797591660 + it}.5")).getOrThrow()
                    Thread.sleep(200)
                }
                await { model.state.value.report?.base?.sourceEpochSeconds?.let { it < 1_797_591_700.0 } == true }
            } finally { model.disconnect() }
        }
    }

    @Test(timeout = 45_000) fun backgroundKeepsOperatorStartedReceiveSessionUntilDisconnect() {
        val port = 7471
        val telemetryKey = KeyExpr.tryFrom("rover/v1/telemetry").getOrThrow()
        withFakeRouter(port) { peer ->
        val model = newModel()
            try {
                compose.setContent { MamaGcsTheme {
                    RoverZenohTelemetryScreen(model)
                } }
                model.setHost("127.0.0.1")
                model.connectWithMaterial(fixtureAccount, fixturePassword, { SyntheticTlsFixture.client() }, port = port)
                await { model.state.value.sessionOpen }
                publishUntilAccepted(peer, telemetryKey, model, sample, 1)
                val notifications = compose.activity.getSystemService(NotificationManager::class.java)
                await { notifications.activeNotifications.any { it.id == 28401 } }
                val beforeBackground = model.state.value.accepted
                compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
                assertTrue("Backgrounding must retain the operator-started session", model.state.value.sessionOpen)
                // Stay backgrounded past the router's ten-second lease while fresh reports arrive.
                repeat(13) { index ->
                    peer.put(telemetryKey,
                        sample.replace("1797591655.585", "${1797591656 + index}.585")).getOrThrow()
                    Thread.sleep(1_000)
                }
                assertTrue("Telemetry must continue in background past ten seconds",
                    model.state.value.sessionOpen && model.state.value.accepted > beforeBackground + 1)
                assertTrue(notifications.activeNotifications.any { it.id == 28401 })
                compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
                assertTrue(model.state.value.sessionOpen)
                model.disconnect()
                await { !model.state.value.sessionOpen && model.state.value.report == null }
                await { notifications.activeNotifications.none { it.id == 28401 } }
            } finally {
                compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
                model.disconnect()
            }
        }
    }

    @Test(timeout = 30_000) fun leavingScreenKeepsForegroundReceiveSession() {
        val port = 7472
        val telemetryKey = KeyExpr.tryFrom("rover/v1/telemetry").getOrThrow()
        withFakeRouter(port) { peer ->
        val model = newModel()
            val visible = mutableStateOf(true)
            val opened = mutableStateOf(false)
            try {
                compose.setContent { MamaGcsTheme {
                    if (visible.value) RoverZenohTelemetryScreen(model) else {
                        val state = model.state.collectAsState().value
                        RoverZenohStatusChip(state, onClick = { opened.value = true })
                        Text("Test screen closed")
                    }
                } }
                compose.onNodeWithTag("rover-zenoh-host").assertExists()
                model.setHost("127.0.0.1")
                model.connectWithMaterial(fixtureAccount, fixturePassword, { SyntheticTlsFixture.client() }, port = port)
                await { model.state.value.sessionOpen }
                compose.runOnIdle { visible.value = false }
                compose.onNodeWithText("Test screen closed").assertExists()
                assertTrue("Foreground navigation must retain monitoring", model.state.value.sessionOpen)
                publishUntilAccepted(peer, telemetryKey, model, sample, 1)
                compose.onNodeWithText("Rover data live").assertExists()
                compose.onNodeWithTag("operate-zenoh-status").performClick()
                compose.runOnIdle { assertTrue(opened.value) }
                await { model.state.value.report == null }
                compose.onNodeWithText("No rover data").assertExists()
                model.disconnect()
                assertNull(model.state.value.report)
                compose.onNodeWithText("Rover not connected").assertExists()
            } finally {
                model.disconnect()
            }
        }
    }

    private fun withFakeRouter(port: Int, block: (io.zenoh.Session) -> Unit) {
        val cache = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        val dictionary = File.createTempFile("zenoh-monitor-fixture-", ".txt", cache)
        val ca = File.createTempFile("zenoh-test-ca-", ".crt", cache)
        val cert = File.createTempFile("zenoh-test-server-", ".crt", cache)
        val key = File.createTempFile("zenoh-test-server-", ".key", cache)
        try {
            dictionary.writeText("$fixtureAccount:$fixturePassword\n")
            ca.writeBytes(SyntheticTlsFixture.bytes("ca.crt"))
            cert.writeBytes(SyntheticTlsFixture.bytes("server.crt"))
            key.writeBytes(SyntheticTlsFixture.bytes("server.key"))
            val router = Config.fromJson("""{
                "mode":"router", "listen":{"endpoints":["tls/127.0.0.1:$port"]},
                "connect":{"endpoints":[]},
                "scouting":{"multicast":{"enabled":false},"gossip":{"enabled":false}},
                "transport":{
                    "link":{"tls":{
                        "root_ca_certificate":${JSONObject.quote(ca.absolutePath)},
                        "listen_certificate":${JSONObject.quote(cert.absolutePath)},
                        "listen_private_key":${JSONObject.quote(key.absolutePath)},
                        "enable_mtls":true
                    }},
                    "auth":{"usrpwd":{"dictionary_file":${JSONObject.quote(dictionary.absolutePath)}}}
                }
            }""".trimIndent()).getOrThrow()
            Zenoh.open(router).getOrThrow().use(block)
        } finally {
            assertTrue("Disposable fixture credentials must be removed", dictionary.delete())
            assertTrue("Disposable test CA must be removed", ca.delete())
            assertTrue("Disposable test certificate must be removed", cert.delete())
            assertTrue("Disposable test key must be removed", key.delete())
        }
    }

    private fun publishUntilAccepted(
        peer: io.zenoh.Session, key: KeyExpr, model: RoverZenohTelemetryViewModel,
        payload: String, expected: Long,
    ) {
        repeat(8) {
            if (model.state.value.accepted < expected) {
                peer.put(key, payload).getOrThrow()
                Thread.sleep(100)
            }
        }
        await { model.state.value.accepted >= expected }
    }

    private fun await(ready: () -> Boolean) = awaitFor(8_000, ready)

    private fun awaitFor(timeoutMs: Long, ready: () -> Boolean) {
        val end = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs)
        while (!ready() && System.nanoTime() < end) Thread.sleep(50)
        assertTrue("Timed out waiting for synthetic Zenoh telemetry", ready())
    }
}
