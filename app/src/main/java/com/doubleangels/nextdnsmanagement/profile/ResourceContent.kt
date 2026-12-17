package com.doubleangels.nextdnsmanagement.profile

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
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
    val failure = state.failure
    val text = failure?.let { errorMessage(it.error) }
    LaunchedEffect(failure?.id) {
        if (failure != null && text != null) {
            snackbar.showSnackbar(text)
            onFailureShown(failure.id)
        }
    }
    Box(modifier.fillMaxSize()) {
        PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
                when (val shown = state.shown) {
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
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
fun GroupHeading(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp).semantics { heading() },
    )
}

/**
 * A switch row for editors. Viewers get the state as text instead: a disabled
 * switch shows on and off with too little contrast to read, in dark mode above all.
 */
@Composable
fun ToggleRow(title: String, summary: String?, checked: Boolean, canEdit: Boolean, onChange: (Boolean) -> Unit) {
    if (canEdit) {
        SwitchRow(title = title, checked = checked, onCheckedChange = onChange, summary = summary)
    } else {
        ListItem(
            headlineContent = { Text(title) },
            supportingContent = summary?.let { { Text(it) } },
            trailingContent = { StateText(checked) },
        )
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
