package com.doubleangels.nextdnsmanagement.overview

import androidx.compose.foundation.Canvas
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
        ChartDrawing(lines, startLabel, endLabel, maxLabel, summary)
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
private fun ChartDrawing(lines: List<ChartLine>, startLabel: String, endLabel: String, maxLabel: String, summary: String) {
    val grid = MaterialTheme.colorScheme.outlineVariant
    Column(Modifier.clearAndSetSemantics { contentDescription = summary }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(maxLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Canvas(Modifier.fillMaxWidth().height(160.dp)) {
            val max = lines.maxOf { line -> line.values.maxOrNull() ?: 0L }.coerceAtLeast(1L).toFloat()
            listOf(0f, 0.5f, 1f).forEach { f ->
                val y = size.height * f
                drawLine(grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
            }
            lines.forEach { line ->
                val count = line.values.size
                if (count == 0) return@forEach
                val step = if (count > 1) size.width / (count - 1) else 0f
                val path = Path()
                line.values.forEachIndexed { i, v ->
                    val x = if (count > 1) i * step else size.width / 2
                    val y = size.height - v / max * size.height
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, line.color, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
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
)

/**
 * A ranked list with a bar per row, scaled to the largest row. The count is
 * written out, so the bar is never the only carrier of the value.
 */
@Composable
fun BarList(items: List<BarItem>, color: Color, format: (Long) -> String, onClick: ((BarItem) -> Unit)? = null) {
    val max = items.maxOfOrNull { it.count }?.coerceAtLeast(1L) ?: 1L
    Column {
        items.forEach { item ->
            val description = stringResource(R.string.overview_row, item.label, format(item.count))
            val rowModifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .let { m -> if (onClick != null) m.clickable { onClick(item) } else m }
                .semantics(mergeDescendants = true) { contentDescription = description }
                .padding(vertical = 6.dp)
            Column(rowModifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (item.favicon) DomainIcon(item.key, size = 20.dp)
                    Box(Modifier.weight(1f)) {
                        if (item.mono) {
                            MonoText(item.label, selectable = false, maxLines = 1)
                        } else {
                            Text(item.label, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    item.tags.forEach { tag ->
                        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = CircleShape) {
                            Text(tag, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                        }
                    }
                    Text(format(item.count), style = MaterialTheme.typography.labelLarge)
                }
                if (item.detail != null) {
                    Text(item.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth((item.count.toFloat() / max).coerceIn(0.02f, 1f))
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(color),
                    )
                }
            }
        }
    }
}
