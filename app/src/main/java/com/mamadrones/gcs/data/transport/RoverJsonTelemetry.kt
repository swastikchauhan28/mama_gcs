package com.mamadrones.gcs.data.transport

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

/** Session-only rover report fields; transport validation does not grant vehicle authority. */
data class RoverJsonTelemetry(
    val sourceEpochSeconds: Double,
    val mode: Int,
    val armed: Boolean,
    val estop: Boolean,
    val faults: List<String>,
    val rtk: Int,
    val speedMps: Double,
    // Validated report coordinates. The bridge does not supply their own source age.
    val latitude: Double,
    val longitude: Double,
)

object RoverJsonTelemetryParser {
    internal val modes = setOf(0, 1, 2, 3, 4, 255)
    internal val faults = setOf("ESTOP_ACTIVE", "SBUS_UNAVAILABLE", "IMU_STALE",
        "GPS_RTK_BELOW_THRESHOLD", "DEPTH_UNHEALTHY", "ESP32_USB_LOST_LATCHED", "ESP32_DISCONNECTED",
        // The rover stopped hearing from the app. Rejecting this would hide why it stopped.
        "APP_LINK_LOST")

    fun parse(line: String): RoverJsonTelemetry? {
        return try {
            val json = JSONObject(line)
            val ts = json.opt("ts") as? Number ?: return null
            val mode = json.opt("mode") as? Number ?: return null
            val armed = json.opt("armed") as? Boolean ?: return null
            val estop = json.opt("estop") as? Boolean ?: return null
            val gps = json.opt("gps") as? JSONObject ?: return null
            val lat = gps.opt("lat") as? Number ?: return null
            val lon = gps.opt("lon") as? Number ?: return null
            val rtk = gps.opt("rtk") as? Number ?: return null
            val speed = json.opt("vel_mps") as? Number ?: return null
            val rawFaults = json.opt("faults") as? JSONArray ?: return null
            val faultNames = (0 until rawFaults.length()).map { rawFaults.opt(it) as? String ?: return null }
            val modeValue = mode.toInt()
            val rtkValue = rtk.toInt()
            if (!ts.toDouble().isFinite() || ts.toDouble() <= 0 ||
                mode.toDouble() != modeValue.toDouble() || modeValue !in modes ||
                rtk.toDouble() != rtkValue.toDouble() || rtkValue !in 0..3 ||
                !lat.toDouble().isFinite() || lat.toDouble() !in -90.0..90.0 ||
                !lon.toDouble().isFinite() || lon.toDouble() !in -180.0..180.0 ||
                // Signed: the rover reports a negative speed while reversing.
                !speed.toDouble().isFinite() || speed.toDouble() !in -100.0..100.0 ||
                faultNames.size > 16 || faultNames.any { it !in faults }) return null
            RoverJsonTelemetry(ts.toDouble(), modeValue, armed, estop, faultNames, rtkValue,
                // Standstill noise must not show as "-0.00 m/s".
                speed.toDouble().let { if (it > -0.005 && it <= 0.0) 0.0 else it }, lat.toDouble(), lon.toDouble())
        } catch (_: RuntimeException) {
            null
        } catch (_: org.json.JSONException) {
            null
        }
    }
}

/** Bytes are bounded before decoding, so a server cannot grow a line without limit. */
class RoverJsonLineFramer(private val maxBytes: Int = 4096) {
    private val bytes = ByteArrayOutputStream()

    fun offer(value: Int): String? {
        if (value != 10) {
            if (bytes.size() >= maxBytes) throw IOException("Telemetry line too long")
            bytes.write(value)
            return null
        }
        val raw = bytes.toByteArray()
        bytes.reset()
        val length = if (raw.lastOrNull() == 13.toByte()) raw.size - 1 else raw.size
        return try {
            StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(raw, 0, length)).toString()
        } catch (_: java.nio.charset.CharacterCodingException) {
            throw IOException("Invalid telemetry encoding")
        }
    }
}

/** Deliberately accepts local IPv4 literals only; DNS cannot redirect this receive-only probe. */
fun roverBridgeLocalHost(value: String): Boolean {
    val octets = value.split('.')
    if (octets.size != 4) return false
    for (part in octets) {
        if (part.isEmpty() || part.length > 3 ||
            (part.length > 1 && part[0] == '0') || part.any { it !in '0'..'9' }) return false
        if (part.toIntOrNull() !in 0..255) return false
    }
    val a = octets[0].toInt()
    val b = octets[1].toInt()
    return a == 10 || a == 127 || (a == 172 && b in 16..31) || (a == 192 && b == 168)
}
