package com.mamadrones.gcs.core.health

import com.mamadrones.gcs.domain.model.*

/** Display evidence only. No device I/O, persisted values, or hardware safety verdict. */
enum class ReadingAge { UNAVAILABLE, STALE, FRESH }
data class HealthReading(val title: String, val source: String, val age: ReadingAge,
    val ageSeconds: Long?, val rows: List<Pair<String, String>>, val issue: Boolean = false)
data class HealthEvent(val title: String, val firstAt: Long, val lastAt: Long, val count: Int = 1)
data class RobotHealthSnapshot(val readings: List<HealthReading> = emptyList(),
    val events: List<HealthEvent> = emptyList(), val dropped: Int = 0,
    val live: Boolean = false, val bytesPerSecond: Long? = null,
    val observations: List<HealthObservation> = emptyList())

/** One instance per activity. Sampling uses elapsed time; wall time only labels timeline events. */
class RobotHealthMonitor {
    private var session: List<Any?>? = null
    private var historySessionToken: Long = 0
    private var previous: Map<String, String> = emptyMap()
    private val events = ArrayDeque<HealthEvent>()
    private var dropped = 0
    private var lastSample: Pair<Long, Long>? = null
    private var lastWarningAt: Long? = null

    fun sample(v: VehicleState, now: Long, wall: Long): RobotHealthSnapshot {
        val observations = mutableListOf<HealthObservation>()
        val d = v.mavlinkDiagnostics
        val key = listOf(d.startedAtElapsedMillis, d.startedAtEpochMillis, d.linkKind, v.systemId, v.componentId)
        // Retain the completed session while disconnected; reset when another session/source appears.
        if (d.active && key != session) {
            session = key; historySessionToken = java.util.UUID.randomUUID().mostSignificantBits
            previous = emptyMap(); events.clear(); dropped = 0
            lastSample = null; lastWarningAt = null
        }
        fun age(at: Long?, limit: Long = 5_000): ReadingAge = when {
            at == null || at < 0 || at > now -> ReadingAge.UNAVAILABLE
            !v.connected || now - at > limit -> ReadingAge.STALE
            else -> ReadingAge.FRESH
        }
        fun seconds(at: Long?) = at?.takeIf { it in 0..now }?.let { (now - it) / 1_000 }
        val heartbeat = age(v.lastHeartbeatAtElapsedMillis)
        val live = v.connected && heartbeat == ReadingAge.FRESH
        fun measurementAge(at: Long?, limit: Long = 5_000): ReadingAge {
            val result = age(at, limit)
            return if (!live && result == ReadingAge.FRESH) ReadingAge.STALE else result
        }
        val old = lastSample
        val rate = if (d.active && old != null && now > old.first && d.receivedBytes >= old.second)
            ((d.receivedBytes - old.second).toDouble() * 1_000 / (now - old.first)).toLong() else null
        lastSample = if (d.active) now to d.receivedBytes else null
        val readings = mutableListOf(HealthReading("Connection", "Cube heartbeat / link bytes", heartbeat,
            seconds(v.lastHeartbeatAtElapsedMillis), listOf("Link" to if (live) "Receiving" else "Offline / waiting",
                "Input" to (rate?.let { "$it B/s" } ?: "Unavailable"))))
        fun number(n: Double?, unit: String) = n?.takeIf { it.isFinite() }
            ?.let { java.lang.String.format(java.util.Locale.ROOT, "%.1f %s", it, unit) } ?: "Unavailable"
        val packs = v.batteries.ifEmpty { listOf(v.battery) }
        packs.take(16).forEach { b ->
            val state = measurementAge(b.lastUpdatedAtElapsedMillis, BatteryEvidence.MAX_AGE_MILLIS)
            val charge = when (b.chargeState) {
                1 -> "Normal"; 2 -> "Low"; 3 -> "Critical"; 4 -> "Emergency"
                5 -> "Failed"; 6 -> "Unhealthy"; 7 -> "Charging"; else -> "Unavailable"
            }
            readings += HealthReading(b.batteryId?.let { "Battery $it" } ?: "Battery", "Cube battery report", state,
                seconds(b.lastUpdatedAtElapsedMillis), listOf("Charge" to (b.percentage?.let { "$it %" } ?: "Unavailable"),
                    "Voltage" to number(b.voltage, "V"), "Current" to number(b.currentAmps, "A"),
                    "Temperature" to number(b.temperatureCelsius, "°C"), "Reported state" to charge),
                state == ReadingAge.FRESH && b.chargeState in 2..6)
        }
        val s = v.systemStatus
        val sensorAge = measurementAge(s.lastUpdatedAtElapsedMillis)
        val failed = if (s.sensorsPresent != null && s.sensorsEnabled != null && s.sensorsHealthy != null)
            s.sensorsPresent and s.sensorsEnabled and s.sensorsHealthy.inv() else null
        readings += HealthReading("Sensors & software", "Cube system status", sensorAge,
            seconds(s.lastUpdatedAtElapsedMillis), listOf("Sensor faults" to (failed?.let {
                if (it == 0L) "None reported" else "${java.lang.Long.bitCount(it)} reported · mask 0x${it.toString(16)}"
            } ?: "Unavailable"), "CPU load" to number(s.cpuLoadPercent, "%"),
                "Communication errors" to (s.communicationErrors?.toString() ?: "Unavailable")),
            sensorAge == ReadingAge.FRESH && failed != null && failed != 0L)
        val gpsAge = measurementAge(v.gps.lastUpdatedAtElapsedMillis)
        readings += HealthReading("GPS / RTK", "Cube GPS report", gpsAge, seconds(v.gps.lastUpdatedAtElapsedMillis),
            listOf("Fix" to v.gps.fix.name.replace('_', ' '), "Satellites" to (v.gps.satellites?.toString() ?: "Unavailable"),
                "HDOP" to number(v.gps.hdop, "")), gpsAge == ReadingAge.FRESH && v.gps.fix == GpsFix.NO_FIX)
        val states = readings.associate { it.title to "${it.age.name.lowercase()}${if (it.issue) " · reported issue" else ""}" } +
            ("GPS fix" to if (gpsAge == ReadingAge.FRESH) v.gps.fix.name.replace('_', ' ') else gpsAge.name.lowercase())
        val chargeStates = readings.filter { it.title.startsWith("Battery") }.associate {
            "${it.title} state" to if (it.age == ReadingAge.FRESH) it.rows.last().second else it.age.name.lowercase()
        }
        val observedStates = states + chargeStates
        observedStates.forEach { (name, value) ->
            if (previous[name] != value && (previous.isNotEmpty() || live)) {
                add("$name: $value", wall)
                val kind = when {
                    name == "Connection" -> HealthKind.CONNECTION
                    name.startsWith("Battery") -> HealthKind.BATTERY
                    name.startsWith("GPS") -> HealthKind.GPS
                    else -> HealthKind.SENSORS
                }
                val status = HealthStatus.entries.firstOrNull { it.name.equals(value.replace(' ', '_'), true) }
                    ?: when {
                        value.contains("reported issue") -> HealthStatus.REPORTED_ISSUE
                        value.startsWith("fresh") -> HealthStatus.FRESH
                        value.startsWith("stale") -> HealthStatus.STALE
                        value.startsWith("unavailable") -> HealthStatus.UNAVAILABLE
                        else -> HealthStatus.CHANGED
                    }
                observations += HealthObservation(kind, status, wall, historySessionToken)
            }
        }
        previous = observedStates
        // Store only a fixed category/count, never remote text (which may contain private data).
        val warning = v.statusTexts.filter { it.severity in 0..4 }.maxByOrNull { it.receivedAtEpochMillis }
        if (live && warning != null && warning.receivedAtEpochMillis != lastWarningAt) {
            add("Cube warning reported · see Diagnostics", wall)
            observations += HealthObservation(HealthKind.CUBE_WARNING, HealthStatus.WARNING_REPORTED,
                wall, historySessionToken)
            lastWarningAt = warning.receivedAtEpochMillis
        }
        return RobotHealthSnapshot(readings, events.toList().asReversed(), dropped, live, rate, observations)
    }

    private fun add(title: String, wall: Long) {
        val last = events.lastOrNull()
        if (last?.title == title) {
            events.removeLast(); events.addLast(last.copy(lastAt = wall, count = (last.count + 1).coerceAtMost(1_000_000)))
        } else {
            if (events.size == 60) { events.removeFirst(); dropped = (dropped + 1).coerceAtMost(1_000_000) }
            events.addLast(HealthEvent(title, wall, wall))
        }
    }
}
