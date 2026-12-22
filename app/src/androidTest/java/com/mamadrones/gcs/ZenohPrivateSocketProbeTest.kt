package com.mamadrones.gcs

import android.net.LocalServerSocket
import android.net.LocalSocket
import android.net.LocalSocketAddress
import android.content.ComponentName
import android.content.Intent
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mamadrones.gcs.data.transport.RoverTlsMaterial
import com.mamadrones.gcs.data.transport.RoverZenohPrivateTunnel
import io.zenoh.Config
import io.zenoh.Session
import io.zenoh.Zenoh
import io.zenoh.keyexpr.KeyExpr
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.SocketTimeoutException
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.SSLSocket
import kotlin.concurrent.thread
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Test-only probe of the pinned native library. This endpoint never reaches a rover. */
@RunWith(AndroidJUnit4::class)
class ZenohPrivateSocketProbeTest {
    private val key = KeyExpr.tryFrom("rover/v1/telemetry").getOrThrow()
    private val account = "fixture_gcs"
    private val password = "fixture_password"

    @Test(timeout = 5_000) fun localSocketReadTimeoutClassOnDevice() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val socketFile = File.createTempFile("zen-timeout-", ".sock", context.cacheDir)
        assertTrue(socketFile.delete())
        val serverSocket = LocalSocket()
        try {
            serverSocket.bind(LocalSocketAddress(socketFile.absolutePath,
                LocalSocketAddress.Namespace.FILESYSTEM))
            LocalServerSocket(serverSocket.fileDescriptor).use { listener ->
                LocalSocket().use { client ->
                    client.connect(LocalSocketAddress(socketFile.absolutePath,
                        LocalSocketAddress.Namespace.FILESYSTEM))
                    listener.accept().use { accepted ->
                        accepted.soTimeout = 250
                        val failure = runCatching { accepted.inputStream.read(ByteArray(1)) }
                            .exceptionOrNull()
                        assertTrue("Idle local socket did not raise IOException", failure is IOException)
                        assertFalse("Idle local socket raised SocketTimeoutException",
                            failure is SocketTimeoutException)
                    }
                }
            }
        } finally {
            serverSocket.close()
            socketFile.delete()
        }
    }

    @Test(timeout = 40_000) fun productionReceiveOnlyTunnelDeliversSyntheticTelemetry() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        withSyntheticTlsRouter { routerPort, router ->
            RoverZenohPrivateTunnel(context, "127.0.0.1", routerPort, SyntheticTlsFixture.client()).use { tunnel ->
                assertTrue("Production private socket is not bound", File(tunnel.privateSocketPath).exists())
                val client = runCatching { Zenoh.open(unixClientConfig(tunnel.endpoint)).getOrThrow() }
                    .getOrElse { throw AssertionError("Production tunnel stage: ${tunnel.diagnosticStage}", it) }
                client.use {
                    val received = ArrayBlockingQueue<ByteArray>(2)
                    client.declareSubscriber(key, callback = { sample ->
                        received.offer(sample.payload.toBytes())
                        Unit
                    }).getOrThrow().use {
                        val payload = """{"ts":1797591655.585,"mode":0,"armed":false}"""
                        var result: ByteArray? = null
                        // A newly declared subscriber can need several seconds to propagate
                        // through the synthetic router under a full instrumentation run.
                        repeat(20) {
                            if (result == null) {
                                router.put(key, payload).getOrThrow()
                                result = received.poll(500, TimeUnit.MILLISECONDS)
                            }
                        }
                        assertEquals("Production tunnel stage: ${tunnel.diagnosticStage}; open=${tunnel.isOpen}; " +
                            "to=${tunnel.forwardedToRover}; from=${tunnel.forwardedFromRover}", payload,
                            result?.toString(Charsets.UTF_8))
                        assertTrue(tunnel.forwardedToRover > 0)
                        assertTrue(tunnel.forwardedFromRover > 0)
                    }
                }
            }
        }
    }

    @Test(timeout = 35_000) fun productionTunnelForwardsIdleKeepalivesBeyondLeaseAndStopsOnClose() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        withSyntheticTlsRouter { routerPort, _ ->
            val tunnel = RoverZenohPrivateTunnel(context, "127.0.0.1", routerPort,
                SyntheticTlsFixture.client())
            val client = try { Zenoh.open(unixClientConfig(tunnel.endpoint)).getOrThrow() }
                catch (failure: Exception) { tunnel.close(); throw failure }
            try {
                val initialOutbound = tunnel.forwardedToRover
                Thread.sleep(12_000)
                assertTrue("Production tunnel ended during idle Zenoh lease; first=${tunnel.endSnapshot.first}",
                    tunnel.isOpen)
                assertTrue("No later Zenoh frames reached router", tunnel.forwardedToRover > initialOutbound)
                assertEquals(null, tunnel.endSnapshot.first)
                tunnel.close()
                assertTrue("Blocking local uplink did not stop on explicit close", tunnel.awaitStopped(3_000))
            } finally {
                tunnel.close()
                client.close()
            }
        }
    }

    @Test(timeout = 20_000) fun productionTunnelRejectsWrongCaWithoutForwarding() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        withSyntheticTlsRouter { routerPort, _ ->
            val tunnel = RoverZenohPrivateTunnel(context, "127.0.0.1", routerPort,
                SyntheticTlsFixture.wrongCaClient())
            try {
                assertTrue("Wrong CA unexpectedly opened Zenoh", runCatching {
                    Zenoh.open(unixClientConfig(tunnel.endpoint)).getOrThrow().close()
                }.isFailure)
            } finally { tunnel.close() }
            assertTrue("Wrong-CA tunnel worker remained active", tunnel.awaitStopped(3_000))
            assertEquals(0L, tunnel.forwardedToRover)
            assertEquals(0L, tunnel.forwardedFromRover)
        }
    }

    @Test(timeout = 20_000) fun productionTunnelRejectsMissingClientKeyWithoutForwarding() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        withSyntheticTlsRouter { routerPort, _ ->
            val missingKey = RoverTlsMaterial(SyntheticTlsFixture.bytes("ca.crt"),
                SyntheticTlsFixture.bytes("client.crt"), ByteArray(0))
            val tunnel = RoverZenohPrivateTunnel(context, "127.0.0.1", routerPort, missingKey)
            try {
                assertTrue("Missing client key unexpectedly opened Zenoh", runCatching {
                    Zenoh.open(unixClientConfig(tunnel.endpoint)).getOrThrow().close()
                }.isFailure)
            } finally { tunnel.close() }
            assertTrue("Missing-key tunnel worker remained active", tunnel.awaitStopped(3_000))
            assertEquals(0L, tunnel.forwardedToRover)
        }
    }

    @Test(timeout = 20_000) fun productionTunnelRejectsWrongServerIpSanWithoutForwarding() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        withSyntheticTlsRouter(listenHost = "0.0.0.0", fixedPort = 7447) { routerPort, _ ->
            val tunnel = RoverZenohPrivateTunnel(context, "127.0.0.2", routerPort,
                SyntheticTlsFixture.client())
            try {
                assertTrue("Wrong server IP SAN unexpectedly opened Zenoh", runCatching {
                    Zenoh.open(unixClientConfig(tunnel.endpoint)).getOrThrow().close()
                }.isFailure)
            } finally { tunnel.close() }
            assertTrue("Wrong-SAN tunnel worker remained active", tunnel.awaitStopped(3_000))
            assertEquals(0L, tunnel.forwardedToRover)
            assertEquals(0L, tunnel.forwardedFromRover)
        }
    }

    @Test(timeout = 20_000) fun productionTunnelClosesUnusedPrivateSocket() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val tunnel = RoverZenohPrivateTunnel(context, "127.0.0.1", 7447,
            SyntheticTlsFixture.client())
        val path = tunnel.privateSocketPath
        assertTrue(File(path).exists())
        tunnel.close()
        assertTrue("Idle tunnel worker did not stop", tunnel.awaitStopped(3_000))
        assertFalse("Private socket path was retained", File(path).exists())
        assertEquals(0L, tunnel.forwardedToRover)
    }

    @Test(timeout = 20_000) fun pinnedAndroidClientReceivesTimestampedSampleOverPrivateUnixSocket() {
        val cache = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        val socket = File.createTempFile("zen-", ".sock", cache)
        assertTrue(socket.delete()) // The router must create the filesystem socket itself.
        val endpoint = "unixsock-stream/${socket.absolutePath}"
        try {
            val routerConfig = Config.fromJson("""{
                "mode":"router", "listen":{"endpoints":[${JSONObject.quote(endpoint)}]},
                "connect":{"endpoints":[]}, "timestamping":{"enabled":true},
                "scouting":{"multicast":{"enabled":false},"gossip":{"enabled":false}}
            }""".trimIndent()).getOrThrow()
            Zenoh.open(routerConfig).getOrThrow().use { router ->
                val clientConfig = Config.fromJson("""{
                    "mode":"client", "listen":{"endpoints":[]},
                    "connect":{"endpoints":[${JSONObject.quote(endpoint)}],"exit_on_failure":true},
                    "scouting":{"multicast":{"enabled":false},"gossip":{"enabled":false}},
                    "transport":{"link":{"protocols":["unixsock-stream"]}}
                }""".trimIndent()).getOrThrow()
                Zenoh.open(clientConfig).getOrThrow().use { client ->
                    val received = ArrayBlockingQueue<ByteArray>(2)
                    client.declareSubscriber(key, callback = { sample ->
                        received.offer(sample.payload.toBytes())
                        Unit
                    }).getOrThrow().use {
                        val payload = """{"ts":1797591655.585,"mode":0,"armed":false}"""
                        var result: ByteArray? = null
                        repeat(8) {
                            if (result == null) {
                                router.put(key, payload).getOrThrow()
                                result = received.poll(500, TimeUnit.MILLISECONDS)
                            }
                        }
                        assertNotNull("Synthetic timestamped sample did not arrive", result)
                        assertEquals(payload, requireNotNull(result).toString(Charsets.UTF_8))
                    }
                }
            }
        } finally {
            socket.delete()
            File(socket.absolutePath + ".lock").delete()
        }
    }

    @Test(timeout = 30_000) fun privateSocketTunnelDeliversAuthenticatedTimestampedTelemetry() {
        withSyntheticTlsRouter { routerPort, router ->
            PrivateUnixTunnel(routerPort, SyntheticTlsFixture.client()).use { tunnel ->
                Zenoh.open(unixClientConfig(tunnel.endpoint)).getOrThrow().use { client ->
                    val received = ArrayBlockingQueue<ByteArray>(2)
                    client.declareSubscriber(key, callback = { sample ->
                        received.offer(sample.payload.toBytes())
                        Unit
                    }).getOrThrow().use {
                        val payload = """{"ts":1797591655.585,"mode":0,"armed":false}"""
                        var result: ByteArray? = null
                        repeat(8) {
                            if (result == null) {
                                router.put(key, payload).getOrThrow()
                                result = received.poll(500, TimeUnit.MILLISECONDS)
                            }
                        }
                        assertNotNull("Synthetic timestamped sample did not arrive", result)
                        assertEquals(payload, requireNotNull(result).toString(Charsets.UTF_8))
                        assertTrue("No local Zenoh bytes reached the TLS socket", tunnel.bytesToRouter.get() > 0)
                        assertTrue("No router bytes reached the client", tunnel.bytesToClient.get() > 0)
                    }
                }
            }
        }
    }

    @Test(timeout = 20_000) fun privateSocketTunnelRejectsUnselectedCaBeforeZenohForwarding() {
        withSyntheticTlsRouter { routerPort, _ ->
            PrivateUnixTunnel(routerPort, SyntheticTlsFixture.wrongCaClient()).use { tunnel ->
                assertTrue("Unselected CA unexpectedly opened Zenoh", runCatching {
                    Zenoh.open(unixClientConfig(tunnel.endpoint)).getOrThrow().close()
                }.isFailure)
                tunnel.awaitFinished()
                assertEquals(0L, tunnel.bytesToRouter.get())
                assertEquals(0L, tunnel.bytesToClient.get())
            }
        }
    }

    @Test(timeout = 30_000) fun separateAndroidUidCannotReachPrivateFilesystemSocket() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val helper = "com.mamadrones.localpeerprobe"
        val packageLine = shellText("cmd package list packages -U $helper")
        val helperUid = Regex("uid:(\\d+)").find(packageLine)?.groupValues?.get(1)?.toInt()
            ?: throw AssertionError("Separate-UID helper is not installed")
        assertNotEquals(context.applicationInfo.uid, helperUid)
        shellText("logcat -c")
        withSyntheticTlsRouter { routerPort, router ->
            PrivateUnixTunnel(routerPort, SyntheticTlsFixture.client()).use { tunnel ->
                assertTrue("Private filesystem socket was not bound", tunnel.socketPresent)
                context.sendBroadcast(Intent("com.mamadrones.localpeerprobe.CONNECT").apply {
                    component = ComponentName(helper, "$helper.ProbeReceiver")
                    addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
                    putExtra("socket_path", tunnel.socketPath)
                })
                val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3)
                var logs = ""
                while (!logs.contains("failed:") && System.nanoTime() < deadline) {
                    Thread.sleep(100)
                    logs = shellText("logcat -d -s LocalPeerProbe:I")
                }
                assertTrue("Helper could not connect to its own filesystem socket",
                    logs.contains("self filesystem connected"))
                assertTrue("Separate UID did not attempt the filesystem socket", logs.contains("filesystem attempt"))
                assertTrue("Separate UID did not report a bounded path-access failure",
                    logs.contains("failed: permission denied") || logs.contains("failed: socket not found"))
                assertFalse("Separate UID connected to the private socket",
                    logs.contains("target filesystem connected"))
                assertFalse("Separate UID consumed the listener", tunnel.accepted.get())
                assertEquals(0L, tunnel.bytesToRouter.get())
                // This exact, still-bound socket must now work for its owning UID. A separate
                // helper error alone cannot distinguish access isolation from a broken path.
                Zenoh.open(unixClientConfig(tunnel.endpoint)).getOrThrow().use { client ->
                    val received = ArrayBlockingQueue<ByteArray>(2)
                    client.declareSubscriber(key, callback = { sample ->
                        received.offer(sample.payload.toBytes())
                        Unit
                    }).getOrThrow().use {
                        val payload = """{"ts":1797591655.585,"mode":0,"armed":false}"""
                        var result: ByteArray? = null
                        repeat(8) {
                            if (result == null) {
                                router.put(key, payload).getOrThrow()
                                result = received.poll(500, TimeUnit.MILLISECONDS)
                            }
                        }
                        assertEquals("Owning UID could not use the same socket", payload,
                            result?.toString(Charsets.UTF_8))
                    }
                }
                assertTrue("Owning UID did not consume the listener", tunnel.accepted.get())
                assertTrue("Owning UID did not forward Zenoh bytes", tunnel.bytesToRouter.get() > 0)
            }
        }
    }

    @Test(timeout = 30_000) fun separateAndroidUidCannotConsumeProductionTunnel() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val helper = "com.mamadrones.localpeerprobe"
        val packageLine = shellText("cmd package list packages -U $helper")
        val helperUid = Regex("uid:(\\d+)").find(packageLine)?.groupValues?.get(1)?.toInt()
            ?: throw AssertionError("Separate-UID helper is not installed")
        assertNotEquals(context.applicationInfo.uid, helperUid)
        shellText("logcat -c")
        withSyntheticTlsRouter { routerPort, router ->
            val tunnel = RoverZenohPrivateTunnel(context, "127.0.0.1", routerPort,
                SyntheticTlsFixture.client())
            try {
                assertTrue(File(tunnel.privateSocketPath).exists())
                context.sendBroadcast(Intent("com.mamadrones.localpeerprobe.CONNECT").apply {
                    component = ComponentName(helper, "$helper.ProbeReceiver")
                    addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
                    putExtra("socket_path", tunnel.privateSocketPath)
                })
                val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3)
                var logs = ""
                while (!logs.contains("failed:") && System.nanoTime() < deadline) {
                    Thread.sleep(100)
                    logs = shellText("logcat -d -s LocalPeerProbe:I")
                }
                assertTrue("Helper own-socket positive control did not work",
                    logs.contains("self filesystem connected"))
                assertTrue("Helper never attempted the GCS socket", logs.contains("filesystem attempt"))
                assertTrue("Helper did not report a bounded access failure",
                    logs.contains("failed: permission denied") || logs.contains("failed: socket not found"))
                assertFalse("Other UID connected to production listener",
                    logs.contains("target filesystem connected"))
                assertEquals(0L, tunnel.forwardedToRover)

                // The owning UID must consume this exact listener after the helper is denied.
                Zenoh.open(unixClientConfig(tunnel.endpoint)).getOrThrow().use { client ->
                    val received = ArrayBlockingQueue<ByteArray>(2)
                    client.declareSubscriber(key, callback = { sample ->
                        received.offer(sample.payload.toBytes())
                        Unit
                    }).getOrThrow().use {
                        val payload = """{"ts":1797591655.585,"mode":0,"armed":false}"""
                        var result: ByteArray? = null
                        repeat(8) {
                            if (result == null) {
                                router.put(key, payload).getOrThrow()
                                result = received.poll(500, TimeUnit.MILLISECONDS)
                            }
                        }
                        assertEquals(payload, result?.toString(Charsets.UTF_8))
                    }
                }
                assertTrue("Owning UID did not forward Zenoh bytes", tunnel.forwardedToRover > 0)
            } finally { tunnel.close() }
            assertTrue("Production tunnel worker remained active", tunnel.awaitStopped(3_000))
        }
    }

    @Test(timeout = 20_000) fun abstractSocketDeniesOtherUidAndReportsOwningUid() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val helper = "com.mamadrones.localpeerprobe"
        val packageLine = shellText("cmd package list packages -U $helper")
        val helperUid = Regex("uid:(\\d+)").find(packageLine)?.groupValues?.get(1)?.toInt()
            ?: throw AssertionError("Separate-UID helper is not installed")
        assertNotEquals(context.applicationInfo.uid, helperUid)
        val name = "mama-gcs-probe-${System.nanoTime()}"
        val observedUid = ArrayBlockingQueue<Int>(1)
        shellText("logcat -c")
        LocalServerSocket(name).use { server ->
            val acceptor = thread(name = "synthetic-peer-credential-check") {
                runCatching { server.accept().use { observedUid.offer(it.peerCredentials.uid) } }
            }
            context.sendBroadcast(Intent("com.mamadrones.localpeerprobe.CONNECT").apply {
                component = ComponentName(helper, "$helper.ProbeReceiver")
                addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
                putExtra("abstract_name", name)
            })
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3)
            var logs = ""
            while (!logs.contains("failed:") && System.nanoTime() < deadline) {
                Thread.sleep(100)
                logs = shellText("logcat -d -s LocalPeerProbe:I")
            }
            assertTrue("Other UID did not attempt the abstract socket", logs.contains("abstract attempt"))
            assertTrue("Other UID was not denied by Android", logs.contains("failed: permission denied"))
            assertFalse("Other UID connected to the abstract socket", logs.contains("abstract connected"))
            assertEquals("Other UID reached the server before TLS", null, observedUid.poll())
            LocalSocket().use { own ->
                own.connect(LocalSocketAddress(name, LocalSocketAddress.Namespace.ABSTRACT))
            }
            val uid = observedUid.poll(3, TimeUnit.SECONDS)
            assertNotNull("Owning UID could not reach the same abstract socket", uid)
            assertEquals("Peer credentials did not identify the owning UID", context.applicationInfo.uid, uid)
            assertNotEquals("Other UID was accepted as the GCS UID", helperUid, uid)
            acceptor.join(1_000)
            assertFalse("Peer-credential test worker leaked", acceptor.isAlive)
        }
    }

    private fun shellText(command: String): String = ParcelFileDescriptor.AutoCloseInputStream(
        InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
    ).bufferedReader().use { it.readText() }

    private fun unixClientConfig(endpoint: String): Config = Config.fromJson("""{
        "mode":"client", "listen":{"endpoints":[]},
        "connect":{"endpoints":[${JSONObject.quote(endpoint)}],"exit_on_failure":true},
        "scouting":{"multicast":{"enabled":false},"gossip":{"enabled":false}},
        "transport":{"link":{"protocols":["unixsock-stream"]},
            "auth":{"usrpwd":{"user":"$account","password":"$password"}}}
    }""".trimIndent()).getOrThrow()

    private fun withSyntheticTlsRouter(
        listenHost: String = "127.0.0.1", fixedPort: Int? = null, block: (Int, Session) -> Unit,
    ) {
        val cache = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        val dictionary = File.createTempFile("unix-users-", ".txt", cache)
        val ca = File.createTempFile("unix-ca-", ".crt", cache)
        val cert = File.createTempFile("unix-cert-", ".crt", cache)
        val keyFile = File.createTempFile("unix-key-", ".key", cache)
        val port = fixedPort ?: ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { it.localPort }
        try {
            dictionary.writeText("$account:$password\n")
            ca.writeBytes(SyntheticTlsFixture.bytes("ca.crt"))
            cert.writeBytes(SyntheticTlsFixture.bytes("server.crt"))
            keyFile.writeBytes(SyntheticTlsFixture.bytes("server.key"))
            val config = Config.fromJson("""{
                "mode":"router", "listen":{"endpoints":["tls/$listenHost:$port"]},
                "connect":{"endpoints":[]}, "timestamping":{"enabled":true},
                "scouting":{"multicast":{"enabled":false},"gossip":{"enabled":false}},
                "transport":{"link":{"tls":{
                    "root_ca_certificate":${JSONObject.quote(ca.absolutePath)},
                    "listen_certificate":${JSONObject.quote(cert.absolutePath)},
                    "listen_private_key":${JSONObject.quote(keyFile.absolutePath)},
                    "enable_mtls":true}},
                    "auth":{"usrpwd":{"dictionary_file":${JSONObject.quote(dictionary.absolutePath)}}}}
            }""".trimIndent()).getOrThrow()
            Zenoh.open(config).getOrThrow().use { block(port, it) }
        } finally {
            dictionary.delete(); ca.delete(); cert.delete(); keyFile.delete()
        }
    }

    private class PrivateUnixTunnel(private val routerPort: Int, private val tls: RoverTlsMaterial) : AutoCloseable {
        private val cache = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        private val socketFile = File.createTempFile("zen-proxy-", ".sock", cache).apply {
            check(delete())
        }
        private val bound = LocalSocket().apply {
            bind(LocalSocketAddress(socketFile.absolutePath, LocalSocketAddress.Namespace.FILESYSTEM))
        }
        private val listener = LocalServerSocket(bound.fileDescriptor)
        val endpoint: String = "unixsock-stream/${socketFile.absolutePath}"
        val socketPath: String = socketFile.absolutePath
        val socketPresent: Boolean get() = socketFile.exists()
        val bytesToRouter = AtomicLong()
        val bytesToClient = AtomicLong()
        val accepted = AtomicBoolean(false)
        private val closing = AtomicBoolean(false)
        @Volatile private var local: LocalSocket? = null
        @Volatile private var remote: SSLSocket? = null
        @Volatile private var uplink: Thread? = null
        private val worker = thread(name = "synthetic-private-unix-proxy") {
            try {
                local = listener.accept().apply { soTimeout = 250 }
                accepted.set(true)
                if (closing.get()) return@thread
                remote = (tls.sslContext().socketFactory.createSocket() as SSLSocket).apply {
                    useClientMode = true
                    enabledProtocols = supportedProtocols.filter { it == "TLSv1.2" || it == "TLSv1.3" }.toTypedArray()
                    sslParameters = sslParameters.apply { endpointIdentificationAlgorithm = "HTTPS" }
                    connect(InetSocketAddress("127.0.0.1", routerPort), 2_000)
                    soTimeout = 250
                    startHandshake() // Do not forward local Zenoh bytes before server trust is established.
                }
                val plain = requireNotNull(local)
                val secure = requireNotNull(remote)
                uplink = thread(name = "synthetic-private-unix-uplink") {
                    pump(plain.inputStream, secure.outputStream, bytesToRouter)
                }
                pump(secure.inputStream, plain.outputStream, bytesToClient)
            } catch (_: Exception) {
                // Expected in the wrong-CA probe; the byte counters remain authoritative.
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
            } catch (_: Exception) { /* Test socket closure ends this bounded copy. */ }
        }

        fun awaitFinished() {
            worker.join(5_000)
            assertFalse("Private proxy worker did not finish", worker.isAlive)
        }

        override fun close() {
            closing.set(true)
            if (local == null && worker.isAlive) {
                // LocalServerSocket(FileDescriptor).close() does not own/interrupt accept().
                // Wake the test listener with a same-UID connection, then stop before TLS.
                runCatching {
                    LocalSocket().use { wake ->
                        wake.connect(LocalSocketAddress(socketFile.absolutePath,
                            LocalSocketAddress.Namespace.FILESYSTEM))
                    }
                }
            }
            runCatching { bound.close() } // Owns the descriptor passed to LocalServerSocket.
            runCatching { listener.close() }
            runCatching { local?.close() }
            runCatching { remote?.close() }
            worker.join(5_000)
            uplink?.join(5_000)
            assertFalse("Private proxy worker leaked", worker.isAlive)
            assertFalse("Private proxy uplink leaked", uplink?.isAlive == true)
            assertTrue("Private socket path remained after close", socketFile.delete() || !socketFile.exists())
        }
    }
}
