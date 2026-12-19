package com.mamadrones.gcs

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.zenoh.Config
import io.zenoh.Session
import io.zenoh.Zenoh
import io.zenoh.keyexpr.KeyExpr
import java.nio.charset.StandardCharsets
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** A fake rover on Android loopback. This test source has no route to the app's live transport. */
@RunWith(AndroidJUnit4::class)
class RoverZenohCommandContractTest {
    private val commandMode = key("rover/v1/cmd/set_mode")
    private val commandArm = key("rover/v1/cmd/arm")
    private val commandManual = key("rover/v1/cmd/manual")
    private val ack = key("rover/v1/ack")
    private val telemetry = key("rover/v1/telemetry")

    @Test(timeout = 30_000)
    fun modeAckDoesNotStandInForLaterModeTelemetry() {
        Zenoh.open(listener(7473)).getOrThrow().use { peer ->
            val commands = ArrayBlockingQueue<String>(8)
            peer.subscribeText(commandMode, commands).use {
                Zenoh.open(client(7473)).getOrThrow().use { gcs ->
                    val acks = ArrayBlockingQueue<String>(8)
                    val states = ArrayBlockingQueue<String>(8)
                    gcs.subscribeText(ack, acks).use {
                        gcs.subscribeText(telemetry, states).use {
                            val request = """{"cmd":"set_mode","mode":1}"""
                            publishUntilReceived(gcs, commandMode, request, commands)
                            assertEquals(request, commands.poll(2, TimeUnit.SECONDS))

                            // The supplied bridge returns the active mode at call time. Only a
                            // subsequent state report can describe the requested transition.
                            publishUntilReceived(peer, ack,
                                """{"ack":"set_mode","ok":true,"mode":0,"msg":"Mode requested: 1"}""", acks)
                            val reply = JSONObject(acks.poll(2, TimeUnit.SECONDS)!!)
                            assertTrue(reply.getBoolean("ok"))
                            assertEquals(0, reply.getInt("mode"))
                            assertNull(states.poll(200, TimeUnit.MILLISECONDS))

                            publishUntilReceived(peer, telemetry, state(mode = 0), states)
                            assertEquals(0, JSONObject(states.poll(2, TimeUnit.SECONDS)!!).getInt("mode"))
                            publishUntilReceived(peer, telemetry, state(mode = 1), states)
                            assertEquals(1, JSONObject(states.poll(2, TimeUnit.SECONDS)!!).getInt("mode"))
                        }
                    }
                }
            }
        }
    }

    @Test(timeout = 30_000)
    fun ackIsBroadcastWithoutARequestIdentifier() {
        Zenoh.open(listener(7474)).getOrThrow().use { peer ->
            val commands = ArrayBlockingQueue<String>(8)
            peer.subscribeText(commandArm, commands).use {
                Zenoh.open(client(7474)).getOrThrow().use { first ->
                    Zenoh.open(client(7474)).getOrThrow().use { observer ->
                        val firstAcks = ArrayBlockingQueue<String>(8)
                        val observerAcks = ArrayBlockingQueue<String>(8)
                        first.subscribeText(ack, firstAcks).use {
                            observer.subscribeText(ack, observerAcks).use {
                                publishUntilReceived(first, commandArm,
                                    """{"cmd":"arm","arm":false}""", commands)
                                assertEquals("arm", JSONObject(commands.poll(2, TimeUnit.SECONDS)!!)
                                    .getString("cmd"))
                                val reply = """{"ack":"arm","ok":true,"armed":false}"""
                                repeat(10) {
                                    if (firstAcks.isEmpty() || observerAcks.isEmpty()) {
                                        peer.put(ack, reply).getOrThrow()
                                        Thread.sleep(100)
                                    }
                                }
                                assertNotNull(firstAcks.poll(2, TimeUnit.SECONDS))
                                val unsolicited = JSONObject(observerAcks.poll(2, TimeUnit.SECONDS)!!)
                                assertEquals("arm", unsolicited.getString("ack"))
                                assertFalse(unsolicited.has("request_id"))
                                // The observer never sent a command. An ack alone cannot grant
                                // either client authority over a real rover.
                            }
                        }
                    }
                }
            }
        }
    }

    @Test(timeout = 30_000)
    fun syntheticManualStreamCeasesAfterLocalRelease() {
        Zenoh.open(listener(7475)).getOrThrow().use { peer ->
            val commands = ArrayBlockingQueue<String>(32)
            peer.subscribeText(commandManual, commands).use {
                Zenoh.open(client(7475)).getOrThrow().use { gcs ->
                    val acks = ArrayBlockingQueue<String>(2)
                    gcs.subscribeText(ack, acks).use {
                        val scheduler = Executors.newSingleThreadScheduledExecutor()
                        try {
                            val request = """{"cmd":"manual","vx":0.2,"vy":0.0,"omega":0.1}"""
                            val stream = scheduler.scheduleAtFixedRate({
                                gcs.put(commandManual, request).getOrThrow()
                            }, 0, 100, TimeUnit.MILLISECONDS)
                            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
                            while (commands.size < 4 && System.nanoTime() < deadline) Thread.sleep(50)
                            assertTrue("Expected synthetic 10 Hz manual samples", commands.size >= 4)
                            assertEquals(0.2, JSONObject(commands.peek()!!).getDouble("vx"), 0.0)
                            stream.cancel(false)
                            scheduler.shutdown()
                            assertTrue(scheduler.awaitTermination(2, TimeUnit.SECONDS))
                            commands.clear()
                            // The builder reports a 400 ms rover watchdog. This observes only
                            // that the test client emitted nothing after release, not motor stop.
                            assertNull(commands.poll(450, TimeUnit.MILLISECONDS))
                            assertNull("Manual has no documented acknowledgement",
                                acks.poll(100, TimeUnit.MILLISECONDS))
                        } finally {
                            scheduler.shutdownNow()
                        }
                    }
                }
            }
        }
    }

    private fun state(mode: Int): String {
        val timestamp = if (mode == 0) "1797591655.585" else "1797591656.585"
        return """{"ts":$timestamp,"mode":$mode,"armed":false,"estop":false,"mode_source":"zenoh_remote","faults":[],"gps":{"lat":0.0,"lon":0.0,"rtk":0},"vel_mps":0.0,"components":{}}"""
    }

    private fun publishUntilReceived(sender: Session, key: KeyExpr, payload: String,
                                     received: ArrayBlockingQueue<String>) {
        repeat(10) {
            if (received.isEmpty()) {
                sender.put(key, payload).getOrThrow()
                Thread.sleep(100)
            }
        }
        assertFalse("Timed out waiting for the fake Zenoh peer", received.isEmpty())
    }

    private fun Session.subscribeText(key: KeyExpr, output: ArrayBlockingQueue<String>) =
        declareSubscriber(key, callback = { message ->
            output.offer(String(message.payload.toBytes(), StandardCharsets.UTF_8)); Unit
        }).getOrThrow()

    private fun key(value: String) = KeyExpr.tryFrom(value).getOrThrow()

    private fun listener(port: Int) = Config.fromJson("""{
        "mode":"peer", "listen":{"endpoints":["tcp/127.0.0.1:$port"]},
        "connect":{"endpoints":[]},
        "scouting":{"multicast":{"enabled":false},"gossip":{"enabled":false}}
    }""".trimIndent()).getOrThrow()

    private fun client(port: Int) = Config.fromJson("""{
        "mode":"client", "listen":{"endpoints":[]},
        "connect":{"endpoints":["tcp/127.0.0.1:$port"]},
        "scouting":{"multicast":{"enabled":false},"gossip":{"enabled":false}}
    }""".trimIndent()).getOrThrow()
}
