package com.mamadrones.gcs

import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mamadrones.gcs.data.transport.RoverZenohTelemetryParser
import com.mamadrones.gcs.data.transport.RoverTlsSelection
import com.mamadrones.gcs.presentation.screens.RoverZenohTelemetryScreen
import com.mamadrones.gcs.presentation.screens.RoverZenohForegroundSession
import com.mamadrones.gcs.presentation.screens.RoverZenohStatusChip
import com.mamadrones.gcs.presentation.screens.RoverZenohUiState
import com.mamadrones.gcs.presentation.screens.RoverZenohTelemetryViewModel
import com.mamadrones.gcs.presentation.screens.ControlScreen
import com.mamadrones.gcs.presentation.theme.MamaGcsTheme
import com.mamadrones.gcs.domain.model.VehicleState
import io.zenoh.Config
import io.zenoh.Zenoh
import io.zenoh.keyexpr.KeyExpr
import java.io.File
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
    private val fixtureAccount = "fixture_gcs"
    private val fixturePassword = "fixture_password"
    private val sample = """{"ts":1797591655.585,"mode":0,"armed":false,"estop":false,"mode_source":"init","faults":["SBUS_UNAVAILABLE"],"gps":{"lat":0.0,"lon":0.0,"rtk":0},"vel_mps":0.0,"components":{"overall":"FAULT","imu":"DISCONNECTED","gps":"DISCONNECTED","sbus":"DISCONNECTED","esp32":"DISCONNECTED","depth_cam":"DISCONNECTED","ekf":"DISCONNECTED"}}"""

    @Test fun publicConnectEntryPointIsClosedWhilePrivateCaTrustIsUnsupported() {
        val model = RoverZenohTelemetryViewModel()
        model.setHost("127.0.0.1")
        assertFalse(model.connect(fixtureAccount, fixturePassword, RoverTlsSelection(),
            compose.activity.contentResolver))
        assertFalse(model.state.value.opening)
        assertFalse(model.state.value.sessionOpen)
        assertEquals("Secure Zenoh telemetry is unavailable in this build.", model.state.value.message)
    }

    @Test fun pinnedSdkAcceptsRequiredInlineTlsConfigFields() {
        val fields = mapOf(
            "private_roots_only" to "\"use_public_pki\":false",
            "inline_ca" to "\"root_ca_certificate_base64\":\"YQ==\"",
            "inline_client_cert" to "\"connect_certificate_base64\":\"YQ==\"",
            "inline_client_key" to "\"connect_private_key_base64\":\"YQ==\"",
            "mtls" to "\"enable_mtls\":true",
            "name_check" to "\"verify_name_on_connect\":true",
        )
        val rejected = fields.filter { (_, field) ->
            runCatching {
                Config.fromJson("""{"mode":"client","connect":{"endpoints":["tls/127.0.0.1:7447"]},
                    "listen":{"endpoints":[]},"transport":{"link":{"tls":{$field}}}}""").getOrThrow()
            }.isFailure
        }.keys
        assertEquals("Pinned Zenoh SDK must understand every security control", emptySet<String>(), rejected)
    }

    @Test fun driveShowsUnverifiedReceiveStatusWithoutUnlockingCommands() {
        val status = mutableStateOf(RoverZenohUiState())
        val opened = mutableStateOf(false)
        compose.setContent { MamaGcsTheme {
            ControlScreen(VehicleState(), zenohState = status.value,
                onZenohDetails = { opened.value = true })
        } }
        compose.onNodeWithText("Zenoh off · unverified").assertExists()
        compose.runOnIdle { status.value = RoverZenohUiState(
            sessionOpen = true, receivedAtMs = android.os.SystemClock.elapsedRealtime()) }
        compose.onNodeWithText("Zenoh recent · unverified").assertExists()
        compose.onNodeWithTag("drive-zenoh-status").performClick()
        compose.runOnIdle { assertTrue(opened.value) }
        compose.onNodeWithText("Forward").performScrollTo().assertIsNotEnabled()
    }

    @Test fun parsesBuilderShapeAndRejectsUnsafeVariants() {
        val parsed = RoverZenohTelemetryParser.parse(sample.toByteArray(StandardCharsets.UTF_8))
        assertNotNull(parsed)
        assertEquals("init", parsed!!.modeSource)
        assertEquals("FAULT", parsed.components!!.values["overall"])
        assertNull(RoverZenohTelemetryParser.parse(sample.replace("\"overall\":\"FAULT\"", "\"overall\":\"UNKNOWN\"").toByteArray()))
        assertNull(RoverZenohTelemetryParser.parse(sample.replace("\"mode_source\":\"init\"", "\"mode_source\":\"bad\"").toByteArray()))
        assertNull(RoverZenohTelemetryParser.parse(byteArrayOf(0xC3.toByte(), 0x28)))
        assertNull(RoverZenohTelemetryParser.parse(ByteArray(4097) { 'x'.code.toByte() }))
        val withoutHealth = sample.substringBefore("\"components\":") + "\"components\":{}}"
        assertNull(RoverZenohTelemetryParser.parse(withoutHealth.toByteArray())!!.components)
    }

    @Test fun missingCredentialsNeverOpenReceiveSession() {
        val model = RoverZenohTelemetryViewModel()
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
        val model = RoverZenohTelemetryViewModel()
        model.setHost("127.0.0.1")
        assertFalse(model.connectWithMaterial(fixtureAccount, fixturePassword,
            { error("TLS loader must not run") }, hasTls = false, port = 7489))
        assertFalse(model.state.value.opening)
        assertFalse(model.state.value.sessionOpen)
        assertTrue(model.state.value.message.contains("Select rover CA"))
    }

    @Test(timeout = 30_000) fun wrongCaCannotOpenSyntheticTlsRouter() {
        withFakeRouter(7489) {
            val model = RoverZenohTelemetryViewModel()
            try {
                model.setHost("127.0.0.1")
                assertTrue(model.connectWithMaterial(fixtureAccount, fixturePassword,
                    { SyntheticTlsFixture.wrongCaClient() }, port = 7489))
                await { !model.state.value.opening }
                assertFalse(model.state.value.sessionOpen)
                assertEquals("Wrong CA must fail at TLS, after configuration succeeds",
                    "Zenoh TLS connection failed.", model.state.value.message)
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
                val model = RoverZenohTelemetryViewModel()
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
            val model = RoverZenohTelemetryViewModel()
            try {
                model.setHost("127.0.0.1")
                model.connectWithMaterial(fixtureAccount, "wrong_fixture_password", { SyntheticTlsFixture.client() }, port = port)
                await { !model.state.value.opening }
                assertFalse("Wrong password must not open a session", model.state.value.sessionOpen)
                assertNull(model.state.value.report)
                model.connectWithMaterial(fixtureAccount, fixturePassword, { SyntheticTlsFixture.client() }, port = port)
                await { model.state.value.sessionOpen || (!model.state.value.opening && model.state.value.message.contains("failed")) }
                assertTrue(model.state.value.message, model.state.value.sessionOpen)
                publishUntilAccepted(session, telemetryKey, model, sample, 1)
                assertEquals("FAULT", model.state.value.report!!.components!!.values["overall"])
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
            val model = RoverZenohTelemetryViewModel()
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
            val model = RoverZenohTelemetryViewModel()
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

    @Test(timeout = 45_000) fun backgroundClosesReceiveSessionWithoutAutoReconnect() {
        val port = 7471
        val telemetryKey = KeyExpr.tryFrom("rover/v1/telemetry").getOrThrow()
        withFakeRouter(port) { peer ->
            val model = RoverZenohTelemetryViewModel()
            try {
                compose.setContent { MamaGcsTheme {
                    RoverZenohForegroundSession(model)
                    RoverZenohTelemetryScreen(model)
                } }
                model.setHost("127.0.0.1")
                model.connectWithMaterial(fixtureAccount, fixturePassword, { SyntheticTlsFixture.client() }, port = port)
                await { model.state.value.sessionOpen }
                compose.onNodeWithTag("rover-zenoh-account").assertDoesNotExist()
                compose.onNodeWithTag("rover-zenoh-disconnect").assertExists()
                publishUntilAccepted(peer, telemetryKey, model, sample, 1)
                compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
                await { !model.state.value.sessionOpen && model.state.value.report == null }
                compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
                compose.onNodeWithTag("rover-zenoh-account").assertExists()
                Thread.sleep(350)
                assertFalse("Foreground must not reconnect automatically", model.state.value.sessionOpen)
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
            val model = RoverZenohTelemetryViewModel()
            val visible = mutableStateOf(true)
            val opened = mutableStateOf(false)
            try {
                compose.setContent { MamaGcsTheme {
                    RoverZenohForegroundSession(model)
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
                compose.onNodeWithText("Zenoh recent · unverified").assertExists()
                compose.onNodeWithTag("operate-zenoh-status").performClick()
                compose.runOnIdle { assertTrue(opened.value) }
                await { model.state.value.report == null }
                compose.onNodeWithText("Zenoh silent · unverified").assertExists()
                model.disconnect()
                assertNull(model.state.value.report)
                compose.onNodeWithText("Zenoh off · unverified").assertExists()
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

    private fun await(ready: () -> Boolean) {
        val end = System.nanoTime() + TimeUnit.SECONDS.toNanos(8)
        while (!ready() && System.nanoTime() < end) Thread.sleep(50)
        assertTrue("Timed out waiting for synthetic Zenoh telemetry", ready())
    }
}
