package com.doubleangels.nextdnsmanagement.overview

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.doubleangels.nextdnsmanagement.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ln

/**
 * Country outlines, projected and simplified ahead of time (scripts/world-map.py), keyed
 * by ISO 3166-1 alpha-2 code. About 30 KB, read once per process.
 */
class WorldMap(val width: Float, val height: Float, val countries: Map<String, Path>) {
    companion object {
        @Volatile private var cached: WorldMap? = null

        fun load(context: Context): WorldMap = cached ?: synchronized(this) {
            cached ?: parse(context.resources.openRawResource(R.raw.world_map).bufferedReader().use { it.readText() }).also { cached = it }
        }

        /** Each line is `CC|M x yl dx dy dx dy…z…`: absolute start, relative steps, closed rings. */
        internal fun parse(text: String): WorldMap {
            val lines = text.lineSequence().filter { it.isNotBlank() }.toList()
            val (w, h) = lines.first().split(' ').map(String::toFloat)
            val countries = HashMap<String, Path>(lines.size)
            for (line in lines.drop(1)) {
                val code = line.substringBefore('|')
                val path = Path()
                for (ring in line.substringAfter('|').split('z')) {
                    if (ring.isEmpty()) continue
                    val start = ring.removePrefix("M").substringBefore('l').split(' ')
                    var x = start[0].toFloat()
                    var y = start[1].toFloat()
                    path.moveTo(x, y)
                    val steps = ring.substringAfter('l').split(' ')
                    var i = 0
                    while (i + 1 < steps.size) {
                        x += steps[i].toFloat()
                        y += steps[i + 1].toFloat()
                        path.lineTo(x, y)
                        i += 2
                    }
                    path.close()
                }
                countries[code] = path
            }
            return WorldMap(w, h, countries)
        }
    }
}

/**
 * A heat map of [values] by country code: countries with no queries in the surface
 * tone, the rest from a light to a strong wallpaper colour on a log scale, so one
 * busy country does not wash out the others. The map is decoration: the list under
 * it carries the numbers for TalkBack.
 */
@Composable
fun CountryHeatMap(values: Map<String, Long>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val still = LocalInspectionMode.current
    val map by produceState(initialValue = if (still) WorldMap.load(context) else null, context) {
        if (value == null) value = withContext(Dispatchers.Default) { WorldMap.load(context) }
    }
    val empty = MaterialTheme.colorScheme.surfaceContainerHighest
    val low = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f).compositeOver(empty)
    val high = MaterialTheme.colorScheme.primary
    val border = MaterialTheme.colorScheme.surfaceContainer
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1000f / 438f).clearAndSetSemantics {}) {
            val world = map ?: return@Box
            val upper = values.values.maxOrNull()?.coerceAtLeast(1L) ?: 1L
            Spacer(
                Modifier.fillMaxWidth().aspectRatio(world.width / world.height).drawWithCache {
                    val factor = size.width / world.width
                    val fills = world.countries.map { (code, path) ->
                        val count = values[code.uppercase()] ?: values[code.lowercase()] ?: 0L
                        val color = if (count <= 0L) empty else lerp(low, high, (ln(1.0 + count) / ln(1.0 + upper)).toFloat())
                        path to color
                    }
                    val stroke = Stroke(width = 0.8.dp.toPx() / factor)
                    onDrawBehind {
                        clipRect {
                            scale(factor, pivot = androidx.compose.ui.geometry.Offset.Zero) {
                                fills.forEach { (path, color) ->
                                    drawPath(path, color)
                                    drawPath(path, border, style = stroke)
                                }
                            }
                        }
                    }
                },
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.overview_map_fewer), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Box(Modifier.padding(horizontal = 8.dp).weight(1f).height(6.dp).clip(CircleShape).background(Brush.horizontalGradient(listOf(low, high))))
            Text(stringResource(R.string.overview_map_more), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
