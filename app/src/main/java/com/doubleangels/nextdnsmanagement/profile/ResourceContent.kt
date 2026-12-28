package com.doubleangels.nextdnsmanagement.profile

import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.launch
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarDuration
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.design.components.AppPullToRefresh
import com.doubleangels.nextdnsmanagement.core.analytics.Section
import com.doubleangels.nextdnsmanagement.core.edit.EditState
import com.doubleangels.nextdnsmanagement.design.components.MessageState
import com.doubleangels.nextdnsmanagement.design.components.Skeleton
import com.doubleangels.nextdnsmanagement.design.components.SwitchRow
import com.doubleangels.nextdnsmanagement.design.components.errorMessage

/**
 * The frame of a profile section: a skeleton while loading, an error with a
 * retry, pull to refresh, and a snackbar for refused edits. [content] gets the
 * value with pending edits applied and fills a scrolling column at most 840dp wide.
 */
@Composable
fun <T> ResourceContent(
    state: EditState<T>,
    onRefresh: () -> Unit,
    onFailureShown: (Long) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val undoLabel = stringResource(R.string.undo)
    // One-tap removals offer Undo here instead of asking first.
    val undo = remember(snackbar, scope, undoLabel) {
        { message: String, restore: () -> Unit ->
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                val result = snackbar.showSnackbar(message, actionLabel = undoLabel, duration = SnackbarDuration.Long)
                if (result == SnackbarResult.ActionPerformed) restore()
            }
            Unit
        }
    }
    val failure = state.failure
    val text = failure?.let { errorMessage(it.error) }
    LaunchedEffect(failure?.id) {
        if (failure != null && text != null) {
            snackbar.showSnackbar(text)
            onFailureShown(failure.id)
        }
    }
    Box(modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalUndo provides undo) {
        AppPullToRefresh(isRefreshing = state.refreshing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
                // The settings rise slightly into place as they replace the skeleton.
                AnimatedContent(
                    targetState = state.shown,
                    contentKey = { it::class },
                    transitionSpec = {
                        (fadeIn(tween(240)) + slideInVertically(tween(320)) { it / 24 }) togetherWith fadeOut(tween(120))
                    },
                    contentAlignment = Alignment.TopCenter,
                    label = "resource",
                ) { shown ->
                when (shown) {
                    Section.Loading -> Skeleton(Modifier.widthIn(max = 840.dp).fillMaxWidth().padding(16.dp), lines = 8)
                    is Section.Failed -> MessageState(
                        icon = Icons.Outlined.ErrorOutline,
                        title = errorMessage(shown.error),
                        body = "",
                        actionLabel = stringResource(R.string.retry),
                        onAction = onRefresh,
                    )
                    is Section.Ready -> Column(Modifier.widthIn(max = 840.dp).fillMaxWidth().padding(bottom = 80.dp)) { content(shown.value) }
                }
                }
            }
        }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

/** Shows "message" with Undo, and runs the restore if Undo is tapped. Provided by [ResourceContent]. */
val LocalUndo = staticCompositionLocalOf<(String, () -> Unit) -> Unit> { { _, _ -> } }

@Composable
fun GroupHeading(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, color: Color = MaterialTheme.colorScheme.primary) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.padding(start = 32.dp, end = 32.dp, top = 28.dp, bottom = 8.dp).semantics(mergeDescendants = true) { heading() },
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.titleSmallEmphasized, color = color)
    }
}

/**
 * A switch row for editors. Viewers get the state as text instead: a disabled
 * switch shows on and off with too little contrast to read, in dark mode above all.
 */
@Composable
fun ToggleRow(title: String, summary: String?, checked: Boolean, canEdit: Boolean, icon: ImageVector? = null, onChange: (Boolean) -> Unit) {
    if (canEdit) {
        SwitchRow(title = title, checked = checked, onCheckedChange = onChange, summary = summary, icon = icon)
    } else {
        ListItem(
            leadingContent = icon?.let { { Icon(it, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) } },
            supportingContent = summary?.let { { Text(it) } },
            trailingContent = { StateText(checked) },
        ) { Text(title) }
    }
}

@Composable
fun StateText(on: Boolean) {
    Text(
        stringResource(if (on) R.string.toggle_on else R.string.toggle_off),
        style = MaterialTheme.typography.labelLarge,
        color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
