package com.mamagcs.zenohprobe

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.zenoh.Config
import io.zenoh.Zenoh
import io.zenoh.keyexpr.KeyExpr
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ZenohTwoPeerTest {
    @Test(timeout = 30_000)
    fun closedSenderRejectsPutAndNewSenderRestoresDelivery() {
        val listener = Config.fromJson(
            """{
                "mode":"peer",
                "listen":{"endpoints":["tcp/127.0.0.1:7460"]},
                "connect":{"endpoints":[]},
                "scouting":{"multicast":{"enabled":false},"gossip":{"enabled":false}}
            }""".trimIndent()
        ).getOrThrow()
        val connector = Config.fromJson(
            """{
                "mode":"peer",
                "listen":{"endpoints":[]},
                "connect":{"endpoints":["tcp/127.0.0.1:7460"]},
                "scouting":{"multicast":{"enabled":false},"gossip":{"enabled":false}}
            }""".trimIndent()
        ).getOrThrow()
        val key = KeyExpr.tryFrom("probe/zenoh/two-peer").getOrThrow()
        val messages = ArrayBlockingQueue<String>(4)

        Zenoh.open(listener).getOrThrow().use { receiver ->
            receiver.declareSubscriber(key, callback = { sample ->
                messages.offer(sample.payload.toString())
                Unit
            }).getOrThrow().use {
                val firstSender = Zenoh.open(connector).getOrThrow()
                try {
                    firstSender.put(key, "before-close").getOrThrow()
                    assertEquals("before-close", messages.poll(5, TimeUnit.SECONDS))
                } finally {
                    firstSender.close()
                }

                // A closed session must not silently accept a new outgoing sample.
                assertTrue(
                    "Closed sender accepted a put",
                    runCatching { firstSender.put(key, "after-close").getOrThrow() }.isFailure
                )
                assertNull("Closed sender delivered a sample", messages.poll(500, TimeUnit.MILLISECONDS))

                Zenoh.open(connector).getOrThrow().use { newSender ->
                    newSender.put(key, "after-reconnect").getOrThrow()
                    assertEquals("after-reconnect", messages.poll(5, TimeUnit.SECONDS))
                }
            }
        }
    }
}
