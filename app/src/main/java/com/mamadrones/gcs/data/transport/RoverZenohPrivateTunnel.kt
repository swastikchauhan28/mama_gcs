package com.mamadrones.gcs.data.transport

import android.content.Context
import android.net.LocalServerSocket
import android.net.LocalSocket
import android.net.LocalSocketAddress
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.SSLSocket
import kotlin.concurrent.thread

/** One foreground, receive-only Zenoh connection through an app-private Unix socket.
 *
 * The local socket carries the pinned SDK's Zenoh bytes only from this app UID. The remote
 * socket uses a trust store containing only the selected rover CA and the selected client key.
 * Neither local nor remote bytes are forwarded until server identity and mTLS complete.
 */
internal class RoverZenohPrivateTunnel(
    context: Context,
    private val host: String,
    private val port: Int,
    private val tls: RoverTlsMaterial,
) : AutoCloseable {
    private val ownerUid = context.applicationInfo.uid
    private val socketFile = File.createTempFile("zen-", ".sock", context.cacheDir).apply {
        if (!delete()) throw IOException("Cannot prepare private socket")
        if (absolutePath.toByteArray(Charsets.UTF_8).size > 100) {
            delete()
            throw IOException("Private socket path too long")
        }
    }
    private val bound = LocalSocket()
    private val listener: LocalServerSocket
    private val closing = AtomicBoolean(false)
    private val bytesToRover = AtomicLong()
    private val bytesFromRover = AtomicLong()
    private val lastOutboundNs = AtomicLong()
    private val endEvents = RoverTunnelEndEvents()
    @Volatile private var local: LocalSocket? = null
    @Volatile private var remote: SSLSocket? = null
    @Volatile private var uplink: Thread? = null
    @Volatile internal var diagnosticStage: String = "waiting"
        private set
    private val worker: Thread

    val endpoint: String get() = "unixsock-stream/${socketFile.absolutePath}"
    internal val privateSocketPath: String get() = socketFile.absolutePath
    internal val forwardedToRover: Long get() = bytesToRover.get()
    internal val forwardedFromRover: Long get() = bytesFromRover.get()
    internal val endSnapshot: RoverTunnelEndSnapshot get() = endEvents.snapshot()
    internal fun outboundAgeAtMs(atNs: Long): Long? = lastOutboundNs.get().takeIf { it != 0L }
        ?.let { TimeUnit.NANOSECONDS.toMillis((atNs - it).coerceAtLeast(0L)) }
    val isOpen: Boolean get() = !closing.get() && worker.isAlive

    init {
        try {
            require(roverBridgeLocalHost(host)) { "Local rover IPv4 address required" }
            require(port == 7447 || host == "127.0.0.1") { "Unexpected Zenoh port" }
            bound.bind(LocalSocketAddress(socketFile.absolutePath, LocalSocketAddress.Namespace.FILESYSTEM))
            listener = LocalServerSocket(bound.fileDescriptor)
        } catch (failure: Exception) {
            runCatching { bound.close() }
            socketFile.delete()
            throw failure
        }
        worker = thread(name = "rover-zenoh-private-tunnel") { serveOnce() }
    }

    private fun serveOnce() {
        try {
            // Android LocalSocket reports an idle read timeout as a generic IOException.
            // Keep this local uplink blocking so Zenoh's later keepalives can be forwarded.
            val accepted = listener.accept().apply { soTimeout = 0 }
            local = accepted
            diagnosticStage = "accepted"
            if (closing.get() || accepted.peerCredentials.uid != ownerUid) {
                diagnosticStage = "local_peer_rejected"
                return
            }
            diagnosticStage = "local_peer_verified"

            // This factory is backed by RoverTlsMaterial's single-CA trust store, not system PKI.
            val context = tls.sslContext()
            diagnosticStage = "tls_material_ready"
            val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(CONNECT_TIMEOUT_MS.toLong())
            var secure: SSLSocket? = null
            while (!closing.get() && secure == null) {
                val attempt = context.socketFactory.createSocket() as SSLSocket
                remote = attempt
                try {
                    attempt.useClientMode = true
                    attempt.enabledProtocols = attempt.supportedProtocols.filter {
                        it == "TLSv1.2" || it == "TLSv1.3"
                    }.toTypedArray()
                    attempt.sslParameters = attempt.sslParameters.apply { endpointIdentificationAlgorithm = "HTTPS" }
                    attempt.connect(InetSocketAddress(host, port), 500)
                    attempt.soTimeout = CONNECT_TIMEOUT_MS
                    attempt.startHandshake()
                    attempt.soTimeout = READ_TIMEOUT_MS
                    secure = attempt
                } catch (failure: ConnectException) {
                    attempt.close()
                    if (System.nanoTime() >= deadline) throw failure
                    Thread.sleep(100)
                } catch (failure: Exception) {
                    attempt.close()
                    throw failure
                }
            }
            val verified = secure ?: return
            diagnosticStage = "tls_verified"
            if (closing.get()) return
            uplink = thread(name = "rover-zenoh-private-uplink") {
                pump(accepted.inputStream, verified.outputStream, bytesToRover, "uplink")
                // A local write-half close need not end the receive-only stream. Keep reading
                // the verified TLS peer until it closes or the foreground owner disconnects.
            }
            pump(verified.inputStream, accepted.outputStream, bytesFromRover, "downlink")
        } catch (failure: Exception) {
            val event = "failed_${failure.javaClass.simpleName}"
            diagnosticStage = event
            endEvents.record(event)
            // The caller gets only a generic connection failure; never log TLS material or bytes.
        } finally {
            runCatching { local?.close() }
            runCatching { remote?.close() }
            uplink?.join(1_000)
        }
    }

    private fun pump(input: InputStream, output: OutputStream, total: AtomicLong, direction: String) {
        val buffer = ByteArray(4096)
        var windowStart = System.nanoTime()
        var windowBytes = 0L
        try {
            while (!closing.get()) {
                val count = try { input.read(buffer) } catch (_: SocketTimeoutException) { continue }
                if (count < 0) {
                    val event = "${direction}_eof"
                    diagnosticStage = event
                    endEvents.record(event)
                    break
                }
                if (count == 0) continue
                val now = System.nanoTime()
                if (now - windowStart >= TimeUnit.MINUTES.toNanos(1)) {
                    windowStart = now
                    windowBytes = 0
                }
                if (windowBytes + count > MAX_BYTES_PER_MINUTE) {
                    val event = "${direction}_rate_limit"
                    diagnosticStage = event
                    endEvents.record(event)
                    break
                }
                output.write(buffer, 0, count)
                output.flush()
                windowBytes += count
                total.addAndGet(count.toLong())
                if (direction == "uplink") lastOutboundNs.set(System.nanoTime())
            }
        } catch (failure: Exception) {
            val event = "${direction}_${failure.javaClass.simpleName}"
            diagnosticStage = event
            endEvents.record(event)
            // Closing either side terminates the other copy; no retry or command is sent.
        }
    }

    override fun close() {
        if (!closing.compareAndSet(false, true)) return
        if (local == null && worker.isAlive) {
            // LocalServerSocket(FileDescriptor).close() may not interrupt accept(). Wake it as
            // this same UID, then the closing check prevents opening the remote TLS socket.
            runCatching {
                LocalSocket().use { wake -> wake.connect(LocalSocketAddress(
                    socketFile.absolutePath, LocalSocketAddress.Namespace.FILESYSTEM)) }
            }
        }
        runCatching { local?.close() }
        runCatching { remote?.close() }
        runCatching { listener.close() }
        runCatching { bound.close() }
        socketFile.delete()
    }

    internal fun awaitStopped(timeoutMs: Long): Boolean {
        worker.join(timeoutMs)
        uplink?.join(timeoutMs)
        return !worker.isAlive && uplink?.isAlive != true && !socketFile.exists()
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 2_000
        const val READ_TIMEOUT_MS = 250
        const val MAX_BYTES_PER_MINUTE = 4L * 1024 * 1024
    }
}
