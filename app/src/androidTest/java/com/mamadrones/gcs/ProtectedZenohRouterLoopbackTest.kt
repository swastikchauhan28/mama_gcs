package com.mamadrones.gcs

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.zenoh.Config
import io.zenoh.Session
import io.zenoh.Zenoh
import io.zenoh.keyexpr.KeyExpr
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Native-SDK authentication check against an Android loopback router, never a rover endpoint. */
@RunWith(AndroidJUnit4::class)
class ProtectedZenohRouterLoopbackTest {
    @Test(timeout = 30_000)
    fun anonymousAndWrongPasswordRejectedWhileFixtureAccountConnects() {
        val dictionary = File.createTempFile("zenoh-fixture-users-", ".txt",
            InstrumentationRegistry.getInstrumentation().targetContext.cacheDir)
        try {
            dictionary.writeText("fixture_gcs:fixture_password\n")
            Zenoh.open(routerConfig(dictionary)).getOrThrow().use {
                assertTrue("Anonymous session must be rejected", Zenoh.open(clientConfig(null)).isFailure)
                assertTrue("Wrong password must be rejected", Zenoh.open(clientConfig("wrong_fixture_password")).isFailure)
                Zenoh.open(clientConfig("fixture_password")).getOrThrow().use { }
            }
        } finally {
            assertTrue("Disposable fixture credential file must be removed", dictionary.delete())
        }
    }

    @Test(timeout = 30_000)
    fun untimestampedFixtureRoutesAllowedCommandAndBlocksForbiddenKey() =
        verifyRouting(disableTimestamps = true)

    @Test(timeout = 30_000)
    fun normalTimestampedFixtureRoutesAllowedCommandAndBlocksForbiddenKey() =
        verifyRouting(disableTimestamps = false)

    private fun verifyRouting(disableTimestamps: Boolean) {
        val dictionary = File.createTempFile("zenoh-fixture-users-", ".txt",
            InstrumentationRegistry.getInstrumentation().targetContext.cacheDir)
        try {
            dictionary.writeText("fixture_gcs:fixture_password\nfixture_local:fixture_local_password\n")
            Zenoh.open(routerConfig(dictionary, disableTimestamps = disableTimestamps)).getOrThrow().use {
                Zenoh.open(clientConfig("fixture_local_password", "fixture_local")).getOrThrow().use { rover ->
                    Zenoh.open(clientConfig("fixture_password")).getOrThrow().use { gcs ->
                        val permitted = ArrayBlockingQueue<String>(8)
                        val forbidden = ArrayBlockingQueue<String>(8)
                        val acks = ArrayBlockingQueue<String>(8)
                        val states = ArrayBlockingQueue<String>(8)
                        rover.subscribeText("rover/v1/cmd/set_mode", permitted).use {
                            rover.subscribeText("rover/private/diagnostic", forbidden).use {
                                gcs.subscribeText("rover/v1/ack", acks).use {
                                    gcs.subscribeText("rover/v1/telemetry", states).use {
                                        putUntilReceived(gcs, "rover/v1/cmd/set_mode", "fixture-command", permitted)
                                        assertTrue("Permitted command must arrive", permitted.poll(2, TimeUnit.SECONDS) == "fixture-command")
                                        repeat(3) {
                                            gcs.put(key("rover/private/diagnostic"), "fixture-forbidden").getOrThrow()
                                            Thread.sleep(75)
                                        }
                                        assertTrue("Default-deny must block internal key", forbidden.poll(400, TimeUnit.MILLISECONDS) == null)

                                        putUntilReceived(rover, "rover/v1/ack", "fixture-ack", acks)
                                        assertTrue("Ack must reach GCS", acks.poll(2, TimeUnit.SECONDS) == "fixture-ack")
                                        assertTrue("Ack is not telemetry", states.poll(150, TimeUnit.MILLISECONDS) == null)
                                        putUntilReceived(rover, "rover/v1/telemetry", "fixture-state", states)
                                        assertTrue("Telemetry must reach GCS", states.poll(2, TimeUnit.SECONDS) == "fixture-state")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } finally {
            assertTrue("Disposable fixture credential file must be removed", dictionary.delete())
        }
    }

    private fun Session.subscribeText(value: String, received: ArrayBlockingQueue<String>) =
        declareSubscriber(key(value), callback = { sample ->
            received.offer(String(sample.payload.toBytes(), StandardCharsets.UTF_8)); Unit
        }).getOrThrow()

    private fun key(value: String) = KeyExpr.tryFrom(value).getOrThrow()

    private fun putUntilReceived(sender: Session, value: String, payload: String,
                                 received: ArrayBlockingQueue<String>) {
        repeat(10) {
            if (received.isEmpty()) {
                sender.put(key(value), payload).getOrThrow()
                Thread.sleep(100)
            }
        }
        assertTrue("Expected synthetic routed sample on $value", received.isNotEmpty())
    }

    private fun routerConfig(dictionary: File, disableTimestamps: Boolean = false) = Config.fromJson("""{
      "mode":"router", "listen":{"endpoints":["tcp/127.0.0.1:7486"]},
      "connect":{"endpoints":[]},
      "scouting":{"multicast":{"enabled":false},"gossip":{"enabled":false}},
      "timestamping":{"enabled":${!disableTimestamps}},
      "transport":{"auth":{"usrpwd":{"dictionary_file":${JSONObject.quote(dictionary.absolutePath)}}}},
      "access_control":{
        "enabled":true,"default_permission":"deny",
        "rules":[
          {"id":"local_all","messages":["put","declare_subscriber"],"flows":["ingress","egress"],"permission":"allow","key_exprs":["**"]},
          {"id":"gcs_cmd","messages":["put"],"flows":["ingress"],"permission":"allow","key_exprs":["rover/v1/cmd","rover/v1/cmd/**"]},
          {"id":"gcs_sub","messages":["declare_subscriber"],"flows":["ingress"],"permission":"allow","key_exprs":["rover/v1/telemetry","rover/v1/ack"]},
          {"id":"gcs_recv","messages":["put"],"flows":["egress"],"permission":"allow","key_exprs":["rover/v1/telemetry","rover/v1/ack"]}
        ],
        "subjects":[{"id":"gcs","usernames":["fixture_gcs"]},{"id":"local","usernames":["fixture_local"]}],
        "policies":[{"rules":["gcs_cmd","gcs_sub","gcs_recv"],"subjects":["gcs"]},{"rules":["local_all"],"subjects":["local"]}]
      }
    }""".trimIndent()).getOrThrow()

    private fun clientConfig(password: String?, user: String = "fixture_gcs"): Config {
        val auth = if (password == null) "" else
            """, "transport":{"auth":{"usrpwd":{"user":${JSONObject.quote(user)},"password":${JSONObject.quote(password)}}}}"""
        return Config.fromJson("""{
          "mode":"client","listen":{"endpoints":[]},
          "connect":{"endpoints":["tcp/127.0.0.1:7486"],"exit_on_failure":true},
          "scouting":{"multicast":{"enabled":false},"gossip":{"enabled":false}}$auth
        }""".trimIndent()).getOrThrow()
    }
}
