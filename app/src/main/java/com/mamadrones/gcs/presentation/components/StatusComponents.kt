package com.mamadrones.gcs.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.abs

/** Each tone has its own mark, so a state never depends on color alone. */
enum class StatusTone(val mark: String) { GOOD("✓"), CAUTION("!"), BAD("✕"), NEUTRAL("–") }

data class StatusItem(val key: String, val label: String, val value: String, val tone: StatusTone,
    val detail: String = "")

@Composable
fun toneColor(tone: StatusTone): Color = when (tone) {
    StatusTone.GOOD -> MaterialTheme.colorScheme.secondary
    StatusTone.CAUTION -> MaterialTheme.colorScheme.tertiary
    StatusTone.BAD -> MaterialTheme.colorScheme.error
    StatusTone.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
fun ToneMark(tone: StatusTone, modifier: Modifier = Modifier) {
    val color = toneColor(tone)
    Surface(modifier.size(22.dp), shape = MaterialTheme.shapes.extraLarge, color = color.copy(alpha = 0.18f),
        contentColor = color) {
        Box(contentAlignment = Alignment.Center) { Text(tone.mark, style = MaterialTheme.typography.labelMedium) }
    }
}

/** A short reading for a strip of instruments. */
@Composable
fun StatusTile(item: StatusItem, modifier: Modifier = Modifier) {
    val alarm = item.tone == StatusTone.BAD
    Surface(modifier.heightIn(min = 48.dp).semantics(mergeDescendants = true) {}, shape = MaterialTheme.shapes.small,
        color = if (alarm) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainer,
        contentColor = if (alarm) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ToneMark(item.tone)
            Column {
                Text(item.label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (alarm) LocalContentColor.current else MaterialTheme.colorScheme.onSurfaceVariant)
                Text(item.value, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** A reading with room for its explanation. */
@Composable
fun StatusCard(item: StatusItem, modifier: Modifier = Modifier) {
    Surface(modifier.semantics(mergeDescendants = true) {}.testTag("status-${item.key}"),
        shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (item.tone == StatusTone.BAD) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.outlineVariant)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ToneMark(item.tone)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(item.value, style = MaterialTheme.typography.titleMedium)
                if (item.detail.isNotEmpty()) Text(item.detail, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Equal-width columns that fall back to fewer columns on narrow windows or with large text. */
@Composable
fun <T> AdaptiveGrid(items: List<T>, minCell: Int, modifier: Modifier = Modifier, maxColumns: Int = 4,
    cell: @Composable (T, Modifier) -> Unit) {
    val scale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val columns = (maxWidth.value / (minCell * scale)).toInt().coerceIn(1, maxColumns)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { cell(it, Modifier.weight(1f).fillMaxHeight()) }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

data class ChartPoint(val atMs: Long, val value: Double)

/**
 * One series on one axis over the last [windowMs]. The line breaks where no data arrived for
 * [breakMs], so a dropout never looks like a steady reading. Touch shows the nearest value.
 */
@Composable
fun TimeChart(title: String, unit: String, points: List<ChartPoint>, endMs: Long, modifier: Modifier = Modifier,
    windowMs: Long = 60_000, breakMs: Long = 1_000, limit: Double? = null, limitLabel: String = "",
    top: Double = 0.0) {
    val visible = points.filter { endMs - it.atMs in 0..windowMs }
    val line = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val limitColor = MaterialTheme.colorScheme.tertiary
    val surface = MaterialTheme.colorScheme.surface
    var touchedAt by remember { mutableStateOf<Long?>(null) }
    val currentEnd by rememberUpdatedState(endMs)
    val touched = touchedAt?.let { at -> visible.minByOrNull { abs(it.atMs - at) } }
    fun show(value: Double) = chartValueText(value, unit)
    val low = minOf(visible.minOfOrNull { it.value } ?: 0.0, 0.0)
    val high = maxOf(visible.maxOfOrNull { it.value } ?: 1.0, limit ?: 0.0, top, low + 0.1)
    val latest = visible.lastOrNull()
    Surface(modifier, shape = MaterialTheme.shapes.medium, color = surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f))
                Text(when {
                    touched != null -> "${show(touched.value)} · ${(endMs - touched.atMs) / 1000} s ago"
                    latest != null -> show(latest.value)
                    else -> "No data"
                }, style = MaterialTheme.typography.titleSmall)
            }
            Row(Modifier.height(96.dp)) {
                Column(Modifier.widthIn(min = 44.dp).fillMaxHeight().padding(end = 6.dp),
                    verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.End) {
                    listOf(high, low).forEach { Text(show(it), style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }
                }
                Canvas(Modifier.weight(1f).fillMaxHeight()
                    .semantics { contentDescription = "$title chart. Latest ${latest?.let { show(it.value) } ?: "no data"}, " +
                        "lowest ${visible.minOfOrNull { it.value }?.let(::show) ?: "none"}, " +
                        "highest ${visible.maxOfOrNull { it.value }?.let(::show) ?: "none"}" }
                    .pointerInput(windowMs) {
                        detectTapGestures { offset ->
                            touchedAt = if (touchedAt != null) null
                                else currentEnd - ((1 - offset.x / size.width) * windowMs).toLong()
                        }
                    }) {
                    fun x(at: Long) = size.width * (1f - (endMs - at).toFloat() / windowMs)
                    fun y(value: Double) = (size.height * (1.0 - (value - low) / (high - low))).toFloat()
                    listOf(0f, size.height).forEach { drawLine(grid, Offset(0f, it), Offset(size.width, it), 1.dp.toPx()) }
                    limit?.let { drawLine(limitColor, Offset(0f, y(it)), Offset(size.width, y(it)), 1.dp.toPx()) }
                    val path = Path()
                    visible.forEachIndexed { i, point ->
                        val joined = i > 0 && point.atMs - visible[i - 1].atMs <= breakMs
                        if (joined) path.lineTo(x(point.atMs), y(point.value)) else path.moveTo(x(point.atMs), y(point.value))
                    }
                    drawPath(path, line, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    (touched ?: latest)?.let {
                        if (touched != null) drawLine(grid, Offset(x(it.atMs), 0f), Offset(x(it.atMs), size.height), 1.dp.toPx())
                        drawCircle(surface, 6.dp.toPx(), Offset(x(it.atMs), y(it.value)))
                        drawCircle(line, 4.dp.toPx(), Offset(x(it.atMs), y(it.value)))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(start = 50.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${windowMs / 1000} s ago", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (limitLabel.isNotEmpty()) Text(limitLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Now", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Standstill noise must read as 0, never as "-0". */
internal fun chartValueText(value: Double, unit: String): String {
    val shown = if (abs(value) < 0.005) 0.0 else value
    return (if (abs(shown) >= 100 || shown == Math.rint(shown)) "%.0f" else "%.2f")
        .format(Locale.ROOT, shown) + if (unit.isEmpty()) "" else " $unit"
}
