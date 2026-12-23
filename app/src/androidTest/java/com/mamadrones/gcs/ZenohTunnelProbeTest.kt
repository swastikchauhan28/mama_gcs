package com.mamadrones.gcs

import android.content.ComponentName
import android.content.Intent
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mamadrones.gcs.data.transport.RoverTlsMaterial
import io.zenoh.Config
import io.zenoh.Session
import io.zenoh.Zenoh
import io.zenoh.keyexpr.KeyExpr
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.SSLSocket
import kotlin.concurrent.thread
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Test-only proof. This loopback listener must never be installed in production. */
@RunWith(AndroidJUnit4::class)
class ZenohTunnelProbeTest {
    private val account = "fixture_gcs"
    private val password = "fixture_password"
    private val telemetry = KeyExpr.tryFrom("rover/v1/telemetry").getOrThrow()

    @Test(timeout = 30_000) fun privateCaTunnelDeliversNormalTimestampedTelemetry() {
        withSyntheticRouter { routerPort, router ->
            OneUseTunnel(routerPort, SyntheticTlsFixture.client()).use { tunnel ->
                Zenoh.open(clientConfig(tunnel.port)).getOrThrow().use { client ->
                    val received = ArrayBlockingQueue<ByteArray>(4)
                    client.declareSubscriber(telemetry, callback = { sample ->
                        received.offer(sample.payload.toBytes())
                        Unit
                    }).getOrThrow().use {
                        val payload = """{"ts":1797591655.585,"mode":0,"armed":false}"""
                        var result: ByteArray? = null
                        repeat(8) {
                            if (result == null) {
                                router.put(telemetry, payload).getOrThrow()
                                result = received.poll(500, TimeUnit.MILLISECONDS)
                            }
                        }
                        assertNotNull("Normal timestamped synthetic sample did not arrive", result)
                        assertEquals(payload, requireNotNull(result).toString(Charsets.UTF_8))
                        assertTrue("Tunnel forwarded no client bytes", tunnel.bytesToRouter.get() > 0)
                        assertTrue("Tunnel forwarded no router bytes", tunnel.bytesToClient.get() > 0)
                    }
                }
            }
        }
    }

    @Test(timeout = 20_000) fun unselectedCaFailsBeforeAnyZenohBytesAreForwarded() {
        withSyntheticRouter { routerPort, _ ->
            OneUseTunnel(routerPort, SyntheticTlsFixture.wrongCaClient()).use { tunnel ->
                assertTrue("Wrong CA unexpectedly opened Zenoh", runCatching {
                    Zenoh.open(clientConfig(tunnel.port)).getOrThrow().close()
                }.isFailure)
                tunnel.awaitFinished()
                assertEquals("Zenoh bytes crossed an untrusted TLS link", 0L, tunnel.bytesToRouter.get())
                assertEquals(0L, tunnel.bytesToClient.get())
            }
        }
    }

    @Test(timeout = 20_000) fun separateAndroidUidCanConsumeUnauthenticatedLoopbackListener() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val helper = "com.mamadrones.localpeerprobe"
        val packageLine = ParcelFileDescriptor.AutoCloseInputStream(
            InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(
                "cmd package list packages -U $helper"
            )
        ).bufferedReader().use { it.readLine().orEmpty() }
        val helperUid = Regex("uid:(\\d+)").find(packageLine)?.groupValues?.get(1)?.toInt()
            ?: throw AssertionError("Separate-UID helper is not installed")
        assertNotEquals("Probe must run in a separate Android UID", context.applicationInfo.uid, helperUid)
        withSyntheticRouter { routerPort, _ ->
            OneUseTunnel(routerPort, SyntheticTlsFixture.client()).use { tunnel ->
                context.sendBroadcast(Intent("com.mamadrones.localpeerprobe.CONNECT").apply {
                    component = ComponentName(helper, "$helper.ProbeReceiver")
                    addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
                    putExtra("port", tunnel.port)
                })
                val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(6)
                while (tunnel.bytesToRouter.get() == 0L && System.nanoTime() < deadline) Thread.sleep(50)
                assertTrue("Other UID did not reach the mTLS-authenticated router link",
                    tunnel.bytesToRouter.get() > 0L)
            }
        }
    }

    private fun clientConfig(port: Int): Config = Config.fromJson("""{
        "mode":"client", "listen":{"endpoints":[]},
        "connect":{"endpoints":["tcp/127.0.0.1:$port"],"exit_on_failure":true},
        "scouting":{"multicast":{"enabled":false},"gossip":{"enabled":false}},
        "transport":{"link":{"protocols":["tcp"]},
            "auth":{"usrpwd":{"user":"$account","password":"$password"}}}
    }""".trimIndent()).getOrThrow()

    private fun withSyntheticRouter(block: (Int, Session) -> Unit) {
        val cache = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        val dictionary = File.createTempFile("phase337-users-", ".txt", cache)
        val ca = File.createTempFile("phase337-ca-", ".crt", cache)
        val cert = File.createTempFile("phase337-cert-", ".crt", cache)
        val key = File.createTempFile("phase337-key-", ".key", cache)
        val port = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { it.localPort }
        try {
            dictionary.writeText("$account:$password\n")
            ca.writeBytes(SyntheticTlsFixture.bytes("ca.crt"))
            cert.writeBytes(SyntheticTlsFixture.bytes("server.crt"))
            key.writeBytes(SyntheticTlsFixture.bytes("server.key"))
            val config = Config.fromJson("""{
                "mode":"router", "listen":{"endpoints":["tls/127.0.0.1:$port"]},
                "connect":{"endpoints":[]},
                "timestamping":{"enabled":true},
                "scouting":{"multicast":{"enabled":false},"gossip":{"enabled":false}},
                "transport":{"link":{"tls":{
                    "root_ca_certificate":${JSONObject.quote(ca.absolutePath)},
                    "listen_certificate":${JSONObject.quote(cert.absolutePath)},
                    "listen_private_key":${JSONObject.quote(key.absolutePath)},
                    "enable_mtls":true}},
                    "auth":{"usrpwd":{"dictionary_file":${JSONObject.quote(dictionary.absolutePath)}}}}
            }""".trimIndent()).getOrThrow()
            Zenoh.open(config).getOrThrow().use { block(port, it) }
        } finally {
            assertTrue(dictionary.delete())
            assertTrue(ca.delete())
            assertTrue(cert.delete())
            assertTrue(key.delete())
        }
    }

    private class OneUseTunnel(private val routerPort: Int, private val tls: RoverTlsMaterial) : AutoCloseable {
        private val loopback = InetAddress.getByName("127.0.0.1")
        private val listener = ServerSocket(0, 1, loopback).apply { soTimeout = 8_000 }
        val port: Int = listener.localPort
        val bytesToRouter = AtomicLong()
        val bytesToClient = AtomicLong()
        private val closing = AtomicBoolean(false)
        @Volatile private var local: Socket? = null
        @Volatile private var remote: SSLSocket? = null
        @Volatile private var uplink: Thread? = null
        private val worker = thread(name = "synthetic-zenoh-tunnel") {
            try {
                local = listener.accept().apply { soTimeout = 250 }
                remote = (tls.sslContext().socketFactory.createSocket() as SSLSocket).apply {
                    useClientMode = true
                    enabledProtocols = supportedProtocols.filter { it == "TLSv1.2" || it == "TLSv1.3" }.toTypedArray()
                    sslParameters = sslParameters.apply { endpointIdentificationAlgorithm = "HTTPS" }
                    connect(InetSocketAddress("127.0.0.1", routerPort), 2_000)
                    soTimeout = 250
                    startHandshake() // No local Zenoh bytes leave before server trust is established.
                }
                val plain = requireNotNull(local)
                val secure = requireNotNull(remote)
                uplink = thread(name = "synthetic-zenoh-uplink") {
                    pump(plain.getInputStream(), secure.getOutputStream(), bytesToRouter)
                }
                pump(secure.getInputStream(), plain.getOutputStream(), bytesToClient)
            } catch (_: Exception) {
                // Expected for the wrong-CA probe; assertions inspect forwarded-byte counts.
            } finally {
                runCatching { local?.close() }
                runCatching { remote?.close() }
            }
        }

        private fun pump(input: InputStream, output: OutputStream, count: AtomicLong) {
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(12)
            val buffer = ByteArray(4096)
            try {
                while (!closing.get() && System.nanoTime() < deadline && count.get() < 1_048_576) {
                    val read = try { input.read(buffer) } catch (_: SocketTimeoutException) { continue }
                    if (read < 0) break
                    if (read == 0) continue
                    if (count.get() + read > 1_048_576) break
                    output.write(buffer, 0, read)
                    output.flush()
                    count.addAndGet(read.toLong())
                }
            } catch (_: Exception) { /* A closed test socket ends this bounded copy. */ }
        }

        fun awaitFinished() {
            worker.join(5_000)
            assertFalse("Tunnel worker did not finish", worker.isAlive)
        }

        override fun close() {
            closing.set(true)
            runCatching { listener.close() }
            runCatching { local?.close() }
            runCatching { remote?.close() }
            worker.join(5_000)
            uplink?.join(5_000)
            assertFalse("Tunnel worker leaked", worker.isAlive)
            assertFalse("Tunnel uplink leaked", uplink?.isAlive == true)
        }
    }
}
