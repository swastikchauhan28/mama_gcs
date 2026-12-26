package com.mamadrones.gcs.presentation.screens

import com.mamadrones.gcs.data.transport.*
import com.mamadrones.gcs.presentation.components.StatusItem
import com.mamadrones.gcs.presentation.components.StatusTone
import java.util.Locale

/** Rover state in operator words, from one fresh report. Display only; never use it as drive authority. */
internal object RoverStatus {
    fun link(state: RoverZenohUiState, nowMs: Long): StatusItem {
        val age = state.receivedAtMs?.let { nowMs - it }
        val (value, tone) = when {
            state.opening -> "Connecting" to StatusTone.CAUTION
            !state.sessionOpen -> "Not connected" to StatusTone.NEUTRAL
            else -> when (roverZenohAge(nowMs, state.receivedAtMs)) {
                RoverZenohAge.WAITING -> "Waiting for data" to StatusTone.CAUTION
                RoverZenohAge.FRESH -> "Live" to StatusTone.GOOD
                RoverZenohAge.STALE -> "Delayed" to StatusTone.CAUTION
                RoverZenohAge.LOST -> "No data" to StatusTone.BAD
            }
        }
        return StatusItem("link", "Rover link", value, tone, when {
            state.opening || !state.sessionOpen -> state.message
            age == null -> "Connected. No telemetry has arrived yet."
            else -> "Last message %.1f s ago.".format(Locale.ROOT, age.coerceAtLeast(0) / 1000.0)
        })
    }

    /** Readings for the Operate strip, most urgent first. */
    fun instruments(state: RoverZenohUiState, nowMs: Long): List<StatusItem> {
        val report = currentZenohReport(state, nowMs)
        return listOf(link(state, nowMs), mode(report), arming(report), gps(report), speed(report), faults(report))
    }

    fun mode(report: RoverZenohTelemetry?): StatusItem = item("mode", "Mode", report) {
        val stopped = it.base.estop || it.base.mode == 255
        StatusItem("mode", "Mode", if (stopped) "E-stop" else roverModeName(it.base.mode),
            if (stopped) StatusTone.BAD else StatusTone.NEUTRAL,
            "Control: ${roverOwnerName(it.controlOwner)}. Set by: ${roverSourceName(it.modeSource)}.")
    }

    fun arming(report: RoverZenohTelemetry?): StatusItem = item("arming", "Motors", report) {
        if (it.base.armed) StatusItem("arming", "Motors", "Armed", StatusTone.CAUTION, "The wheels can move at any time.")
        else StatusItem("arming", "Motors", "Disarmed", StatusTone.NEUTRAL,
            "Reported by the rover. This does not prove motor power is off.")
    }

    fun gps(report: RoverZenohTelemetry?): StatusItem = item("gps", "GPS", report) {
        val component = it.components?.values?.get("gps")
        when {
            component == "DISCONNECTED" -> StatusItem("gps", "GPS", "Disconnected", StatusTone.BAD, "Check the GPS cable on the rover.")
            it.base.rtk == 0 || component == "NO_FIX" -> StatusItem("gps", "GPS", "No fix", StatusTone.BAD, "Move the rover to open sky.")
            it.base.rtk == 1 -> StatusItem("gps", "GPS", "Single", StatusTone.CAUTION, "Position is rough. Start NTRIP corrections for RTK.")
            it.base.rtk == 2 -> StatusItem("gps", "GPS", "RTK float", StatusTone.CAUTION, "Corrections arrive. Not yet at full accuracy.")
            else -> StatusItem("gps", "GPS", "RTK fixed", StatusTone.GOOD, "Best accuracy the receiver reports.")
        }
    }

    fun speed(report: RoverZenohTelemetry?): StatusItem = item("speed", "Speed", report) {
        StatusItem("speed", "Speed", roverSpeedText(it.progress), StatusTone.NEUTRAL,
            "Measured by GPS. Self-driving speed is set to ${roverSetSpeedText(it.progress)}.")
    }

    fun faults(report: RoverZenohTelemetry?): StatusItem = item("faults", "Faults", report) {
        val count = it.base.faults.size
        StatusItem("faults", "Faults", if (count == 0) "None" else "$count active",
            when {
                it.base.estop || "ESP32_USB_LOST_LATCHED" in it.base.faults -> StatusTone.BAD
                count == 0 -> StatusTone.GOOD
                else -> StatusTone.CAUTION
            }, it.base.faults.joinToString("; ") { fault -> roverFaultHelp(fault, it.faultMode).title })
    }

    /** One card for each part the rover reports on. Battery is listed because its absence matters. */
    fun components(report: RoverZenohTelemetry?): List<StatusItem> {
        val values = report?.components?.values
        val parts = listOf("sbus", "esp32", "imu", "ekf", "depth_cam").map { name ->
            val value = values?.get(name)
            val tone = when (value) {
                null -> StatusTone.NEUTRAL
                "OK" -> StatusTone.GOOD
                "DEGRADED" -> StatusTone.CAUTION
                else -> StatusTone.BAD
            }
            StatusItem(name, roverComponentName(name), value?.let(::roverWords) ?: "Not reported", tone,
                if (tone == StatusTone.GOOD || value == null) "" else check(name))
        }
        return listOf(gps(report).copy(label = roverComponentName("gps"))) + parts +
            StatusItem("battery", "Battery", "Not reported", StatusTone.NEUTRAL,
                "The rover sends no battery reading. Check the battery by hand.")
    }

    private fun check(name: String) = when (name) {
        "sbus" -> "Check that the remote is on and paired. Do not operate without its E-stop."
        "esp32" -> "The rover cannot drive its motors. Cut motor power, then check the USB cable."
        "imu" -> "Do not use automatic modes. Ask the rover builder to check the sensor."
        "ekf" -> "The rover does not know its position well enough for automatic modes."
        "depth_cam" -> "The rover cannot see obstacles. Do not use modes that need the camera."
        else -> ""
    }

    private fun item(key: String, label: String, report: RoverZenohTelemetry?, live: (RoverZenohTelemetry) -> StatusItem) =
        if (report == null) StatusItem(key, label, "No data", StatusTone.NEUTRAL, "Connect to the rover to see this.") else live(report)
}
