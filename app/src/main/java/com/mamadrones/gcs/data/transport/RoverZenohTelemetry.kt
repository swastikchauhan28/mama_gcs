package com.mamadrones.gcs.data.transport

import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import org.json.JSONObject

/** Component values are cached reports from the bridge, without a source-health timestamp. */
data class RoverComponentReport(val values: Map<String, String>)

data class RoverZenohTelemetry(
    val base: RoverJsonTelemetry,
    val modeSource: String,
    val components: RoverComponentReport?,
)

object RoverZenohTelemetryParser {
    const val MAX_BYTES = 4096
    private val sources = setOf("init", "sbus_switch", "sbus_override", "tcp_remote",
        "zenoh_remote", "r12_t12_app", "r12_uart_json", "remote_service", "sbus")
    private val statuses = linkedMapOf(
        "overall" to setOf("OK", "DEGRADED", "FAULT"),
        "imu" to setOf("OK", "DISCONNECTED"),
        "gps" to setOf("RTK_FIXED", "RTK_FLOAT", "SINGLE_NO_RTK", "NO_FIX", "DISCONNECTED"),
        "sbus" to setOf("OK", "FAILSAFE", "DISCONNECTED"),
        "esp32" to setOf("OK", "DISCONNECTED"),
        "depth_cam" to setOf("OK", "DEGRADED", "DISCONNECTED"),
        "ekf" to setOf("OK", "DISCONNECTED"),
    )

    fun parse(payload: ByteArray): RoverZenohTelemetry? {
        if (payload.isEmpty() || payload.size > MAX_BYTES) return null
        return try {
            val json = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(payload)).toString()
            val base = RoverJsonTelemetryParser.parse(json) ?: return null
            val root = JSONObject(json)
            val source = root.opt("mode_source") as? String ?: return null
            if (source !in sources) return null
            val raw = root.opt("components") as? JSONObject ?: return null
            val components = if (raw.length() == 0) null else {
                if (raw.length() != statuses.size) return null
                val values = LinkedHashMap<String, String>(statuses.size)
                for ((name, allowed) in statuses) {
                    val value = raw.opt(name) as? String ?: return null
                    if (value !in allowed) return null
                    values[name] = value
                }
                RoverComponentReport(values)
            }
            RoverZenohTelemetry(base, source, components)
        } catch (_: Exception) {
            null
        }
    }
}

enum class RoverZenohAge { WAITING, FRESH, STALE, LOST }

/** Receipt age is local; the bridge's top-level timestamp can advance while components are cached. */
fun roverZenohAge(nowMs: Long, receivedMs: Long?): RoverZenohAge {
    if (receivedMs == null) return RoverZenohAge.WAITING
    val age = nowMs - receivedMs
    return when {
        age < 0 || age > 2500 -> RoverZenohAge.LOST
        age > 1000 -> RoverZenohAge.STALE
        else -> RoverZenohAge.FRESH
    }
}
