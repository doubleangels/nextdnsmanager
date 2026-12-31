package com.doubleangels.nextdnsmanagement.overview

import androidx.compose.ui.layout.layout
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.combinedClickable
import kotlin.math.roundToInt
import androidx.compose.material3.Icon
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import java.text.NumberFormat
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.design.favicon.DomainIcon
import com.doubleangels.nextdnsmanagement.core.api.AnalyticsSeries
import com.doubleangels.nextdnsmanagement.design.components.MonoText
import java.time.Instant

/** A line of the chart, with its legend entry. */
data class ChartLine(val label: String, val color: Color, val values: List<Long>)

/** Total and blocked queries per interval. Null when the series is empty. */
fun AnalyticsSeries.lines(): Pair<List<Long>, List<Long>>? {
    if (times.isEmpty()) return null
    val total = times.indices.map { i -> rows.sumOf { it.queries[i] } }
    val blocked = rows.firstOrNull { it.key == "blocked" }?.queries ?: List(times.size) { 0L }
    return total to blocked
}

/** The busiest interval: its start and its query count. */
fun AnalyticsSeries.peak(): Pair<Instant, Long>? {
    val (total, _) = lines() ?: return null
    val index = total.indices.maxByOrNull { total[it] } ?: return null
    return times[index] to total[index]
}

/**
 * A line chart. TalkBack reads [summary] instead of the drawing, since a path
 * has nothing to announce (section 9.4). "Show as table" lists every interval
 * with its values, for screen readers and anyone who wants exact numbers.
 * [rowLabels] names each interval, one per value.
 */
@Composable
fun LineChart(
    lines: List<ChartLine>,
    startLabel: String,
    endLabel: String,
    maxLabel: String,
    summary: String,
    rowLabels: List<String>,
    format: (Long) -> String,
    modifier: Modifier = Modifier,
) {
    var table by rememberSaveable { mutableStateOf(false) }
    Column(modifier) {
        ChartDrawing(lines, startLabel, endLabel, maxLabel, summary, rowLabels, format)
        TextButton(onClick = { table = !table }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(if (table) R.string.chart_hide_table else R.string.chart_show_table))
        }
        if (table) ChartTable(lines, rowLabels, format)
    }
}

@Composable
private fun ChartTable(lines: List<ChartLine>, rowLabels: List<String>, format: (Long) -> String) {
    val header = MaterialTheme.typography.labelMedium
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).semantics { heading() }) {
            Text(stringResource(R.string.chart_interval), style = header, modifier = Modifier.weight(1.4f))
            lines.forEach { Text(it.label, style = header, textAlign = TextAlign.End, modifier = Modifier.weight(1f)) }
        }
        HorizontalDivider()
        rowLabels.forEachIndexed { i, label ->
            val cells = lines.map { line -> line.label to format(line.values.getOrElse(i) { 0L }) }
            val description = (listOf(label) + cells.map { (name, value) -> "$name $value" }).joinToString(", ")
            Row(
                Modifier.fillMaxWidth().heightIn(min = 32.dp).clearAndSetSemantics { contentDescription = description },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1.4f))
                cells.forEach { (_, value) ->
                    Text(value, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ChartDrawing(
    lines: List<ChartLine>,
    startLabel: String,
    endLabel: String,
    maxLabel: String,
    summary: String,
    rowLabels: List<String>,
    format: (Long) -> String,
) {
    val grid = MaterialTheme.colorScheme.outlineVariant
    val marker = MaterialTheme.colorScheme.onSurfaceVariant
    val surface = MaterialTheme.colorScheme.surfaceContainerLow
    // Touch and drag across the chart to read one interval. The table stays the accessible way in.
    var scrub by remember(lines) { mutableStateOf<Int?>(null) }
    val count = lines.maxOfOrNull { it.values.size } ?: 0
    fun indexAt(x: Float, width: Int): Int? =
        if (count == 0 || width <= 0) null else ((x / width) * (count - 1)).roundToInt().coerceIn(0, count - 1)
    // The lines draw in from the start each time the data changes.
    // Previews and screenshots show the finished chart.
    val still = LocalInspectionMode.current
    val reveal = remember { Animatable(if (still) 1f else 0f) }
    val motion = MaterialTheme.motionScheme.slowEffectsSpec<Float>()
    LaunchedEffect(lines) {
        if (still) return@LaunchedEffect
        reveal.snapTo(0f)
        reveal.animateTo(1f, motion)
    }
    // A light tick for each interval the finger crosses.
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(scrub) { if (scrub != null) haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) }
    Column(Modifier.clearAndSetSemantics { contentDescription = summary }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val picked = scrub
        Text(maxLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(Modifier.fillMaxWidth()) {
        // Paths are built once per size and data. The reveal animation only redraws them.
        Spacer(
            Modifier.fillMaxWidth().height(180.dp)
                .pointerInput(count) {
                    detectTapGestures(onPress = { offset ->
                        scrub = indexAt(offset.x, size.width)
                        tryAwaitRelease()
                        scrub = null
                    })
                }
                .pointerInput(count) {
                    detectHorizontalDragGestures(
                        onDragStart = { scrub = indexAt(it.x, size.width) },
                        onDragEnd = { scrub = null },
                        onDragCancel = { scrub = null },
                    ) { change, _ -> scrub = indexAt(change.position.x, size.width) }
                }
                .drawWithCache {
                val max = lines.maxOf { line -> line.values.maxOrNull() ?: 0L }.coerceAtLeast(1L).toFloat() * 1.08f
                val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
                val stroke = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val shapes = lines.mapNotNull { line ->
                    val count = line.values.size
                    if (count == 0) return@mapNotNull null
                    val step = if (count > 1) size.width / (count - 1) else 0f
                    val points = line.values.mapIndexed { i, v ->
                        Offset(if (count > 1) i * step else size.width / 2, size.height - v / max * size.height)
                    }
                    val curve = smoothPath(points)
                    val area = Path().apply {
                        addPath(curve)
                        lineTo(points.last().x, size.height)
                        lineTo(points.first().x, size.height)
                        close()
                    }
                    Triple(curve, area, line.color)
                }
                onDrawBehind {
                    listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { f ->
                        val y = size.height * f
                        drawLine(
                            grid.copy(alpha = if (f == 1f) 1f else 0.5f),
                            Offset(0f, y),
                            Offset(size.width, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = if (f == 1f) null else dash,
                        )
                    }
                    clipRect(right = size.width * reveal.value) {
                        shapes.forEach { (curve, area, color) ->
                            drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.28f), color.copy(alpha = 0f))))
                            drawPath(curve, color, style = stroke)
                        }
                    }
                    val at = scrub
                    if (at != null && count > 0) {
                        val x = if (count > 1) at * size.width / (count - 1) else size.width / 2
                        drawLine(marker, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
                        lines.forEach { line ->
                            val v = line.values.getOrNull(at) ?: return@forEach
                            val y = size.height - v / max * size.height
                            drawCircle(surface, radius = 5.dp.toPx(), center = Offset(x, y))
                            drawCircle(line.color, radius = 3.5.dp.toPx(), center = Offset(x, y))
                        }
                    }
                }
            },
        )
        // A tooltip floats over the chart at the finger, kept inside the chart's edges.
        if (picked != null && count > 0) {
            Surface(
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                shape = MaterialTheme.shapes.medium,
                shadowElevation = 3.dp,
                modifier = Modifier.layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints.copy(minWidth = 0))
                    val width = constraints.maxWidth
                    val x = if (count > 1) picked * width / (count - 1) else width / 2
                    layout(width, placeable.height) {
                        placeable.place((x - placeable.width / 2).coerceIn(0, (width - placeable.width).coerceAtLeast(0)), 0)
                    }
                },
            ) {
                Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(rowLabels.getOrElse(picked) { "" }, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                    lines.forEach { line ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(line.color))
                            Text(line.label, style = MaterialTheme.typography.labelSmall)
                            Text(format(line.values.getOrElse(picked) { 0L }), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"))
                        }
                    }
                }
            }
        }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(startLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(endLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            lines.forEach { line ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(line.color))
                    Text(line.label, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

/**
 * A smooth curve through [points], with monotone cubic interpolation (Fritsch and
 * Carlson). Unlike a plain spline it never overshoots: no dip below zero between two
 * quiet intervals, and no bump above a peak, so the curve never shows a count that
 * was not there.
 */
internal fun smoothPath(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points[0].x, points[0].y)
    if (points.size == 1) return path
    val n = points.size
    val dx = FloatArray(n - 1) { points[it + 1].x - points[it].x }
    val slope = FloatArray(n - 1) { if (dx[it] == 0f) 0f else (points[it + 1].y - points[it].y) / dx[it] }
    val tangent = FloatArray(n)
    tangent[0] = slope[0]
    tangent[n - 1] = slope[n - 2]
    for (i in 1 until n - 1) {
        tangent[i] = if (slope[i - 1] * slope[i] <= 0f) 0f else (slope[i - 1] + slope[i]) / 2f
    }
    for (i in 0 until n - 1) {
        if (slope[i] == 0f) {
            tangent[i] = 0f
            tangent[i + 1] = 0f
        } else {
            val a = tangent[i] / slope[i]
            val b = tangent[i + 1] / slope[i]
            val h = a * a + b * b
            if (h > 9f) {
                val t = 3f / kotlin.math.sqrt(h)
                tangent[i] = t * a * slope[i]
                tangent[i + 1] = t * b * slope[i]
            }
        }
    }
    for (i in 0 until n - 1) {
        val third = dx[i] / 3f
        path.cubicTo(
            points[i].x + third, points[i].y + tangent[i] * third,
            points[i + 1].x - third, points[i + 1].y - tangent[i + 1] * third,
            points[i + 1].x, points[i + 1].y,
        )
    }
    return path
}

/** One row of a ranked list. [mono] shows the label in monospace, for domains and IPs. */
data class BarItem(
    val key: String,
    val label: String,
    val count: Long,
    val mono: Boolean = false,
    /** Show the favicon of [key], which is a domain (D7). */
    val favicon: Boolean = false,
    val detail: String? = null,
    val tags: List<String> = emptyList(),
    /** A glyph before the label, such as the kind of device. */
    val icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
)

/**
 * A ranked list with a bar per row, scaled to the largest row. The count is
 * written out, so the bar is never the only carrier of the value.
 */
@Composable
fun BarList(items: List<BarItem>, color: Color, format: (Long) -> String, onClick: ((BarItem) -> Unit)? = null, onLongClick: ((BarItem) -> Unit)? = null, longClickLabel: String? = null) {
    val max = items.maxOfOrNull { it.count }?.coerceAtLeast(1L) ?: 1L
    // The bar is a soft fill behind each row, so rows stay compact and line up.
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items.forEach { item ->
            val description = stringResource(R.string.overview_row, item.label, format(item.count))
            val shape = RoundedCornerShape(12.dp)
            val rowModifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(shape)
                .let { m ->
                    when {
                        onClick != null && onLongClick != null -> m.combinedClickable(
                            onLongClickLabel = longClickLabel ?: stringResource(R.string.domain_actions),
                            onLongClick = { onLongClick(item) },
                            onClick = { onClick(item) },
                        )
                        onClick != null -> m.clickable { onClick(item) }
                        else -> m
                    }
                }
                .semantics(mergeDescendants = true) { contentDescription = description }
            Box(rowModifier, contentAlignment = Alignment.CenterStart) {
                val fraction by animateFloatAsState((item.count.toFloat() / max).coerceIn(0.02f, 1f), MaterialTheme.motionScheme.slowEffectsSpec(), label = "bar")
                Box(Modifier.matchParentSize()) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).clip(shape).background(color.copy(alpha = 0.16f)))
                }
                Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (item.favicon) DomainIcon(item.key, size = 18.dp)
                        item.icon?.let { Icon(it, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp)) }
                        Box(Modifier.weight(1f)) {
                            if (item.mono) {
                                MonoText(item.label, selectable = false, maxLines = 1, small = true)
                            } else {
                                Text(item.label, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        item.tags.forEach { tag ->
                            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = CircleShape) {
                                Text(tag, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                            }
                        }
                        Text(format(item.count), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                        // Only rows that open something carry a chevron, so static rows don't look tappable.
                        if (onClick != null) {
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp).padding(start = 0.dp))
                        }
                    }
                    if (item.detail != null) {
                        Text(item.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/** One part of a whole, for [Donut] and [Distribution]. */
data class Slice(val label: String, val value: Long, val color: Color)

/**
 * A ring split into [slices], drawn clockwise from the top with a small gap between
 * parts. It sweeps in when the data changes. The ring is decoration: callers put the
 * numbers beside it as text, so TalkBack skips the drawing.
 */
@Composable
fun Donut(
    slices: List<Slice>,
    modifier: Modifier = Modifier,
    thickness: Dp = 14.dp,
    track: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    center: @Composable () -> Unit = {},
) {
    val still = LocalInspectionMode.current
    val sweep = remember { Animatable(if (still) 1f else 0f) }
    // Effects motion does not overshoot, so the parts never wrap past the top.
    val motion = MaterialTheme.motionScheme.slowEffectsSpec<Float>()
    LaunchedEffect(slices) {
        if (still) return@LaunchedEffect
        sweep.snapTo(0f)
        sweep.animateTo(1f, motion)
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        Spacer(
            Modifier.matchParentSize().clearAndSetSemantics {}.drawBehind {
                val stroke = thickness.toPx()
                val side = size.minDimension - stroke
                val topLeft = Offset((size.width - side) / 2, (size.height - side) / 2)
                val arc = Size(side, side)
                drawArc(track, 0f, 360f, useCenter = false, topLeft = topLeft, size = arc, style = Stroke(stroke))
                val visible = slices.filter { it.value > 0 }
                val total = visible.sumOf { it.value }.toFloat()
                if (total <= 0f) return@drawBehind
                val gap = if (visible.size > 1) 4f else 0f
                var start = -90f
                visible.forEach { slice ->
                    val full = slice.value / total * 360f * sweep.value
                    val angle = (full - gap).coerceAtLeast(0.6f)
                    drawArc(slice.color, start + gap / 2, angle, useCenter = false, topLeft = topLeft, size = arc, style = Stroke(stroke, cap = StrokeCap.Butt))
                    start += full
                }
            },
        )
        center()
    }
}

/** At most [limit] slices: the largest ones, and the rest summed up as [others]. */
fun List<Slice>.top(limit: Int, others: String, color: Color): List<Slice> {
    val sorted = sortedByDescending { it.value }
    if (sorted.size <= limit) return sorted
    val rest = sorted.drop(limit - 1).sumOf { it.value }
    return sorted.take(limit - 1) + Slice(others, rest, color)
}

/** Colours for parts of a whole, from the wallpaper scheme. Red stays for blocked. */
@Composable
fun chartPalette(): List<Color> = with(MaterialTheme.colorScheme) {
    listOf(primary, tertiary, secondary, primary.copy(alpha = 0.55f), tertiary.copy(alpha = 0.55f), outline)
}

/** A donut with a legend: each part's name, share and count, as text. */
@Composable
fun Distribution(slices: List<Slice>, format: (Long) -> String, modifier: Modifier = Modifier) {
    val percent = remember { NumberFormat.getPercentInstance().apply { maximumFractionDigits = 1 } }
    val total = slices.sumOf { it.value }.coerceAtLeast(1L)
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        Donut(slices, Modifier.size(104.dp), thickness = 16.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            slices.forEach { slice ->
                val share = percent.format(slice.value.toDouble() / total)
                LegendRow(slice.label, share, format(slice.value), slice.color)
            }
        }
    }
}

/** A coloured dot, a name, a share and a count, read as one item. */
@Composable
fun LegendRow(label: String, share: String, count: String, color: Color, contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = "$label, $share, $count" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text(count, style = MaterialTheme.typography.bodySmall, color = contentColor, maxLines = 1)
        Text(share, style = MaterialTheme.typography.labelLarge, maxLines = 1, textAlign = TextAlign.End, modifier = Modifier.widthIn(min = 48.dp))
    }
}

/** The flag emoji of a two-letter country code, or null for anything else. */
fun flagOf(code: String): String? {
    if (code.length != 2 || !code.all { it in 'A'..'Z' || it in 'a'..'z' }) return null
    return code.uppercase().map { String(Character.toChars(0x1F1E6 + (it - 'A'))) }.joinToString("")
}
