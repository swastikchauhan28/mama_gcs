package com.mamadrones.gcs

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.zenoh.Config
import io.zenoh.Zenoh
import java.io.File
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

    private fun routerConfig(dictionary: File) = Config.fromJson("""{
      "mode":"router", "listen":{"endpoints":["tcp/127.0.0.1:7486"]},
      "connect":{"endpoints":[]},
      "scouting":{"multicast":{"enabled":false},"gossip":{"enabled":false}},
      "transport":{"auth":{"usrpwd":{"dictionary_file":${JSONObject.quote(dictionary.absolutePath)}}}},
      "access_control":{
        "enabled":true,"default_permission":"deny",
        "rules":[
          {"id":"gcs_cmd","messages":["put"],"flows":["ingress"],"permission":"allow","key_exprs":["rover/v1/cmd","rover/v1/cmd/**"]},
          {"id":"gcs_sub","messages":["declare_subscriber"],"flows":["ingress"],"permission":"allow","key_exprs":["rover/v1/telemetry","rover/v1/ack"]},
          {"id":"gcs_recv","messages":["put"],"flows":["egress"],"permission":"allow","key_exprs":["rover/v1/telemetry","rover/v1/ack"]}
        ],
        "subjects":[{"id":"gcs","usernames":["fixture_gcs"]}],
        "policies":[{"rules":["gcs_cmd","gcs_sub","gcs_recv"],"subjects":["gcs"]}]
      }
    }""".trimIndent()).getOrThrow()

    private fun clientConfig(password: String?): Config {
        val auth = if (password == null) "" else
            """, "transport":{"auth":{"usrpwd":{"user":"fixture_gcs","password":${JSONObject.quote(password)}}}}"""
        return Config.fromJson("""{
          "mode":"client","listen":{"endpoints":[]},
          "connect":{"endpoints":["tcp/127.0.0.1:7486"],"exit_on_failure":true},
          "scouting":{"multicast":{"enabled":false},"gossip":{"enabled":false}}$auth
        }""".trimIndent()).getOrThrow()
    }
}
