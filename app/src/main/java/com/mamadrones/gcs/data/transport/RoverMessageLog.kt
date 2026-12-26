package com.mamadrones.gcs.data.transport

import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import org.json.JSONArray
import org.json.JSONObject

/** One value inside a received message. [number] is set only for numeric values. */
data class RoverMessageField(val path: String, val text: String, val number: Double? = null)

/** Counters for one topic since the current connection opened. */
data class RoverTopicStats(
    val topic: String,
    val received: Long = 0,
    val rejected: Long = 0,
    val lastAtMs: Long? = null,
    val lastBytes: Int = 0,
    val perSecond: Double = 0.0,
    val fields: List<RoverMessageField> = emptyList(),
)

/** Numeric values from one accepted telemetry message. Coordinates are left out. */
data class RoverSample(val atMs: Long, val gapMs: Long?, val values: Map<String, Double>)

enum class RoverEventLevel { INFO, WARNING, ALERT }

data class RoverEvent(val id: Long, val wallClockMs: Long, val level: RoverEventLevel, val text: String)

data class RoverLogSnapshot(
    val topics: List<RoverTopicStats> = emptyList(),
    val samples: List<RoverSample> = emptyList(),
    /** Newest first. */
    val events: List<RoverEvent> = emptyList(),
    val longestGapMs: Long = 0,
    /** Gaps longer than the time after which the app treats telemetry as stale. */
    val staleGaps: Long = 0,
    /** Numbers skipped in the rover's own message counter; null when it sends no counter. */
    val skipped: Long? = null,
)

/**
 * Display-only record of what the open rover connection received. It is bounded, stays in memory,
 * opens no connection and never decides whether a command may be sent.
 */
class RoverMessageLog(private val wallClock: () -> Long = System::currentTimeMillis) {
    private val topics = LinkedHashMap<String, Topic>()
    private val samples = ArrayDeque<RoverSample>()
    private val events = ArrayDeque<RoverEvent>()
    private var nextEventId = 0L
    private var previous: RoverZenohTelemetry? = null
    private var lastAcceptedAtMs: Long? = null
    private var longestGapMs = 0L
    private var staleGaps = 0L
    private var lastSequence: Double? = null
    private var skipped: Long? = null
    private var rejecting: String? = null

    private class Topic(val name: String) {
        var stats = RoverTopicStats(name)
        val arrivals = ArrayDeque<Long>()
    }

    /** Clears counters and charts from the last connection. Events stay until the operator clears them. */
    @Synchronized
    fun opened() {
        topics.clear()
        samples.clear()
        previous = null
        lastAcceptedAtMs = null
        longestGapMs = 0
        staleGaps = 0
        lastSequence = null
        skipped = null
        rejecting = null
        event(RoverEventLevel.INFO, "Connected to the rover")
    }

    @Synchronized
    fun closed(reason: String) {
        previous = null
        lastAcceptedAtMs = null
        event(RoverEventLevel.WARNING, "Connection ended: $reason")
    }

    @Synchronized
    fun accepted(topic: String, bytes: Int, fields: List<RoverMessageField>, report: RoverZenohTelemetry, nowMs: Long) {
        count(topic, bytes, fields, nowMs)
        val gap = lastAcceptedAtMs?.let { nowMs - it }
        lastAcceptedAtMs = nowMs
        if (gap != null) {
            longestGapMs = maxOf(longestGapMs, gap)
            if (gap > STALE_MS) {
                staleGaps++
                event(RoverEventLevel.WARNING,
                    "No valid telemetry for %.1f s".format(Locale.ROOT, gap / 1000.0))
            }
        }
        val values = fields.filter { it.number != null && it.path !in COORDINATES }
            .take(MAX_SERIES).associate { it.path to requireNotNull(it.number) }
        values["seq"]?.let { sequence ->
            val step = lastSequence?.let { sequence - it }
            // A restart makes the counter jump backwards; that is not a loss.
            skipped = (skipped ?: 0) + (step?.takeIf { it > 1 && it < 10_000 }?.toLong()?.minus(1) ?: 0)
            lastSequence = sequence
        }
        samples.addLast(RoverSample(nowMs, gap, values))
        while (samples.size > MAX_SAMPLES) samples.removeFirst()
        rejecting = null
        describeChanges(previous, report)
        previous = report
    }

    @Synchronized
    fun rejected(topic: String, bytes: Int, fields: List<RoverMessageField>, reason: String, nowMs: Long) {
        count(topic, bytes, fields, nowMs, rejected = true)
        // One entry per run of the same problem; a 5 Hz stream would otherwise flush the log.
        if (rejecting != reason) event(RoverEventLevel.WARNING, "Rover message rejected: $reason")
        rejecting = reason
    }

    /** [reason] is null when the reply belongs to someone else's request, whose text may be private. */
    @Synchronized
    fun reply(topic: String, bytes: Int, reply: RoverCommandReply, reason: String?, nowMs: Long) {
        count(topic, bytes, listOf(
            RoverMessageField("ack", reply.command),
            RoverMessageField("ok", reply.ok.toString()),
            RoverMessageField("reason", reason ?: "not shown: reply to another request"),
        ), nowMs)
        if (reason != null && !reply.ok) event(RoverEventLevel.WARNING, "Rover refused ${reply.command}: $reason")
    }

    @Synchronized
    fun clearEvents() = events.clear()

    @Synchronized
    fun snapshot() = RoverLogSnapshot(topics.values.map { it.stats }, samples.toList(),
        events.reversed(), longestGapMs, staleGaps, skipped)

    private fun count(name: String, bytes: Int, fields: List<RoverMessageField>, nowMs: Long, rejected: Boolean = false) {
        val topic = topics.getOrPut(name) { Topic(name) }
        topic.arrivals.addLast(nowMs)
        while (topic.arrivals.size > 2 && nowMs - topic.arrivals.first() > RATE_WINDOW_MS) topic.arrivals.removeFirst()
        val span = nowMs - topic.arrivals.first()
        topic.stats = topic.stats.copy(
            received = topic.stats.received + 1,
            rejected = topic.stats.rejected + if (rejected) 1 else 0,
            lastAtMs = nowMs, lastBytes = bytes, fields = fields,
            perSecond = if (span > 0) (topic.arrivals.size - 1) * 1000.0 / span else 0.0,
        )
    }

    private fun describeChanges(old: RoverZenohTelemetry?, new: RoverZenohTelemetry) {
        val was = old?.base
        val now = new.base
        // A stop comes first so that it is never pushed below the changes it causes.
        if (now.estop != (was?.estop ?: false)) event(
            if (now.estop) RoverEventLevel.ALERT else RoverEventLevel.INFO,
            if (now.estop) "Emergency stop is active" else "Emergency stop cleared")
        if (was == null || now.mode != was.mode) event(RoverEventLevel.INFO, "Mode: ${roverModeName(now.mode)}")
        if (was == null || now.armed != was.armed) event(
            if (now.armed) RoverEventLevel.WARNING else RoverEventLevel.INFO,
            if (now.armed) "Rover armed" else "Rover disarmed")
        val before = was?.faults.orEmpty()
        (now.faults - before.toSet()).forEach { event(RoverEventLevel.WARNING, "Fault: ${roverFaultHelp(it, new.faultMode).title}") }
        (before - now.faults.toSet()).forEach { event(RoverEventLevel.INFO, "Fault cleared: ${roverFaultHelp(it, new.faultMode).title}") }
        if (was == null || now.rtk != was.rtk) event(RoverEventLevel.INFO, "GPS: ${roverRtkName(now.rtk)}")
        if (new.controlOwner != old?.controlOwner)
            event(RoverEventLevel.INFO, "Control: ${roverOwnerName(new.controlOwner)}")
        val progress = new.progress
        if (progress?.goalState != null && progress.goalState != "none" && progress.goalState != old?.progress?.goalState)
            event(RoverEventLevel.INFO, "Target: ${roverWords(progress.goalState)}")
        if (progress != null && progress.blockedBy != old?.progress?.blockedBy.orEmpty()) event(
            if (progress.blockedBy.isEmpty()) RoverEventLevel.INFO else RoverEventLevel.WARNING,
            if (progress.blockedBy.isEmpty()) "Self-driving is no longer blocked"
            else "Self-driving is blocked: ${progress.blockedBy.joinToString(transform = ::roverReasonWords)}")
        val heading = progress?.headingDrive
        if (heading?.state != null && heading.state != "idle" && heading != old?.progress?.headingDrive
                ?.copy(distanceM = heading.distanceM)) event(
            if (heading.state == "done") RoverEventLevel.INFO else RoverEventLevel.WARNING,
            "Heading drive ${roverReasonWords(heading.state)}" +
                heading.reason?.let { ": ${roverReasonList(it)}" }.orEmpty())
        val mission = progress?.mission
        if (mission?.state != null && mission.state != "none" && (mission.state != old?.progress?.mission?.state ||
                mission.reason != old.progress.mission.reason)) event(
            if (mission.state == "paused") RoverEventLevel.WARNING else RoverEventLevel.INFO,
            "Mission ${roverReasonWords(mission.state)}" +
                mission.reason?.takeIf { it.isNotEmpty() }?.let { ": ${roverReasonWords(it)}" }.orEmpty())
        new.components?.values?.forEach { (name, value) ->
            val last = old?.components?.values?.get(name)
            if (name != "overall" && name != "gps" && last != null && last != value) event(
                if (value == "OK") RoverEventLevel.INFO else RoverEventLevel.WARNING,
                "${roverComponentName(name)}: ${roverWords(value)}")
        }
    }

    private fun event(level: RoverEventLevel, text: String) {
        events.addLast(RoverEvent(nextEventId++, wallClock(), level, text))
        while (events.size > MAX_EVENTS) events.removeFirst()
    }

    companion object {
        const val STALE_MS = 1_000L
        const val MAX_SAMPLES = 300
        const val MAX_EVENTS = 200
        private const val MAX_SERIES = 24
        private const val RATE_WINDOW_MS = 5_000L
        private val COORDINATES = setOf("gps.lat", "gps.lon", "ts")
    }
}

/** Lists every field of one telemetry message for display, including fields this app does not use. */
object RoverMessageFields {
    private const val MAX_FIELDS = 64
    private const val MAX_DEPTH = 3
    private val fieldName = Regex("[A-Za-z0-9_]{1,40}")
    private val plainText = Regex("[A-Za-z0-9 _.,:;()/=<>+-]{0,80}")
    /** Text is shown only for these fields, so that an unexpected secret cannot appear. */
    private val readable = setOf("mode_source", "control_owner", "mode_reason", "last_req_id", "faults",
        "calibration.sensor", "calibration.state",
        "goal_state", "blocked_by", "mission.id", "mission.state", "mission.reason", "mission.on_link_loss",
        "heading_source", "heading_drive.state", "heading_drive.reason")

    fun of(payload: ByteArray): List<RoverMessageField> {
        if (payload.isEmpty() || payload.size > RoverZenohTelemetryParser.MAX_BYTES) return emptyList()
        return try {
            mutableListOf<RoverMessageField>().also { add(JSONObject(String(payload, Charsets.UTF_8)), "", 1, it) }
        } catch (_: Exception) { emptyList() }
    }

    private fun add(source: JSONObject, prefix: String, depth: Int, into: MutableList<RoverMessageField>) {
        for (name in source.keys().asSequence().filter(fieldName::matches).sorted()) {
            if (into.size >= MAX_FIELDS) return
            val path = prefix + name
            when (val value = source.opt(name)) {
                is JSONObject -> if (depth < MAX_DEPTH) add(value, "$path.", depth + 1, into)
                    else into += RoverMessageField(path, "${value.length()} fields")
                is JSONArray -> into += RoverMessageField(path, list(path, value))
                is Boolean -> into += RoverMessageField(path, value.toString())
                is Number -> into += RoverMessageField(path, numberText(path, value),
                    value.toDouble().takeIf(Double::isFinite))
                is String -> into += RoverMessageField(path, text(path, value))
                else -> into += RoverMessageField(path, "empty")
            }
        }
    }

    /** Plain digits instead of 1.7E9, and a clock time next to the rover's own timestamp. */
    internal fun numberText(path: String, value: Number, zone: TimeZone = TimeZone.getDefault()): String {
        val number = value.toDouble()
        // Extreme values keep the short form; written out they would fill the screen.
        if (!number.isFinite() || (number != 0.0 && abs(number) !in 1e-9..1e15)) return value.toString()
        val plain = BigDecimal(value.toString()).toPlainString()
        if (path != "ts" || number !in 1e9..1e10) return plain
        val clock = SimpleDateFormat("HH:mm:ss", Locale.ROOT).apply { timeZone = zone }.format(Date((number * 1000).toLong()))
        return "$clock ($plain)"
    }

    private fun list(path: String, value: JSONArray): String {
        if (value.length() == 0) return "none"
        if (path !in readable || value.length() > 16) return "${value.length()} items"
        return (0 until value.length()).joinToString { text(path, value.opt(it) as? String ?: "?") }
    }

    private fun text(path: String, value: String) =
        if ((path in readable || path.startsWith("components.")) && plainText.matches(value)) value.ifEmpty { "empty" }
        else "hidden text, ${value.length} characters"
}
