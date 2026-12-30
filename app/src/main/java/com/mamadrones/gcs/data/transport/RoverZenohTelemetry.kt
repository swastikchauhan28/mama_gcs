package com.mamadrones.gcs.data.transport

import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import org.json.JSONArray
import org.json.JSONObject

/** Component values are cached reports from the bridge, without a source-health timestamp. */
data class RoverComponentReport(val values: Map<String, String>)

/** The rover's own report of its stored mission. A null part is missing or unreadable. */
data class RoverMissionReport(
    val id: String? = null,
    /** none, ready, running, paused, complete or aborted; other words are shown as reported. */
    val state: String? = null,
    val reason: String? = null,
    val waypoint: Int? = null,
    val total: Int? = null,
    val toWaypointM: Double? = null,
    val leftM: Double? = null,
)

/** The short straight drive that gives the rover its heading. */
data class RoverHeadingDrive(
    /** idle, running, done or failed; other words are shown as reported. */
    val state: String? = null,
    val reason: String? = null,
    val distanceM: Double? = null,
)

/**
 * What the rover says about the target or mission it drives itself. Every part is optional: older
 * rover software sends none of it, and unreadable parts must not hide telemetry.
 */
data class RoverProgress(
    val goalState: String? = null,
    val distanceM: Double? = null,
    /** Why the rover does not drive itself. `no_goal` is normal and left out. */
    val blockedBy: List<String> = emptyList(),
    /** Null when the rover's navigator is not running. */
    val mission: RoverMissionReport? = null,
    /** The chosen self-driving speed. */
    val speedSetMps: Double? = null,
    /** The real speed measured by GPS. Null when GPS has none, which is not the same as standing still. */
    val gpsSpeedMps: Double? = null,
    val headingSource: String? = null,
    val headingDrive: RoverHeadingDrive? = null,
    /** The rover's own word that its heading may be used. Null when the rover software does not say. */
    val headingReady: Boolean? = null,
) {
    /**
     * A finished heading drive is not enough, because a compass calibration afterwards deletes the
     * heading. Rover software without `heading_ready` has a usable heading only from the GPS track.
     */
    val headingUsable: Boolean get() = headingReady ?: (headingSource == GPS_HEADING)

    private companion object { const val GPS_HEADING = "gps_cog+gyro" }
}

data class RoverZenohTelemetry(
    val base: RoverJsonTelemetry,
    val modeSource: String,
    val components: RoverComponentReport?,
    /** `auto`, `app_only` or `r12_only`; null when missing or unrecognized, which keeps control locked. */
    val controlOwner: String? = null,
    /** The self-driving mode the rover was in when it lost the app, kept while the fault lasts. */
    val appLostInMode: Int? = null,
    /** Null when the rover software has no calibration support, or its report cannot be read. */
    val calibration: RoverCalibrationReport? = null,
    /** The heading the rover steers by, clockwise from north; null when the rover has none now. */
    val headingDeg: Double? = null,
    /** Null when the rover software reports none of these fields. */
    val progress: RoverProgress? = null,
) {
    /**
     * The mode to judge faults by. A lost app disarms the rover, which then reports mode 0.
     * The rover does not need the app while only the remote has control.
     */
    val faultMode: Int get() = if (controlOwner == "r12_only") 0 else appLostInMode ?: base.mode

    /** Remembers a loss only when the fault first appears during self-driving. */
    fun following(previous: RoverZenohTelemetry?): RoverZenohTelemetry = when {
        "APP_LINK_LOST" !in base.faults || previous == null -> this
        "APP_LINK_LOST" in previous.base.faults -> copy(appLostInMode = previous.appLostInMode)
        else -> copy(appLostInMode = listOf(previous.base.mode, base.mode).firstOrNull { it in 2..4 })
    }
}

object RoverZenohTelemetryParser {
    const val MAX_BYTES = 4096

    /** Field name confirmed by the rover builder on 2026-12-23. Older rover software omits it. */
    const val CONTROL_OWNER_FIELD = "control_owner"
    private val owners = setOf("auto", "app_only", "r12_only")
    private val statuses = linkedMapOf(
        "overall" to setOf("OK", "DEGRADED", "FAULT"),
        "imu" to setOf("OK", "DISCONNECTED"),
        "gps" to setOf("RTK_FIXED", "RTK_FLOAT", "SINGLE_NO_RTK", "NO_FIX", "DISCONNECTED"),
        "sbus" to setOf("OK", "FAILSAFE", "DISCONNECTED"),
        "esp32" to setOf("OK", "DISCONNECTED"),
        "depth_cam" to setOf("OK", "DEGRADED", "DISCONNECTED"),
        "ekf" to setOf("OK", "DISCONNECTED"),
    )

    /** Reported since the rover's mission software of 2026-12-25. */
    private val progressFields = setOf("mission", "blocked_by", "goal_state", "dist_m", "speed_set_mps", "gps_speed_mps",
        "heading_source", "heading_drive", "heading_ready")
    private val knownFields = setOf("ts", "mode", "armed", "estop", "faults", "gps", "vel_mps", "mode_source", "components",
        CONTROL_OWNER_FIELD, "calibration", "heading_deg", "imu_heading_deg") + progressFields
    /** Older rover software omits these. */
    private val optionalFields = setOf(CONTROL_OWNER_FIELD, "calibration", "heading_deg", "imu_heading_deg") + progressFields
    private val fieldName = Regex("[A-Za-z0-9_]{1,40}")

    // `mode_source` is only displayed, so any plain word is accepted. A fixed list hid all telemetry
    // once the rover reported `gcs_estop`, exactly when the E-stop needed confirming.
    private fun isSource(value: Any?) = value is String && fieldName.matches(value)

    /**
     * Names of fields this app does not know, to help identify the control-owner field. A value is
     * shown only when it is a control-owner word, so coordinates and secrets cannot appear.
     * Display only: the result never sets the owner or unlocks anything.
     */
    fun unknownFields(payload: ByteArray): String? {
        if (payload.isEmpty() || payload.size > MAX_BYTES) return null
        return try {
            val root = JSONObject(String(payload, StandardCharsets.UTF_8))
            val found = mutableListOf<String>()
            fun describe(path: String, value: Any?) {
                val word = (value as? String)?.takeIf { it.lowercase(java.util.Locale.ROOT) in owners }
                found += if (word == null) path else "$path = $word"
            }
            for (name in root.keys().asSequence().filter(fieldName::matches).sorted()) {
                val value = root.opt(name)
                val known = when (name) {
                    "components" -> statuses.keys
                    "calibration" -> setOf("sensor", "state", "accuracy", "accel_accuracy", "accel")
                    else -> setOf("lat", "lon", "rtk")
                }
                if (name !in knownFields) describe(name, value)
                if (value is JSONObject && name != "mission" && name != "heading_drive") value.keys().asSequence().filter(fieldName::matches).sorted()
                    .filter { name !in knownFields || it !in known }.forEach { describe("$name.$it", value.opt(it)) }
            }
            found.take(24).joinToString().ifEmpty { null }
        } catch (_: Exception) { null }
    }

    /**
     * Why [parse] refused a message, for display only; it never makes a message acceptable. Only short
     * status words and the mode number are quoted, so coordinates and secrets cannot appear.
     */
    fun rejectReason(payload: ByteArray): String {
        if (payload.isEmpty() || payload.size > MAX_BYTES) return "message size ${payload.size} bytes"
        return try {
            val root = JSONObject(String(payload, StandardCharsets.UTF_8))
            fun word(value: Any?) = (value as? String)?.takeIf(fieldName::matches) ?: "missing or not a plain word"
            val found = mutableListOf<String>()
            for (name in knownFields) if (name !in optionalFields && !root.has(name)) found += "$name is missing"
            val mode = root.opt("mode") as? Number
            if (mode == null || mode.toInt() !in RoverJsonTelemetryParser.modes) found += "mode = ${mode?.toInt()}"
            if (!isSource(root.opt("mode_source"))) found += "mode_source = ${word(root.opt("mode_source"))}"
            root.optJSONArray("faults")?.let { list ->
                for (i in 0 until list.length()) if (list.opt(i) !in RoverJsonTelemetryParser.faults)
                    found += "fault = ${word(list.opt(i))}"
            }
            root.optJSONObject("components")?.takeIf { it.length() > 0 }?.let { raw ->
                for ((name, allowed) in statuses) if (raw.opt(name) !in allowed)
                    found += "components.$name = ${word(raw.opt(name))}"
                for (name in raw.keys()) if (name !in statuses) found += "extra component ${word(name)}"
            }
            found.take(12).joinToString().ifEmpty { "a number is missing, out of range, or the time did not advance" }
        } catch (_: Exception) { "not valid JSON" }
    }

    /** Like the owner, an unreadable report disables calibration but must not hide telemetry. */
    private fun calibration(raw: JSONObject?): RoverCalibrationReport? {
        if (raw == null || raw.opt("sensor") != "compass") return null
        val phase = when (raw.opt("state")) {
            "idle" -> RoverCalibrationPhase.IDLE
            "running" -> RoverCalibrationPhase.RUNNING
            "saving" -> RoverCalibrationPhase.SAVING
            "saved" -> RoverCalibrationPhase.SAVED
            "failed" -> RoverCalibrationPhase.FAILED
            else -> return null
        }
        fun level(name: String): Int? {
            val value = (raw.opt(name) as? Number)?.toDouble()
            return (0..3).firstOrNull { it.toDouble() == value }
        }
        val accel = raw.optJSONArray("accel")?.takeIf { it.length() == 3 }
            ?.let { list -> (0..2).mapNotNull { (list.opt(it) as? Number)?.toDouble()?.takeIf(Double::isFinite) } }
            ?.takeIf { it.size == 3 }
        return RoverCalibrationReport(phase, level("accuracy"), level("accel_accuracy"), accel)
    }

    private val reportedText = Regex("[A-Za-z0-9 _.,:;()'/=<>+-]{1,160}")

    private fun progress(root: JSONObject): RoverProgress? {
        if (progressFields.none(root::has)) return null
        fun text(value: Any?) = (value as? String)?.trim()?.takeIf(reportedText::matches)
        fun metres(value: Any?) = (value as? Number)?.toDouble()?.takeIf { it.isFinite() && it >= 0 }
        val blocked = when (val value = root.opt("blocked_by")) {
            is String -> listOf(value)
            is JSONArray -> (0 until minOf(value.length(), 16)).map(value::opt)
            else -> emptyList()
        }.filterNot { it is String && (it.isBlank() || it == "none" || it == "no_goal") }
            // An unreadable reason is still a reason.
            .map { text(it) ?: "a reason the app cannot show" }
        val mission = root.optJSONObject("mission")?.let { raw ->
            fun count(name: String) = (raw.opt(name) as? Number)?.toDouble()
                ?.takeIf { it in 0.0..100_000.0 && it == it.toInt().toDouble() }?.toInt()
            RoverMissionReport(text(raw.opt("id")), text(raw.opt("state")), text(raw.opt("reason")),
                count("wp"), count("total"), metres(raw.opt("dist_to_wp_m")), metres(raw.opt("dist_left_m")))
        }
        return RoverProgress((root.opt("goal_state") as? String)?.takeIf(fieldName::matches),
            metres(root.opt("dist_m")), blocked, mission, metres(root.opt("speed_set_mps")),
            metres(root.opt("gps_speed_mps")), text(root.opt("heading_source")),
            root.optJSONObject("heading_drive")?.let {
                RoverHeadingDrive(text(it.opt("state")), text(it.opt("reason")), metres(it.opt("dist_m")))
            }, root.opt("heading_ready") as? Boolean)
    }

    fun parse(payload: ByteArray, ownerField: String = CONTROL_OWNER_FIELD): RoverZenohTelemetry? {
        if (payload.isEmpty() || payload.size > MAX_BYTES) return null
        return try {
            val json = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(payload)).toString()
            val base = RoverJsonTelemetryParser.parse(json) ?: return null
            val root = JSONObject(json)
            val source = root.opt("mode_source") as? String ?: return null
            if (!isSource(source)) return null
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
            // An unknown owner blocks control but must not hide otherwise valid telemetry.
            val owner = (root.opt(ownerField) as? String)?.takeIf { it in owners }
            RoverZenohTelemetry(base, source, components, owner,
                calibration = calibration(root.optJSONObject("calibration")),
                // The rover may set its heading from a gyro, so the sensor's own value need not start at
                // north. That value is used only for rover software without `heading_deg`; an empty
                // `heading_deg` means that the rover has no heading yet.
                headingDeg = (root.opt(if (root.has("heading_deg")) "heading_deg" else "imu_heading_deg") as? Number)
                    ?.toDouble()?.takeIf { it in 0.0..360.0 },
                progress = progress(root))
        } catch (_: Exception) {
            null
        }
    }
}

/** One reply on `rover/v1/ack`. A reply is receipt only; telemetry still decides every state. */
data class RoverCommandReply(val requestId: String, val command: String, val ok: Boolean, val reason: String,
    /** Set only by a reply to `mission` `get`. */
    val plan: RoverMissionPlan? = null,
    /** Set only by a reply to `set_speed`: the speed the rover accepted. */
    val speedMps: Double? = null)

/** The mission stored on the rover, as far as the app must check it. */
data class RoverMissionPlan(val id: String, val points: Int, val speedMps: Double?)

object RoverCommandReplyParser {
    /** A stored plan of 500 waypoints takes about 18 KB. */
    const val MAX_BYTES = 65_536
    const val UNAUTHORIZED = "unauthorized"
    private val plainText = Regex("[^A-Za-z0-9 _.,:;()'/=<>+-]")

    fun parse(payload: ByteArray): RoverCommandReply? {
        if (payload.isEmpty() || payload.size > MAX_BYTES) return null
        return try {
            val root = JSONObject(String(payload, StandardCharsets.UTF_8))
            // A wrong token is answered without a command name, and perhaps without the request ID.
            val unauthorized = root.opt("error") == UNAUTHORIZED
            val id = root.opt("req_id") as? String ?: if (unauthorized) "" else return null
            val command = root.opt("ack") as? String ?: if (unauthorized) "request" else return null
            val ok = root.opt("ok") as? Boolean ?: return null
            val text = listOf("msg", "error", "reason").mapNotNull { root.opt(it) as? String }.joinToString(": ")
            RoverCommandReply(id.take(64), command.replace(plainText, "").take(32), ok,
                text.replace(plainText, " ").trim().take(160).ifEmpty { "no reason given" }, plan(root.optJSONObject("plan")),
                (root.opt("speed") as? Number)?.toDouble()?.takeIf(Double::isFinite))
        } catch (_: Exception) { null }
    }

    private fun plan(raw: JSONObject?): RoverMissionPlan? {
        val id = (raw?.opt("id") as? String)?.takeIf { it.isNotEmpty() && it.length <= 80 } ?: return null
        val points = raw.optJSONArray("waypoints")?.length() ?: return null
        return RoverMissionPlan(id, points, (raw.opt("speed") as? Number)?.toDouble())
    }
}

/**
 * Orders messages by the rover's own timestamp. One wrong future time, or a rover clock set backwards,
 * must not block every later message: a steadily advancing run is adopted after [RESYNC_MS]. That is
 * longer than the freshness limit, so bench control has always locked before the new times are used.
 */
internal class RoverSourceClock {
    private var last: Double? = null
    private var candidate: Double? = null
    private var candidateSinceMs = 0L

    fun accept(sourceSeconds: Double, nowMs: Long): Boolean {
        val newest = last
        if (newest != null && sourceSeconds <= newest) {
            val previous = candidate
            candidate = sourceSeconds
            if (previous == null || sourceSeconds <= previous) {
                candidateSinceMs = nowMs
                return false
            }
            if (nowMs - candidateSinceMs < RESYNC_MS) return false
        }
        last = sourceSeconds
        candidate = null
        return true
    }

    companion object { const val RESYNC_MS = 3_000L }
}

enum class RoverZenohAge { WAITING, FRESH, STALE, LOST }

/** Receipt age is local; the bridge's top-level timestamp can advance while components are cached. */
fun roverZenohAge(nowMs: Long, receivedMs: Long?): RoverZenohAge {
    if (receivedMs == null) return RoverZenohAge.WAITING
    val age = nowMs - receivedMs
    return when {
        age < 0 || age > 2000 -> RoverZenohAge.LOST
        age > 1000 -> RoverZenohAge.STALE
        else -> RoverZenohAge.FRESH
    }
}
