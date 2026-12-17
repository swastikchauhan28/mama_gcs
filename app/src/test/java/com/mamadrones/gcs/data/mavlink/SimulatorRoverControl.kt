package com.mamadrones.gcs.data.mavlink

/** Test-source-only command sink. No Android or live VehicleTransport implementation is wired here. */
internal fun interface SimulatorFrameSink { fun send(frame: ByteArray) }

internal enum class SimControlStatus {
    UNAVAILABLE, READY, GUIDED_PENDING, GUIDED, ARM_PENDING, ARMED, STOP_PENDING,
    STOP_CONFIRMED, STOP_UNCONFIRMED, LINK_LOST,
}

/**
 * A single-owner, single-command simulator harness. ACK is not proof of physical motion or stop.
 * All times are monotonic milliseconds supplied by the test, never wall-clock timestamps.
 */
internal class SimulatorRoverControl(
    private val sink: SimulatorFrameSink,
    private val expectedSystem: Int = 1,
    private val expectedComponent: Int = 1,
    private val heartbeatMaxAgeMs: Long = 2_000,
    private val commandTimeoutMs: Long = 1_500,
) {
    init {
        require(expectedSystem in 1..255 && expectedComponent in 1..255)
        require(heartbeatMaxAgeMs > 0 && commandTimeoutMs > 0)
    }

    var status = SimControlStatus.UNAVAILABLE
        private set
    private var heartbeat: MavlinkMessage.Heartbeat? = null
    private var heartbeatAt: Long? = null
    private var owner: Long? = null
    private var pending: Pending? = null
    private var sequence = 0

    private data class Pending(val command: Int, val sentAt: Long, var acknowledged: Boolean = false)

    fun observeHeartbeat(value: MavlinkMessage.Heartbeat, nowMs: Long) {
        if (value.systemId != expectedSystem || value.componentId != expectedComponent ||
            value.vehicleType != 10 || value.autopilotType != 3) return
        if (heartbeatAt?.let { nowMs < it } == true) return
        heartbeat = value
        heartbeatAt = nowMs
        when (status) {
            SimControlStatus.GUIDED_PENDING -> if (pending?.acknowledged == true &&
                nowMs > (pending?.sentAt ?: nowMs) && value.customMode == 15L)
                complete(SimControlStatus.GUIDED)
            SimControlStatus.ARM_PENDING -> if (pending?.acknowledged == true &&
                nowMs > (pending?.sentAt ?: nowMs) && value.customMode == 15L && value.isArmed)
                complete(SimControlStatus.ARMED)
            SimControlStatus.STOP_PENDING -> if (pending?.acknowledged == true &&
                nowMs > (pending?.sentAt ?: nowMs) && value.customMode == 4L)
                complete(SimControlStatus.STOP_CONFIRMED)
            SimControlStatus.UNAVAILABLE, SimControlStatus.LINK_LOST -> if (owner == null && !value.isArmed && value.customMode == 4L)
                status = SimControlStatus.READY
            else -> Unit
        }
    }

    fun acquire(lease: Long, nowMs: Long): Boolean {
        if (lease <= 0 || owner != null || status !in setOf(SimControlStatus.READY, SimControlStatus.STOP_CONFIRMED) ||
            !fresh(nowMs) || heartbeat?.isArmed != false || heartbeat?.customMode != 4L) return false
        owner = lease
        status = SimControlStatus.READY
        return true
    }

    /** Disarmed simulator bootstrap: establish HOLD from an observed non-HOLD mode before leasing. */
    fun prepareHold(nowMs: Long): Boolean {
        if (owner != null || pending != null || !fresh(nowMs) || heartbeat?.isArmed != false ||
            status !in setOf(SimControlStatus.UNAVAILABLE, SimControlStatus.READY, SimControlStatus.STOP_CONFIRMED)) return false
        send(command = 176, first = 1f, second = 4f, nowMs = nowMs)
        status = SimControlStatus.STOP_PENDING
        return true
    }

    fun requestGuided(lease: Long, nowMs: Long): Boolean {
        if (owner != lease || status != SimControlStatus.READY || pending != null || !fresh(nowMs) ||
            heartbeat?.isArmed != false || heartbeat?.customMode != 4L) return false
        send(command = 176, first = 1f, second = 15f, nowMs = nowMs)
        status = SimControlStatus.GUIDED_PENDING
        return true
    }

    fun requestArm(lease: Long, nowMs: Long): Boolean {
        if (owner != lease || status != SimControlStatus.GUIDED || pending != null || !fresh(nowMs) ||
            heartbeat?.customMode != 15L || heartbeat?.isArmed != false) return false
        send(command = 400, first = 1f, second = 0f, nowMs = nowMs)
        status = SimControlStatus.ARM_PENDING
        return true
    }

    /** Releases ownership immediately; best-effort HOLD only while the target heartbeat is fresh. */
    fun release(lease: Long, nowMs: Long): Boolean {
        if (owner != lease) return false
        owner = null
        pending = null
        stopOrLose(nowMs)
        return true
    }

    /** The caller must invoke this when its simulator UI goes to the background. */
    fun background(lease: Long, nowMs: Long): Boolean = release(lease, nowMs)

    /** A closed simulator socket cannot carry HOLD even if its last heartbeat was recent. */
    fun connectionClosed() {
        owner = null
        pending = null
        status = SimControlStatus.LINK_LOST
    }

    fun observeAck(sourceSystem: Int, sourceComponent: Int, command: Int, result: Int, nowMs: Long) {
        if (sourceSystem != expectedSystem || sourceComponent != expectedComponent || !fresh(nowMs)) return
        val wait = pending ?: return
        if (wait.command != command || nowMs < wait.sentAt || nowMs - wait.sentAt > commandTimeoutMs) return
        if (result != 0) {
            if (status == SimControlStatus.STOP_PENDING) {
                pending = null
                status = SimControlStatus.STOP_UNCONFIRMED
            } else {
                owner = null
                pending = null
                stopOrLose(nowMs)
            }
            return
        }
        wait.acknowledged = true
        if (heartbeatAt?.let { it > wait.sentAt } == true) {
            val observed = heartbeat ?: return
            when (status) {
                SimControlStatus.GUIDED_PENDING -> if (observed.customMode == 15L) complete(SimControlStatus.GUIDED)
                SimControlStatus.ARM_PENDING -> if (observed.customMode == 15L && observed.isArmed)
                    complete(SimControlStatus.ARMED)
                SimControlStatus.STOP_PENDING -> if (observed.customMode == 4L)
                    complete(SimControlStatus.STOP_CONFIRMED)
                else -> Unit
            }
        }
    }

    fun tick(nowMs: Long) {
        if (owner != null || status == SimControlStatus.STOP_PENDING) {
            if (!fresh(nowMs)) {
                owner = null
                pending = null
                status = SimControlStatus.LINK_LOST
                return
            }
            val wait = pending
            if (wait != null && nowMs - wait.sentAt > commandTimeoutMs) {
                pending = null
                if (status == SimControlStatus.STOP_PENDING) status = SimControlStatus.STOP_UNCONFIRMED
                else {
                    owner = null
                    stopOrLose(nowMs)
                }
            }
        }
    }

    private fun fresh(nowMs: Long): Boolean {
        val at = heartbeatAt ?: return false
        return nowMs >= at && nowMs - at <= heartbeatMaxAgeMs
    }

    private fun stopOrLose(nowMs: Long) {
        if (!fresh(nowMs)) {
            status = SimControlStatus.LINK_LOST
            return
        }
        send(command = 176, first = 1f, second = 4f, nowMs = nowMs)
        status = SimControlStatus.STOP_PENDING
    }

    private fun complete(next: SimControlStatus) {
        pending = null
        status = next
    }

    private fun send(command: Int, first: Float, second: Float, nowMs: Long) {
        val payload = ByteArray(33)
        payload.putFloat32(0, first)
        payload.putFloat32(4, second)
        payload.putUInt16(28, command)
        payload[30] = expectedSystem.toByte()
        payload[31] = expectedComponent.toByte()
        val header = byteArrayOf(0xFD.toByte(), 33, 0, 0, sequence.toByte(), 255.toByte(), 190.toByte(), 76, 0, 0)
        val unsealed = header + payload
        val crc = MavlinkChecksum.calculate(unsealed.copyOfRange(1, unsealed.size), 152)
        sink.send(unsealed + byteArrayOf(crc.toByte(), (crc shr 8).toByte()))
        sequence = (sequence + 1) and 0xFF
        pending = Pending(command, nowMs)
    }
}
