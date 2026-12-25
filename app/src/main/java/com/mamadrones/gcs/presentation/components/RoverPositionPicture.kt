package com.mamadrones.gcs.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.mamadrones.gcs.data.transport.CalibrationStep

/**
 * The rover in one calibration position above the ground line. The side view has the nose on the
 * right and marked; the two "on its side" steps are seen from behind, with left and right marked.
 */
@Composable
fun RoverPositionPicture(step: CalibrationStep, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelMedium
    val body = MaterialTheme.colorScheme.secondary
    val wheel = MaterialTheme.colorScheme.onSurfaceVariant
    val nose = MaterialTheme.colorScheme.primary
    val ground = MaterialTheme.colorScheme.outline
    val text = MaterialTheme.colorScheme.onSurface
    val fromBehind = step == CalibrationStep.LEFT_SIDE || step == CalibrationStep.RIGHT_SIDE
    val turn = when (step) {
        CalibrationStep.LEFT_SIDE, CalibrationStep.NOSE_UP -> -90f
        CalibrationStep.RIGHT_SIDE, CalibrationStep.NOSE_DOWN -> 90f
        CalibrationStep.ON_BACK -> 180f
        else -> 0f
    }
    Canvas(modifier.size(168.dp).semantics { contentDescription = "Picture of the rover: ${step.label}" }) {
        val u = size.width / 168f
        val middle = Offset(size.width / 2, size.height / 2 - 6 * u)
        val half = (if (fromBehind) 34 else 46) * u
        rotate(turn, middle) {
            drawRoundRect(body, Offset(middle.x - half, middle.y - 18 * u), Size(half * 2, 28 * u), CornerRadius(5 * u))
            if (fromBehind) for (x in listOf(-half - 4 * u, half - 8 * u))
                drawRoundRect(wheel, Offset(middle.x + x, middle.y + 2 * u), Size(12 * u, 26 * u), CornerRadius(3 * u))
            else {
                for (x in listOf(-28f, 28f)) drawCircle(wheel, 13 * u, Offset(middle.x + x * u, middle.y + 15 * u))
                drawPath(Path().apply {
                    moveTo(middle.x + half + 16 * u, middle.y - 4 * u)
                    lineTo(middle.x + half + 2 * u, middle.y - 14 * u); lineTo(middle.x + half + 2 * u, middle.y + 6 * u); close()
                }, nose)
            }
        }
        // The lowest point of the drawn rover in this position.
        val lowest = when (step) {
            CalibrationStep.LEVEL -> 28f
            CalibrationStep.ON_BACK -> 18f
            CalibrationStep.NOSE_DOWN -> 62f
            CalibrationStep.NOSE_UP -> 46f
            else -> 38f
        }
        drawLine(ground, Offset(0f, middle.y + lowest * u), Offset(size.width, middle.y + lowest * u), 2 * u)
        fun label(value: String, x: Float, y: Float) {
            val drawn = measurer.measure(value, style)
            drawText(drawn, text, Offset(middle.x + x * u - drawn.size.width / 2f, middle.y + y * u - drawn.size.height / 2f))
        }
        when (step) {
            CalibrationStep.LEVEL -> label("Nose", 60f, -26f)
            CalibrationStep.ON_BACK -> label("Nose", -60f, -20f)
            CalibrationStep.NOSE_UP -> label("Nose", 34f, -54f)
            CalibrationStep.NOSE_DOWN -> label("Nose", 34f, 50f)
            CalibrationStep.LEFT_SIDE -> { label("Right side", 0f, -50f); label("Left side", 0f, 50f) }
            CalibrationStep.RIGHT_SIDE -> { label("Left side", 0f, -50f); label("Right side", 0f, 50f) }
            else -> Unit
        }
    }
}
