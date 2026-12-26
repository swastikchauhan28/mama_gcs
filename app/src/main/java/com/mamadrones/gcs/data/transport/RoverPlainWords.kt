package com.mamadrones.gcs.data.transport

/** Operator wording for rover values. Unknown values are shown as reported, never guessed. */
fun roverModeName(mode: Int): String = when (mode) {
    0 -> "Disarmed"
    1 -> "Manual"
    2 -> "Auto GPS + depth"
    3 -> "Auto depth"
    4 -> "Guided"
    255 -> "E-stop"
    else -> "Mode $mode"
}

fun roverRtkName(rtk: Int): String = when (rtk) {
    0 -> "No fix"
    1 -> "Single"
    2 -> "RTK float"
    3 -> "RTK fixed"
    else -> "Status $rtk"
}

fun roverOwnerName(owner: String?): String = when (owner) {
    "auto" -> "Automatic (remote or app)"
    "app_only" -> "App only"
    "r12_only" -> "Remote only"
    else -> "Not reported"
}

/** What last set the mode, as the rover reports it. */
fun roverSourceName(source: String): String = when (source) {
    "sbus", "sbus_switch" -> "Remote"
    "sbus_override", "sbus_takeover" -> "Remote (took over)"
    "zenoh_remote" -> "Network command (app)"
    "gcs_estop" -> "App E-stop"
    "esp32_watchdog" -> "Motor controller watchdog"
    "init" -> "Rover start-up"
    else -> roverWords(source)
}

fun roverComponentName(name: String): String = when (name) {
    "overall" -> "Rover overall"
    "imu" -> "Motion sensor (IMU)"
    "gps" -> "GPS receiver"
    "sbus" -> "Remote receiver (R12)"
    "esp32" -> "Motor controller (ESP32)"
    "depth_cam" -> "Depth camera"
    "ekf" -> "Position estimate (EKF)"
    else -> name
}

fun roverWords(value: String): String = when (value) {
    "OK" -> "OK"
    "RTK_FIXED" -> "RTK fixed"
    "RTK_FLOAT" -> "RTK float"
    "SINGLE_NO_RTK" -> "Fix without RTK"
    "NO_FIX" -> "No fix"
    else -> value.lowercase(java.util.Locale.ROOT).replace('_', ' ').replaceFirstChar(Char::uppercase)
}

/** The rover can give several reasons in one text. */
fun roverReasonList(reasons: String): String = reasons.split(", ").joinToString(transform = ::roverReasonWords)

/** `vel_mps` is not the real speed, so only the GPS measurement is shown, and a missing one is not zero. */
fun roverSpeedText(progress: RoverProgress?): String =
    progress?.gpsSpeedMps?.let { "%.2f m/s".format(java.util.Locale.ROOT, it) } ?: "--"

fun roverSetSpeedText(progress: RoverProgress?): String =
    progress?.speedSetMps?.let { "%.2f m/s".format(java.util.Locale.ROOT, it) } ?: "--"

/** Why the rover does not drive itself. Text the app does not know is shown as reported. */
fun roverReasonWords(reason: String): String = when (reason) {
    "estop" -> "emergency stop"
    "disarmed" -> "not armed"
    "not_in_auto_mode" -> "not in guided mode"
    "no_heading" -> "no heading yet"
    "no_position" -> "no GPS position"
    "calibrating" -> "calibration is running"
    "rtk_below_minimum" -> "GPS accuracy too low"
    "rtk_not_fixed" -> "GPS is not RTK fixed"
    "imu_stale" -> "motion sensor not updating"
    "depth_unhealthy" -> "depth camera not working"
    "no_safety_status" -> "no safety status on the rover"
    "navigator_not_running" -> "navigation software is not running"
    "operator" -> "stopped by the operator"
    "mode_changed" -> "the mode was changed"
    "off_path" -> "too far from the path"
    "restarted" -> "the rover was restarted"
    "arrived" -> "arrived"
    "not_moving" -> "the rover did not move"
    "not_straight" -> "the rover did not drive straight enough"
    "arbiter_start" -> "the rover's safety software restarted"
    else -> reason.replace('_', ' ')
}

/** What a reported fault means and what the operator can check. It never clears a fault. */
data class RoverFaultHelp(val title: String, val check: String)

/**
 * The app sends its keep-alive only while Drive is unlocked with app control, and the rover needs it only in the
 * self-driving modes (2 to 4). Outside them a reported APP_LINK_LOST is expected.
 */
fun roverFaultMatters(fault: String, mode: Int?): Boolean = fault != "APP_LINK_LOST" || mode in 2..4

fun roverFaultHelp(fault: String, mode: Int? = null): RoverFaultHelp = when (fault) {
    "ESTOP_ACTIVE" -> RoverFaultHelp("Emergency stop active",
        "Make sure the area is clear, then clear the stop on the Drive page or from the remote.")
    "SBUS_UNAVAILABLE" -> RoverFaultHelp("No signal from the remote",
        "Check that the remote is on and paired. Do not operate without a working remote E-stop.")
    "IMU_STALE" -> RoverFaultHelp("Motion sensor not updating",
        "Do not use automatic modes. Ask the rover builder to check the sensor.")
    "GPS_RTK_BELOW_THRESHOLD" -> RoverFaultHelp("GPS accuracy too low",
        "Move to open sky and check that NTRIP corrections are arriving.")
    "DEPTH_UNHEALTHY" -> RoverFaultHelp("Depth camera not working",
        "The rover cannot see obstacles. Do not use automatic modes that need the camera.")
    "ESP32_USB_LOST_LATCHED" -> RoverFaultHelp("Motor controller was disconnected",
        "Cut motor power and check the USB cable before you clear the stop.")
    "ESP32_DISCONNECTED" -> RoverFaultHelp("Motor controller not connected",
        "The rover cannot drive. Cut motor power and check the USB cable.")
    "APP_LINK_LOST" -> if (roverFaultMatters(fault, mode)) RoverFaultHelp("Rover lost contact with the app",
        "Check Wi-Fi and stay close to the router. See Link quality.")
    else RoverFaultHelp("App is not controlling the rover",
        "Normal unless Go to point or self-driving is running.")
    else -> RoverFaultHelp(roverWords(fault), "Ask the rover builder what this means.")
}
