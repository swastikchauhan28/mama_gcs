package com.mamadrones.gcs.presentation.screens

import com.mamadrones.gcs.data.rtk.MavlinkRtcmEncoder
import com.mamadrones.gcs.data.rtk.NtripCasterClient
import com.mamadrones.gcs.data.rtk.NtripStreamSnapshot
import com.mamadrones.gcs.data.rtk.NtripStreamStatus
import com.mamadrones.gcs.data.rtk.Rtcm3Framer
import com.mamadrones.gcs.data.rtk.RtkLogEvent
import com.mamadrones.gcs.data.rtk.RtkSessionLog
import com.mamadrones.gcs.data.rtk.RtkSessionSnapshot
import com.mamadrones.gcs.data.transport.bluetooth.BluetoothTransport
import com.mamadrones.gcs.domain.model.GpsState
import java.io.IOException
import java.net.SocketTimeoutException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive

/** One session-only state delta; it never carries a URL, GGA sentence, coordinates or raw RTCM. */
internal data class ClassicNtripWorkerUpdate(
    val status: String? = null,
    val stream: NtripStreamSnapshot? = null,
    val logEntries: RtkSessionSnapshot? = null,
    val rejected: Long? = null,
    val sentIncrement: Long = 0,
    val active: Boolean? = null,
)

/**
 * The existing Classic caster loop, isolated from Android lifecycle so loopback tests can
 * exercise its actual GGA, heartbeat, CRC, size and typed correction-write decisions.
 */
internal class ClassicNtripWorker(
    private val client: NtripCasterClient,
    private val link: BluetoothTransport,
    private val initialGga: String?,
    private val sendGga: Boolean,
    private val log: RtkSessionLog,
    private val currentAttempt: () -> Boolean,
    private val freshHeartbeat: () -> Boolean,
    private val currentGga: () -> String?,
    private val gps: () -> GpsState,
    private val elapsedNow: () -> Long,
    private val epochNow: () -> Long,
    private val publish: (ClassicNtripWorkerUpdate) -> Unit,
    private val beforeFinished: () -> Unit = {},
) {
    suspend fun run() {
        val framer = Rtcm3Framer()
        val encoder = MavlinkRtcmEncoder()
        val stream = NtripStreamStatus(elapsedNow())
        try {
            client.open(initialGga).use { input ->
                if (!currentAttempt()) return@use
                val connectedAt = elapsedNow()
                stream.recordConnected(connectedAt)
                val connectedSnapshot = stream.snapshot(connectedAt)
                var rows = log.capture(RtkLogEvent.CASTER_ACCEPTED, connectedSnapshot, 0,
                    gps(), connectedAt, epochNow())
                if (sendGga) rows = log.capture(RtkLogEvent.GGA_WRITTEN, connectedSnapshot, 0,
                    gps(), connectedAt, epochNow())
                publish(ClassicNtripWorkerUpdate(status = "Caster connected; waiting for validated RTCM",
                    stream = connectedSnapshot, logEntries = rows))
                val buffer = ByteArray(2048)
                var windowStarted = elapsedNow()
                var windowBytes = 0
                var lastGgaAt = windowStarted
                while (currentCoroutineContext().isActive && currentAttempt() && freshHeartbeat()) {
                    val now = elapsedNow()
                    if (sendGga && now - lastGgaAt >= 10_000) {
                        client.sendGga(currentGga()
                            ?: throw IOException("Fresh Cube GPS position unavailable for VRS GGA."))
                        lastGgaAt = now
                        val ggaRows = log.capture(RtkLogEvent.GGA_WRITTEN, stream.snapshot(now),
                            framer.rejectedFrames, gps(), now, epochNow())
                        publish(ClassicNtripWorkerUpdate(logEntries = ggaRows))
                    }
                    val count = try { input.read(buffer) } catch (_: SocketTimeoutException) {
                        val idleAt = elapsedNow()
                        val idleSnapshot = stream.snapshot(idleAt)
                        val idleRows = log.capture(null, idleSnapshot, framer.rejectedFrames,
                            gps(), idleAt, epochNow())
                        publish(ClassicNtripWorkerUpdate(stream = idleSnapshot, logEntries = idleRows))
                        continue
                    }
                    if (count < 0) throw IOException("NTRIP caster closed the stream.")
                    val receivedAt = elapsedNow()
                    val firstData = stream.snapshot(receivedAt).casterBytesTotal == 0L
                    stream.recordInput(count, receivedAt)
                    if (firstData && count > 0) {
                        val firstDataRows = log.capture(RtkLogEvent.FIRST_CASTER_DATA,
                            stream.snapshot(receivedAt), framer.rejectedFrames,
                            gps(), receivedAt, epochNow())
                        publish(ClassicNtripWorkerUpdate(logEntries = firstDataRows))
                    }
                    if (receivedAt - windowStarted >= 60_000) { windowStarted = receivedAt; windowBytes = 0 }
                    windowBytes += count
                    if (windowBytes > MAX_NTRIP_BYTES_PER_MINUTE)
                        throw IOException("NTRIP stream exceeded the 256 KiB/min safety limit.")
                    framer.feed(buffer.copyOf(count)).forEach { frame ->
                        stream.recordValidated(frame)
                        if (!currentAttempt() || !freshHeartbeat())
                            throw IOException("Cube heartbeat or Bluetooth link lost.")
                        if (sendGga && currentGga() == null)
                            throw IOException("Fresh Cube GPS position unavailable for VRS GGA.")
                        link.sendCorrection(frame, encoder)
                        stream.recordForwarded(frame, elapsedNow())
                        if (stream.snapshot(receivedAt).forwardedFrames == 1L) {
                            val firstForwardRows = log.capture(RtkLogEvent.FIRST_RTCM_FORWARDED,
                                stream.snapshot(receivedAt), framer.rejectedFrames,
                                gps(), receivedAt, epochNow())
                            publish(ClassicNtripWorkerUpdate(logEntries = firstForwardRows))
                        }
                        publish(ClassicNtripWorkerUpdate(sentIncrement = 1,
                            status = "Forwarding validated RTCM; Cube acceptance unverified"))
                    }
                    val sampleAt = elapsedNow()
                    val sample = stream.snapshot(sampleAt)
                    val sampleRows = log.capture(null, sample, framer.rejectedFrames,
                        gps(), sampleAt, epochNow())
                    publish(ClassicNtripWorkerUpdate(rejected = framer.rejectedFrames,
                        stream = sample, logEntries = sampleRows))
                }
                if (currentCoroutineContext().isActive)
                    throw IOException("Cube heartbeat or Bluetooth link lost.")
            }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (error: Exception) {
            val failedAt = elapsedNow()
            val failedRows = log.capture(RtkSessionLog.failureEvent(error), stream.snapshot(failedAt),
                framer.rejectedFrames, gps(), failedAt, epochNow())
            publish(ClassicNtripWorkerUpdate(status =
                if (error is IOException) error.message ?: "NTRIP stopped." else "NTRIP connection failed.",
                logEntries = failedRows))
        } finally {
            client.close()
            beforeFinished()
            val endedAt = elapsedNow()
            publish(ClassicNtripWorkerUpdate(active = false,
                stream = stream.snapshot(endedAt).ended(endedAt)))
        }
    }

    private companion object { const val MAX_NTRIP_BYTES_PER_MINUTE = 256 * 1024 }
}
