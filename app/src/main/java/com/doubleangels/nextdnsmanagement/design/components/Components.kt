package com.doubleangels.nextdnsmanagement.design.components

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
import com.doubleangels.nextdnsmanagement.design.AppTheme
import com.doubleangels.nextdnsmanagement.design.color.StatusRole

/** Query status, shown with an icon and a word as well as colour (section 9.4). */
enum class QueryStatus { Blocked, Allowed, Default }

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
private fun statusStyle(status: QueryStatus): Pair<StatusRole, ImageVector> = when (status) {
    QueryStatus.Blocked -> AppTheme.status.blocked to Icons.Outlined.Block
    QueryStatus.Allowed -> AppTheme.status.allowed to Icons.Outlined.CheckCircle
    QueryStatus.Default -> AppTheme.status.neutral to Icons.Outlined.Circle
}

/**
 * A domain, ID or endpoint: monospace, isolated for bidi text and selectable
 * with the standard text toolbar (issue #666).
 */
@Composable
fun MonoText(text: String, modifier: Modifier = Modifier, selectable: Boolean = true, small: Boolean = false, maxLines: Int = Int.MAX_VALUE) {
    val style = if (small) AppTheme.text.monoSmall else AppTheme.text.mono
    val body = @Composable {
        Text(bidiIsolate(text), style = style, maxLines = maxLines, overflow = TextOverflow.Ellipsis, modifier = modifier)
    }
    if (selectable) SelectionContainer { body() } else body()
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
    ListItem(
        leadingContent = icon?.let { { Icon(it, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) } },
        supportingContent = summary?.let { { Text(it) } },
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                thumbContent = if (checked) ({ Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(SwitchDefaults.IconSize)) }) else null,
            )
        },
        modifier = modifier
            .sizeIn(minHeight = 56.dp)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange),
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

/** A static placeholder while content loads. It does not shimmer, so it needs no reduced-motion variant. */
@Composable
fun Skeleton(modifier: Modifier = Modifier, lines: Int = 3) {
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .padding(16.dp)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(20.dp),
    ) {
        repeat(lines) { i ->
            Box(
                Modifier
                    .fillMaxWidth(if (i == lines - 1) 0.6f else 1f)
                    .height(if (i == 0) 24.dp else 14.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            )
        }
    }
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
 * Rows grouped on one rounded surface, as in Android's own settings. Rows inside draw on the
 * group colour, because the group lends them its colour as their `surface`.
 */
@Composable
fun ListGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val color = scheme.surfaceContainer
    Surface(
        color = color,
        shape = MaterialTheme.shapes.large,
        // Rows that appear or go, such as the log options, grow the group smoothly.
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()),
    ) {
        MaterialTheme(colorScheme = scheme.copy(surface = color)) {
            Column(Modifier.padding(vertical = 6.dp), content = content)
        }
    }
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
