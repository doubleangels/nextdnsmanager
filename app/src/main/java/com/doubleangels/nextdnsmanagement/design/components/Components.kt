package com.doubleangels.nextdnsmanagement.design.components

import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.SwapCalls
import androidx.compose.material.icons.automirrored.rounded.AltRoute
import androidx.compose.material.icons.rounded.Circle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Block
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.layout.widthIn
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.toShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.graphics.shapes.RoundedPolygon
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.toSize
import com.doubleangels.nextdnsmanagement.design.AppTheme
import com.doubleangels.nextdnsmanagement.design.color.StatusRole

/** Query status, shown with an icon and a word as well as colour (section 9.4). */
enum class QueryStatus {
    Blocked, Allowed, Default, Rewritten, Relayed, Error;

    companion object {
        /** The look of a log entry: its API status, with a rewrite reason counted as Rewritten. */
        fun of(status: String, reasonIds: List<String> = emptyList()): QueryStatus = when {
            status == "blocked" -> Blocked
            reasonIds.any { it.lowercase().startsWith("rewrite") } -> Rewritten
            status == "allowed" -> Allowed
            status == "relayed" -> Relayed
            status == "error" -> Error
            else -> Default
        }
    }
}

/** The colour role and icon of each status, the same on every screen (spec 2.3). */
@Composable
fun statusRole(status: QueryStatus): StatusRole = when (status) {
    QueryStatus.Blocked -> AppTheme.status.blocked
    QueryStatus.Allowed -> AppTheme.status.allowed
    QueryStatus.Default -> AppTheme.status.neutral
    QueryStatus.Rewritten -> AppTheme.status.rewritten
    QueryStatus.Relayed -> AppTheme.status.relayed
    QueryStatus.Error -> AppTheme.status.warning
}

fun statusIcon(status: QueryStatus): ImageVector = when (status) {
    QueryStatus.Blocked -> Icons.Rounded.Block
    QueryStatus.Allowed -> Icons.Rounded.CheckCircle
    QueryStatus.Default -> Icons.Rounded.Circle
    QueryStatus.Rewritten -> Icons.AutoMirrored.Rounded.AltRoute
    QueryStatus.Relayed -> Icons.Rounded.SwapCalls
    QueryStatus.Error -> Icons.Rounded.ErrorOutline
}

/** Wraps text in first-strong isolates, so a right-to-left domain cannot reorder the text around it. */
fun bidiIsolate(text: String): String = buildString(text.length + 2) {
    append(FIRST_STRONG_ISOLATE)
    append(text)
    append(POP_DIRECTIONAL_ISOLATE)
}

// Built from code points so the source holds no bidi control characters (lint BidiSpoofing).
private val FIRST_STRONG_ISOLATE = Char(0x2068)
private val POP_DIRECTIONAL_ISOLATE = Char(0x2069)

@Composable
fun StatusLabel(status: QueryStatus, label: String, modifier: Modifier = Modifier) {
    val (role, icon) = statusStyle(status)
    Surface(color = role.container, contentColor = role.onContainer, shape = CircleShape, modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun statusStyle(status: QueryStatus): Pair<StatusRole, ImageVector> = statusRole(status) to statusIcon(status)

/**
 * A domain, ID or endpoint: monospace, isolated for bidi text and selectable
 * with the standard text toolbar (issue #666).
 */
@Composable
fun MonoText(text: String, modifier: Modifier = Modifier, selectable: Boolean = true, small: Boolean = false, maxLines: Int = Int.MAX_VALUE) {
    // Domains read left to right in every language, so cutting from the start keeps the
    // root in view in right-to-left layouts too. The text still sits on the layout's side.
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val style = (if (small) AppTheme.text.monoSmall else AppTheme.text.mono)
        .copy(textDirection = TextDirection.Ltr, textAlign = if (rtl) TextAlign.Right else TextAlign.Left)
    // Text that can't be selected may wrap after a dot, so a long domain breaks between
    // labels instead of mid-word. Selectable text stays as typed, so a copy is exact. One
    // line cuts from the start, so the root domain and its TLD stay in view.
    val shown = if (selectable) text else text.replace(".", ".\u200B")
    val body = @Composable {
        Text(bidiIsolate(shown), style = style, maxLines = maxLines, overflow = if (maxLines == 1) TextOverflow.StartEllipsis else TextOverflow.Ellipsis, modifier = modifier)
    }
    if (selectable) SelectionContainer { body() } else body()
}

/** The thumb icon of every switch: a check when on, a cross when off, so state never rests on colour. */
@Composable
fun SwitchThumb(checked: Boolean) {
    Icon(
        if (checked) Icons.Filled.Check else Icons.Filled.Close,
        contentDescription = null,
        // The check takes the track colour, so it reads on the thumb in light and dark.
        tint = if (checked) MaterialTheme.colorScheme.primary else LocalContentColor.current,
        modifier = Modifier.size(SwitchDefaults.IconSize),
    )
}

/** A settings row whose whole surface toggles the switch, as TalkBack announces it. */
@Composable
fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val haptics = rememberHaptics()
    ListItem(
        leadingContent = icon?.let { { Icon(it, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) } },
        supportingContent = summary?.let { { Text(it) } },
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                thumbContent = { SwitchThumb(checked) },
            )
        },
        modifier = modifier
            .sizeIn(minHeight = 56.dp)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch) { haptics.confirm(); onCheckedChange(it) },
    ) { Text(title) }
}

/** The shared empty and error state: an icon, a heading, one sentence and at most one action. */
@Composable
fun MessageState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth().padding(24.dp),
    ) {
        ShapedIcon(icon, MaterialShapes.Cookie9Sided, size = 72.dp, modifier = Modifier.padding(bottom = 8.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 420.dp).semantics { heading() })
        if (body.isNotEmpty()) Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 420.dp))
        if (actionLabel != null) {
            Spacer(Modifier.height(4.dp))
            FilledTonalButton(onClick = onAction, modifier = Modifier.sizeIn(minHeight = 48.dp)) { Text(actionLabel) }
        }
    }
}

/**
 * A shape-matched placeholder while content loads. It pulses softly, and holds still
 * when animations are off.
 */
@Composable
fun Skeleton(modifier: Modifier = Modifier, lines: Int = 3) {
    val fill = skeletonColor()
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .padding(16.dp)
            .clip(MaterialTheme.shapes.extraLarge)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(20.dp),
    ) {
        repeat(lines) { i ->
            Box(
                Modifier
                    .fillMaxWidth(if (i == lines - 1) 0.6f else 1f)
                    .height(if (i == 0) 24.dp else 14.dp)
                    .clip(CircleShape)
                    .drawBehind { drawRect(fill()) },
            )
        }
    }
}

/** The skeleton fill, read at draw time so the pulse redraws without recomposing. */
@Composable
fun skeletonColor(): () -> Color {
    val base = MaterialTheme.colorScheme.surfaceContainerHighest
    if (AppTheme.reducedMotion) return { base }
    val pulse by rememberInfiniteTransition(label = "skeleton").animateFloat(
        initialValue = 1f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulse",
    )
    return { base.copy(alpha = pulse) }
}

/**
 * A confirmation for an irreversible action. The confirm button says what
 * happens ([confirmVerb], such as "Delete"), never "OK".
 */
@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmVerb: String,
    dismissLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = true,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = if (destructive) ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error) else ButtonDefaults.textButtonColors(),
            ) { Text(confirmVerb) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismissLabel) } },
    )
}

/** A feature that lives on the NextDNS website, with a link to it (account settings, billing, usage). */
@Composable
fun WebHandoffCard(title: String, body: String, linkLabel: String, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer),
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (body.isNotEmpty()) Text(body, style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onOpen, contentPadding = ButtonDefaults.TextButtonWithIconContentPadding) {
                Text(linkLabel)
                Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
            }
        }
    }
}

/** A monogram avatar for an account: the first letter or digit of its label. */
@Composable
fun AccountAvatar(label: String, modifier: Modifier = Modifier) {
    val initial = label.trim().firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?"
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(40.dp)
            .clip(MaterialShapes.Cookie6Sided.toShape())
            .background(MaterialTheme.colorScheme.primaryContainer),
    ) {
        Text(initial, style = MaterialTheme.typography.titleMediumEmphasized, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

/**
 * Rows grouped as one segmented card: each row is its own tile, 20dp round at the ends of
 * the group and 4dp round inside, with a 2dp gap of canvas between rows instead of dividers.
 * Rows inside draw on the tile colour, because the group lends them its colour as `surface`.
 */
@Composable
fun ListGroup(modifier: Modifier = Modifier, inset: Dp = 16.dp, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val color = scheme.surfaceContainerLow
    val outline = AppTheme.cardOutline
    var tiles by remember { mutableStateOf(emptyList<IntRect>()) }
    Layout(
        content = { MaterialTheme(colorScheme = scheme.copy(surface = color), content = content) },
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = inset, vertical = 4.dp)
            // Rows that appear or go, such as the log options, grow the group smoothly.
            .animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec())
            .drawBehind {
                tiles.forEachIndexed { i, tile ->
                    val shape = segmentShape(i, tiles.size).createOutline(tile.size.toSize(), layoutDirection, this)
                    translate(tile.left.toFloat(), tile.top.toFloat()) {
                        drawOutline(shape, color)
                        // A hairline keeps tile edges crisp on a pure black canvas.
                        outline?.let { drawOutline(shape, it.brush, style = Stroke(it.width.toPx())) }
                    }
                }
            },
    ) { measurables, constraints ->
        val gap = SEGMENT_GAP.roundToPx()
        val loose = constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
        val placeables = measurables.map { it.measure(loose) }.filter { it.height > 0 }
        val width = constraints.maxWidth
        val height = placeables.sumOf { it.height } + gap * (placeables.size - 1).coerceAtLeast(0)
        layout(width, height) {
            var y = 0
            val rects = ArrayList<IntRect>(placeables.size)
            placeables.forEachIndexed { i, placeable ->
                val shape = segmentShape(i, placeables.size)
                // Clipping keeps each row's ripple inside its own tile.
                placeable.placeWithLayer(0, y) {
                    this.shape = shape
                    clip = true
                }
                rects += IntRect(0, y, width, y + placeable.height)
                y += placeable.height + gap
            }
            if (rects != tiles) tiles = rects
        }
    }
}

private val SEGMENT_GAP = 2.dp
private val SEGMENT_OUTER = 20.dp
private val SEGMENT_INNER = 4.dp

/** The shape of row [index] of [count] in a segmented group. */
fun segmentShape(index: Int, count: Int): Shape = when {
    count <= 1 -> RoundedCornerShape(SEGMENT_OUTER)
    index == 0 -> RoundedCornerShape(SEGMENT_OUTER, SEGMENT_OUTER, SEGMENT_INNER, SEGMENT_INNER)
    index == count - 1 -> RoundedCornerShape(SEGMENT_INNER, SEGMENT_INNER, SEGMENT_OUTER, SEGMENT_OUTER)
    else -> RoundedCornerShape(SEGMENT_INNER)
}

/** An icon on a tonal Material shape: the expressive accent for headers, hubs and empty states. */
@Composable
fun ShapedIcon(
    icon: ImageVector,
    shape: RoundedPolygon,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    container: Color = MaterialTheme.colorScheme.primaryContainer,
    content: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size).clip(shape.toShape()).background(container),
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(size * 0.45f))
    }
}

/** Pull to refresh with the expressive loading indicator. */
@Composable
fun AppPullToRefresh(isRefreshing: Boolean, onRefresh: () -> Unit, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val state = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = state,
        modifier = modifier,
        indicator = {
            PullToRefreshDefaults.LoadingIndicator(state = state, isRefreshing = isRefreshing, modifier = Modifier.align(Alignment.TopCenter))
        },
        content = content,
    )
}
