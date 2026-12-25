package com.mamadrones.gcs.presentation.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** The phone's own compass. It is display only: never sent to the rover and never recorded. */
data class PhoneCompass(
    val available: Boolean = true,
    /** Where the top edge of the screen points, clockwise from magnetic north. Null until known. */
    val headingDeg: Double? = null,
    val flat: Boolean = true,
    /** Android reports the phone's magnetic sensor as unreliable or low. */
    val poor: Boolean = false,
)

/**
 * Heading of the top edge of the screen as the user sees it, so it is right in both landscape
 * directions. [matrix] is Android's 3x3 device-to-world matrix (rows east, north, up).
 */
internal fun phoneCompass(matrix: FloatArray, displayRotation: Int, poor: Boolean): PhoneCompass {
    // The device axis that points to the top of the screen for each display rotation.
    val (column, sign) = when (displayRotation) {
        Surface.ROTATION_90 -> 0 to 1
        Surface.ROTATION_180 -> 1 to -1
        Surface.ROTATION_270 -> 0 to -1
        else -> 1 to 1
    }
    val east = sign * matrix[column].toDouble()
    val north = sign * matrix[3 + column].toDouble()
    val heading = (Math.toDegrees(atan2(east, north)) + 360.0) % 360.0
    // How much the screen faces up. A steeply tilted phone gives a heading the user would misread.
    return PhoneCompass(headingDeg = heading, flat = matrix[8] >= FLAT_COSINE, poor = poor)
}

private const val FLAT_COSINE = 0.9f // About 25 degrees from level.

/** Listens only while the page is on screen. Needs no permission. */
@Composable
fun rememberPhoneCompass(): State<PhoneCompass> {
    val context = LocalContext.current
    val view = LocalView.current
    val owner = LocalLifecycleOwner.current
    val result = remember { mutableStateOf(PhoneCompass()) }
    DisposableEffect(context, view, owner) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotation = manager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val magnetic = manager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        if (manager == null || rotation == null) {
            result.value = PhoneCompass(available = false)
            return@DisposableEffect onDispose {}
        }
        val listener = object : SensorEventListener {
            private val matrix = FloatArray(9)
            private var poor = false
            override fun onSensorChanged(event: SensorEvent) {
                if (event.sensor.type != Sensor.TYPE_ROTATION_VECTOR) return
                SensorManager.getRotationMatrixFromVector(matrix, event.values)
                // Read each time: turning the phone end for end may not recreate the screen.
                result.value = phoneCompass(matrix, view.display?.rotation ?: Surface.ROTATION_0, poor)
            }
            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {
                if (sensor.type == Sensor.TYPE_MAGNETIC_FIELD) poor = accuracy < SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM
            }
        }
        fun listen() {
            manager.registerListener(listener, rotation, SensorManager.SENSOR_DELAY_UI)
            // Its accuracy is the one Android documents for the compass; its values are not used.
            magnetic?.let { manager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) listen()
            if (event == Lifecycle.Event.ON_PAUSE) {
                manager.unregisterListener(listener)
                result.value = PhoneCompass()
            }
        }
        // Adding the observer replays ON_RESUME when the page is already on screen.
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer); manager.unregisterListener(listener) }
    }
    return result
}

internal fun compassDirectionName(degrees: Double): String =
    listOf("North", "North-east", "East", "South-east", "South", "South-west", "West", "North-west")[
        (degrees / 45.0).roundToInt().mod(8)]

/** A compass card that turns under a fixed pointer, so the direction being faced is at the top. */
@Composable
fun CompassDial(label: String, headingDeg: Double?, missing: String, tag: String, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.titleSmall
    val ring = MaterialTheme.colorScheme.outlineVariant
    val text = MaterialTheme.colorScheme.onSurface
    val north = MaterialTheme.colorScheme.error
    val pointer = MaterialTheme.colorScheme.primary
    Column(modifier.semantics(mergeDescendants = true) {}.testTag(tag), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Canvas(Modifier.size(132.dp)) {
            val top = 12.dp.toPx()
            val radius = size.minDimension / 2 - top
            drawCircle(ring, radius, style = Stroke(2.dp.toPx()))
            val heading = headingDeg ?: return@Canvas
            fun at(bearing: Double, distance: Float): Offset {
                val angle = Math.toRadians(bearing - heading)
                return Offset(center.x + distance * sin(angle).toFloat(), center.y - distance * cos(angle).toFloat())
            }
            for (bearing in 0 until 360 step 30) drawLine(ring, at(bearing.toDouble(), radius),
                at(bearing.toDouble(), radius - 6.dp.toPx()), 2.dp.toPx())
            listOf("N", "E", "S", "W").forEachIndexed { index, letter ->
                val drawn = measurer.measure(letter, style)
                val place = at(index * 90.0, radius - 18.dp.toPx())
                drawText(drawn, if (index == 0) north else text,
                    Offset(place.x - drawn.size.width / 2f, place.y - drawn.size.height / 2f))
            }
            drawPath(Path().apply {
                moveTo(center.x, top + 2.dp.toPx()); lineTo(center.x - 8.dp.toPx(), 0f); lineTo(center.x + 8.dp.toPx(), 0f); close()
            }, pointer)
        }
        Text(headingDeg?.let { "%.0f° · %s".format(Locale.ROOT, it, compassDirectionName(it)) } ?: missing,
            style = MaterialTheme.typography.titleMedium)
    }
}
