package com.mamadrones.gcs.data.mavlink

/** Only the two responses needed by the test-only Rover SITL handshake. */
internal sealed interface SimulatorWireEvent {
    data class Heartbeat(val message: MavlinkMessage.Heartbeat) : SimulatorWireEvent
    data class Ack(val systemId: Int, val componentId: Int, val command: Int, val result: Int) : SimulatorWireEvent
}

/**
 * Bounded MAVLink 2 receive subset for local SITL. This is deliberately separate from the
 * production receive parser and does not make COMMAND_ACK available to the installed app.
 */
internal class SimulatorMavlinkWireDecoder(
    private val expectedSystem: Int = 1,
    private val expectedComponent: Int = 1,
) {
    init { require(expectedSystem in 1..255 && expectedComponent in 1..255) }

    private var pending = ByteArray(0)
    val pendingBytes: Int get() = pending.size

    fun feed(bytes: ByteArray): List<SimulatorWireEvent> {
        require(bytes.size <= MAX_CHUNK_BYTES) { "SITL read chunk exceeds the fixed test bound" }
        val input = pending + bytes
        val events = mutableListOf<SimulatorWireEvent>()
        var cursor = 0
        while (cursor < input.size) {
            val start = (cursor until input.size).firstOrNull { input[it].u() == MAVLINK2_MAGIC }
            if (start == null) { cursor = input.size; break }
            if (input.size - start < HEADER_BYTES) { cursor = start; break }
            val length = input[start + 1].u()
            val incompatibility = input[start + 2].u()
            val signed = incompatibility and SIGNED_FLAG != 0
            val total = HEADER_BYTES + length + CHECKSUM_BYTES + if (signed) SIGNATURE_BYTES else 0
            if (input.size - start < total) { cursor = start; break }
            if (incompatibility != 0) { cursor = start + total; continue }
            val messageId = input[start + 7].u() or (input[start + 8].u() shl 8) or
                (input[start + 9].u() shl 16)
            val crcExtra = when (messageId) { 0 -> 50; 77 -> 143; else -> null }
            if (crcExtra == null) { cursor = start + total; continue }
            val checksumAt = start + HEADER_BYTES + length
            val expectedCrc = input[checksumAt].u() or (input[checksumAt + 1].u() shl 8)
            val calculatedCrc = MavlinkChecksum.calculate(input.copyOfRange(start + 1, checksumAt), crcExtra)
            if (calculatedCrc != expectedCrc) { cursor = start + 1; continue }
            val system = input[start + 5].u()
            val component = input[start + 6].u()
            if (system == expectedSystem && component == expectedComponent) {
                val payload = input.copyOfRange(start + HEADER_BYTES, checksumAt)
                when (messageId) {
                    0 -> if (length == 9) events += SimulatorWireEvent.Heartbeat(
                        MavlinkMessage.Heartbeat(system, component, payload.u32(0), payload[4].u(),
                            payload[5].u(), payload[6].u(), payload[7].u(), payload[8].u())
                    )
                    77 -> if (length in 3..10) {
                        // MAVLink 2 may trim zero-valued base and extension fields.
                        val padded = payload.copyOf(10)
                        val targetSystem = padded[8].u()
                        val targetComponent = padded[9].u()
                        if ((targetSystem == 0 || targetSystem == GCS_SYSTEM) &&
                            (targetComponent == 0 || targetComponent == GCS_COMPONENT)) {
                            events += SimulatorWireEvent.Ack(system, component, padded.u16(0), padded[2].u())
                        }
                    }
                }
            }
            cursor = start + total
        }
        pending = input.copyOfRange(cursor, input.size)
        check(pending.size < MAX_FRAME_BYTES)
        return events
    }

    fun reset() { pending = ByteArray(0) }

    private fun Byte.u() = toInt() and 0xff
    private fun ByteArray.u16(offset: Int) = this[offset].u() or (this[offset + 1].u() shl 8)
    private fun ByteArray.u32(offset: Int): Long = (0..3).fold(0L) { value, index ->
        value or (this[offset + index].u().toLong() shl (index * 8))
    }

    private companion object {
        const val MAVLINK2_MAGIC = 0xfd
        const val HEADER_BYTES = 10
        const val CHECKSUM_BYTES = 2
        const val SIGNATURE_BYTES = 13
        const val SIGNED_FLAG = 1
        const val MAX_FRAME_BYTES = 280
        const val MAX_CHUNK_BYTES = 4_096
        const val GCS_SYSTEM = 255
        const val GCS_COMPONENT = 190
    }
}
