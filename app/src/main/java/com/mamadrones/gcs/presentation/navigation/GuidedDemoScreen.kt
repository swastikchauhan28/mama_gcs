package com.mamadrones.gcs.presentation.navigation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mamadrones.gcs.presentation.components.Notice
import com.mamadrones.gcs.presentation.components.ScreenHeader
import com.mamadrones.gcs.presentation.theme.MamaSpacing

private data class DemoStep(val title: String, val label: String)

private val demoSteps = listOf(
    DemoStep("Plan", "LOCAL ROUTE EXAMPLE"),
    DemoStep("Coverage", "ILLUSTRATIVE PREVIEW"),
    DemoStep("Offline map", "SAVED MAP EXAMPLE"),
    DemoStep("Telemetry", "SIMULATED READINGS"),
)

/** In-memory presentation only: no production editor, map provider, transport, or persistence callback. */
@Composable
fun GuidedDemoScreen() {
    var selected by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().testTag("guided-demo")) {
        // The detailed warning scrolls, but this short marker stays beside every sample reading.
        Surface(
            modifier = Modifier.fillMaxWidth()
                .padding(horizontal = MamaSpacing.medium, vertical = 4.dp)
                .testTag("demo-fixed-label"),
            color = MaterialTheme.colorScheme.tertiaryContainer,
            shape = MaterialTheme.shapes.medium,
        ) {
            Text("DEMO · SAMPLE DATA", Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onTertiaryContainer)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(MamaSpacing.medium)
                .testTag("demo-scroll"),
            verticalArrangement = Arrangement.spacedBy(MamaSpacing.medium),
        ) {
            ScreenHeader("Guided demo", "A short tour of Mama GCS features")
            DemoBanner()
            ScrollableTabRow(selectedTabIndex = selected, modifier = Modifier.testTag("demo-tabs"), edgePadding = 0.dp) {
                demoSteps.forEachIndexed { index, step ->
                    Tab(
                        selected = selected == index,
                        onClick = { selected = index },
                        modifier = Modifier.testTag("demo-tab-${step.title.lowercase().replace(' ', '-')}")
                            .height(48.dp),
                        text = { Text(step.title) },
                    )
                }
            }
            DemoStepContent(selected)
        }
    }
}

@Composable
private fun DemoBanner() {
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("demo-sample-banner"),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("DEMO · SAMPLE DATA", fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onTertiaryContainer)
            Text("Illustrative only. No rover is connected and nothing here changes a saved plan or sends a command.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer)
        }
    }
}

@Composable
private fun DemoStepContent(index: Int) {
    val step = demoSteps[index]
    Column(Modifier.fillMaxWidth().testTag("demo-step-${index}"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(step.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        DemoDiagram(index, Modifier.fillMaxWidth().height(220.dp).testTag("demo-illustration-${index}"))
        when (index) {
            0 -> {
                Text("Example field route", style = MaterialTheme.typography.titleMedium)
                Text("4 point route · local planning preview · not uploaded to a rover")
                DemoStats(listOf("Working draft" to "Sample route", "Route points" to "4", "Storage" to "Not saved"))
            }
            1 -> {
                Text("Tool coverage preview", style = MaterialTheme.typography.titleMedium)
                Text("Sample tool width 1.2 m · sample overlap 10%. Strips illustrate spacing only; they do not guarantee field coverage.")
                DemoStats(listOf("Passes shown" to "5 illustrative strips", "Turns" to "Not modeled", "Result" to "Preview only"))
            }
            2 -> {
                Text("Previously saved field map", style = MaterialTheme.typography.titleMedium)
                Text("This local illustration represents a saved offline map. It uses no tiles, network, location or actual field boundary.")
                DemoStats(listOf("Map source" to "Example tiles", "Network" to "Not used", "Rover marker" to "None"))
            }
            else -> {
                Text("Example rover instruments", style = MaterialTheme.typography.titleMedium)
                DemoStats(listOf("Speed" to "8 km/h · sample", "Heading" to "90° · sample", "GPS" to "3D fix · sample"))
                Notice("SIMULATED TELEMETRY", "These readings are fixed examples. They do not come from a Cube, radio, GPS receiver or live telemetry link.")
            }
        }
    }
}

@Composable
private fun DemoStats(rows: List<Pair<String, String>>) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        rows.forEach { (label, value) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** Local vector drawing keeps demo illustrations offline and visibly separate from live map layers. */
@Composable
private fun DemoDiagram(index: Int, modifier: Modifier = Modifier) {
    val background = MaterialTheme.colorScheme.surfaceVariant
    val grid = MaterialTheme.colorScheme.outlineVariant
    val route = MaterialTheme.colorScheme.primary
    val area = MaterialTheme.colorScheme.tertiary
    val accent = MaterialTheme.colorScheme.secondary
    Canvas(modifier.background(background)) {
        val inset = size.minDimension * 0.12f
        val left = inset
        val top = inset
        val width = size.width - inset * 2
        val height = size.height - inset * 2
        // Subtle grid reinforces that these are schematic examples, not geographic tiles.
        for (line in 1..5) {
            val x = left + width * line / 6f
            val y = top + height * line / 6f
            drawLine(grid, Offset(x, top), Offset(x, top + height), 1f)
            drawLine(grid, Offset(left, y), Offset(left + width, y), 1f)
        }
        when (index) {
            0 -> {
                val points = listOf(
                    Offset(left + width * .18f, top + height * .72f),
                    Offset(left + width * .32f, top + height * .26f),
                    Offset(left + width * .66f, top + height * .26f),
                    Offset(left + width * .82f, top + height * .72f),
                )
                points.zipWithNext().forEach { (a, b) -> drawLine(route, a, b, 5f, StrokeCap.Round) }
                points.forEach { point ->
                    drawCircle(background, 13f, point)
                    drawCircle(route, 13f, point, style = Stroke(4f))
                }
            }
            1 -> {
                drawRect(area.copy(alpha = .18f), Offset(left + width * .08f, top + height * .12f),
                    Size(width * .84f, height * .76f))
                for (pass in 0..4) {
                    val x = left + width * (.18f + pass * .16f)
                    drawLine(route, Offset(x, top + height * .18f), Offset(x, top + height * .82f), 4f, StrokeCap.Round)
                }
            }
            2 -> {
                drawRect(area.copy(alpha = .20f), Offset(left + width * .1f, top + height * .12f), Size(width * .8f, height * .76f))
                drawRect(area, Offset(left + width * .1f, top + height * .12f), Size(width * .8f, height * .76f), style = Stroke(4f))
                for (row in 0..1) for (column in 0..2) {
                    val x = left + width * (.25f + column * .25f)
                    val y = top + height * (.35f + row * .3f)
                    drawRect(grid, Offset(x, y), Size(width * .18f, height * .18f), style = Stroke(2f))
                }
            }
            else -> {
                drawCircle(accent.copy(alpha = .16f), size.minDimension * .22f, Offset(size.width / 2, size.height / 2))
                drawCircle(accent, size.minDimension * .22f, Offset(size.width / 2, size.height / 2), style = Stroke(4f))
                drawLine(route, Offset(size.width * .5f, size.height * .5f), Offset(size.width * .76f, size.height * .5f), 6f, StrokeCap.Round)
                drawCircle(route, 9f, Offset(size.width * .76f, size.height * .5f))
            }
        }
    }
}
