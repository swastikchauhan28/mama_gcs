package com.mamagcs.zenohprobe

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.zenoh.Config
import io.zenoh.Zenoh
import io.zenoh.keyexpr.KeyExpr
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ZenohLoopbackTest {
    @Test
    fun syntheticMessageStaysOnLocalPeer() {
        // Explicit loopback listener and disabled discovery keep the probe off rover networks.
        val config = Config.fromJson(
            """{
                "mode":"peer",
                "listen":{"endpoints":["tcp/127.0.0.1:7459"]},
                "connect":{"endpoints":[]},
                "scouting":{"multicast":{"enabled":false},"gossip":{"enabled":false}}
            }""".trimIndent()
        ).getOrThrow()
        val key = KeyExpr.tryFrom("probe/zenoh/local").getOrThrow()
        val received = CountDownLatch(1)
        var value: String? = null
        Zenoh.open(config).getOrThrow().use { session ->
            session.declareSubscriber(key, callback = { sample ->
                value = sample.payload.toString()
                received.countDown()
            }).getOrThrow().use {
                session.put(key, "synthetic-rtk-status").getOrThrow()
                assertTrue("Synthetic local message timed out", received.await(5, TimeUnit.SECONDS))
            }
        }
        assertEquals("synthetic-rtk-status", value)
    }
}
