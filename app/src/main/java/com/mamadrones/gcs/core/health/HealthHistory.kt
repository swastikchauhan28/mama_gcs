package com.mamadrones.gcs.core.health

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.time.Instant

/** Fixed vocabulary: no remote message text, coordinates, identifiers or payload bytes.
 * The codec stores enum ordinals; reorder only with a format-version migration. */
enum class HealthKind(val label: String) {
    CONNECTION("Connection"), BATTERY("Battery"), SENSORS("Sensors and software"),
    GPS("GPS / RTK"), CUBE_WARNING("Cube warning")
}

enum class HealthStatus(val label: String) {
    CHANGED("Changed"), FRESH("Fresh"), STALE("Stale"), UNAVAILABLE("Unavailable"),
    REPORTED_ISSUE("Reported issue"), NORMAL("Normal"), LOW("Low"), CRITICAL("Critical"),
    EMERGENCY("Emergency"), FAILED("Failed"), UNHEALTHY("Unhealthy"), CHARGING("Charging"),
    NO_FIX("No fix"), FIX_2D("2D fix"), FIX_3D("3D fix"), DGPS("DGPS"),
    RTK_FLOAT("RTK float"), RTK_FIXED("RTK fixed"), WARNING_REPORTED("Warning reported")
}

data class HealthObservation(val kind: HealthKind, val status: HealthStatus, val at: Long,
    val sessionToken: Long = 0)
data class StoredHealthEvent(val kind: HealthKind, val status: HealthStatus,
    val firstAt: Long, val lastAt: Long, val count: Int, val sessionToken: Long = 0)

object HealthHistoryPolicy {
    const val MAX_EVENTS = 2_000
    const val MAX_AGE_MILLIS = 30L * 24 * 60 * 60 * 1_000
    fun append(existing: List<StoredHealthEvent>, incoming: List<HealthObservation>, now: Long): List<StoredHealthEvent> {
        val floor = (now - MAX_AGE_MILLIS).coerceAtLeast(0)
        // Keep future-dated rows if the phone clock moves backward; do not erase evidence on rollback.
        val kept = existing.filter { it.firstAt >= floor && it.lastAt >= floor }.toMutableList()
        incoming.filter { it.at in floor..now }.forEach { observation ->
            val last = kept.lastOrNull()
            if (last != null && last.sessionToken == observation.sessionToken &&
                last.kind == observation.kind && last.status == observation.status &&
                observation.at >= last.lastAt && observation.at - last.lastAt <= 60_000) {
                kept[kept.lastIndex] = last.copy(lastAt = observation.at,
                    count = (last.count + 1).coerceAtMost(1_000_000))
            } else kept += StoredHealthEvent(observation.kind, observation.status,
                observation.at, observation.at, 1, observation.sessionToken)
        }
        return kept.takeLast(MAX_EVENTS)
    }
}

/** Versioned binary format; reject malformed and oversized data before accepting any row. */
object HealthHistoryCodec {
    private const val VERSION = 1
    private const val MAX_BYTES = 100_000
    fun encode(events: List<StoredHealthEvent>): ByteArray {
        require(events.size <= HealthHistoryPolicy.MAX_EVENTS)
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeInt(VERSION)
            out.writeInt(events.size)
            events.forEach {
                require(it.firstAt > 0 && it.lastAt >= it.firstAt && it.count in 1..1_000_000)
                out.writeByte(it.kind.ordinal)
                out.writeByte(it.status.ordinal)
                out.writeLong(it.firstAt)
                out.writeLong(it.lastAt)
                out.writeInt(it.count)
                out.writeLong(it.sessionToken)
            }
        }
        return bytes.toByteArray().also { require(it.size <= MAX_BYTES) }
    }
    fun decode(bytes: ByteArray): List<StoredHealthEvent> {
        require(bytes.size in 8..MAX_BYTES)
        return DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            require(input.readInt() == VERSION) { "Unsupported health history version." }
            val count = input.readInt()
            require(count in 0..HealthHistoryPolicy.MAX_EVENTS)
            require(bytes.size == 8 + count * 30) { "Invalid health history length." }
            val result = List(count) {
                val kind = HealthKind.entries.getOrNull(input.readUnsignedByte()) ?: error("Unknown health category.")
                val status = HealthStatus.entries.getOrNull(input.readUnsignedByte()) ?: error("Unknown health state.")
                val first = input.readLong()
                val last = input.readLong()
                val repeats = input.readInt()
                val sessionToken = input.readLong()
                require(first > 0 && last >= first && repeats in 1..1_000_000)
                StoredHealthEvent(kind, status, first, last, repeats, sessionToken)
            }
            require(input.available() == 0) { "Unexpected trailing health history data." }
            result
        }
    }
}

/** All CSV values come from enums or numeric timestamps, so spreadsheet formulas cannot enter. */
object HealthHistoryCsv {
    fun encode(events: List<StoredHealthEvent>): String = buildString {
        append("first_utc,last_utc,category,state,count\r\n")
        events.forEach {
            append(Instant.ofEpochMilli(it.firstAt)).append(',')
            append(Instant.ofEpochMilli(it.lastAt)).append(',')
            append(it.kind.label).append(',').append(it.status.label).append(',').append(it.count).append("\r\n")
        }
    }
}
