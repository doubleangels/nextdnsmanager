@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3AdaptiveApi::class)

package com.doubleangels.nextdnsmanagement.logs

import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import com.doubleangels.nextdnsmanagement.shell.LocalBehavior
import com.doubleangels.nextdnsmanagement.shell.LocalOpenSection
import com.doubleangels.nextdnsmanagement.shell.ProfileSection
import com.doubleangels.nextdnsmanagement.core.api.LogReason
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarDuration
import com.doubleangels.nextdnsmanagement.design.components.rememberHaptics
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import com.doubleangels.nextdnsmanagement.design.components.bidiIsolate
import androidx.compose.ui.graphics.Color
import com.doubleangels.nextdnsmanagement.design.components.ListGroup
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.material.icons.filled.Code
import androidx.compose.material3.FilterChipDefaults
import com.doubleangels.nextdnsmanagement.design.components.SearchField
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.InputChip
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.filled.Bookmark
import com.doubleangels.nextdnsmanagement.core.logs.SavedFilter
import com.doubleangels.nextdnsmanagement.domains.DomainActionButtons
import com.doubleangels.nextdnsmanagement.domains.DomainActions
import com.doubleangels.nextdnsmanagement.domains.domainOutcomeText
import android.provider.DocumentsContract
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Surface
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.layout.PaneAdaptedValue
import androidx.compose.material3.adaptive.navigation.NavigableListDetailPaneScaffold
import androidx.compose.material3.adaptive.navigation.ThreePaneScaffoldNavigator
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import com.doubleangels.nextdnsmanagement.design.components.AppPullToRefresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.doubleangels.nextdnsmanagement.AppGraph
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.design.favicon.DomainIcon
import com.doubleangels.nextdnsmanagement.core.analytics.Section
import com.doubleangels.nextdnsmanagement.core.api.AnalyticsRow
import com.doubleangels.nextdnsmanagement.core.api.ListKind
import com.doubleangels.nextdnsmanagement.core.api.LogEntry
import com.doubleangels.nextdnsmanagement.core.api.Tracker
import com.doubleangels.nextdnsmanagement.core.logs.LiveState
import com.doubleangels.nextdnsmanagement.core.logs.LogFilter
import com.doubleangels.nextdnsmanagement.core.logs.LogItem
import com.doubleangels.nextdnsmanagement.core.logs.StatusFilter
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.session.ProfileSummary
import com.doubleangels.nextdnsmanagement.design.AppTheme
import com.doubleangels.nextdnsmanagement.design.color.StatusRole
import com.doubleangels.nextdnsmanagement.design.components.ConfirmDialog
import com.doubleangels.nextdnsmanagement.design.components.MessageState
import com.doubleangels.nextdnsmanagement.design.components.MonoText
import com.doubleangels.nextdnsmanagement.design.components.QueryStatus
import com.doubleangels.nextdnsmanagement.design.components.Skeleton
import com.doubleangels.nextdnsmanagement.design.components.StatusLabel
import com.doubleangels.nextdnsmanagement.design.components.errorMessage
import com.doubleangels.nextdnsmanagement.shell.LocalCanEdit
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** What the Logs screen can ask for. Defaults do nothing, so previews implement none. */
interface LogsActions : DomainActions {
    fun setSearch(text: String) {}
    fun setFilter(change: (LogFilter) -> LogFilter) {}
    fun refresh() {}
    fun loadMore() {}
    fun setLive(on: Boolean) {}
    fun setAbsoluteTime(absolute: Boolean) {}
    fun loadTracker(id: String) {}

    /** Asks for confirmation, and authentication when app lock is on, then clears. */
    fun clearLogs() {}

    /** Opens the system "Save as" dialog for the CSV. */
    fun download() {}
    fun messageShown(id: Long) {}
    fun openUrl(url: String) {}
    fun applySaved(saved: SavedFilter) {}
    fun saveFilter(name: String) {}
    fun deleteFilter(name: String) {}

    /** Takes back a Block or Allow from the snackbar. */
    fun undo(domain: String, kind: ListKind) {}
}

/** A search other screens hand to Logs before opening it. */
object LogsRequest {
    val search = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    /** A whole filter, such as Blocked from the Dashboard's Blocked card. */
    val filter = kotlinx.coroutines.flow.MutableStateFlow<LogFilter?>(null)
}

/**
 * The Logs of [profile], backed by the activity's [LogsViewModel]. [reauthenticate]
 * runs its action after authentication when app lock is on, and at once otherwise.
 */
@Composable
fun LogsRoute(
    graph: AppGraph,
    account: AccountId,
    profile: ProfileSummary,
    reauthenticate: (title: Int, action: () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
) {
    val model = viewModel { LogsViewModel(graph) }
    val state by model.state.collectAsStateWithLifecycle()
    // The stream only runs while the screen is visible (H3).
    LifecycleStartEffect(account, profile.id) {
        model.show(profile.id)
        onStopOrDispose { model.hide() }
    }
    // A domain tapped on the Dashboard opens here, searched for.
    val requested by LogsRequest.search.collectAsStateWithLifecycle()
    LaunchedEffect(requested) {
        requested?.let {
            model.setSearch(it)
            LogsRequest.search.value = null
        }
    }
    val requestedFilter by LogsRequest.filter.collectAsStateWithLifecycle()
    LaunchedEffect(requestedFilter) {
        requestedFilter?.let { wanted ->
            model.setFilter { wanted }
            LogsRequest.filter.value = null
        }
    }
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            model.download(
                open = { context.contentResolver.openOutputStream(uri, "wt") },
                discard = { DocumentsContract.deleteDocument(context.contentResolver, uri) },
            )
        }
    }
    val fileName = remember(profile.name) { "nextdns-logs-${fileSafe(profile.name)}-${LocalDate.now()}.csv" }
    val actions = remember(model, fileName) {
        object : LogsActions {
            override fun setSearch(text: String) = model.setSearch(text)
            override fun setFilter(change: (LogFilter) -> LogFilter) = model.setFilter(change)
            override fun refresh() { model.refresh() }
            override fun loadMore() { model.loadMore() }
            override fun setLive(on: Boolean) { model.setLive(on) }
            override fun setAbsoluteTime(absolute: Boolean) = model.setAbsoluteTime(absolute)
            override fun loadTracker(id: String) = model.loadTracker(id)
            override fun addTo(kind: ListKind, domain: String) = model.addTo(kind, domain)
            override fun allowFor(domain: String) = model.allowFor(domain)
            override fun toggleWatch(domain: String) = model.toggleWatch(domain)
            override fun isWatched(domain: String) = graph.domainOps.watched(domain)
            override fun clearLogs() = reauthenticate(R.string.logs_clear) { model.clearLogs() }
            override fun download() = save.launch(fileName)
            override fun messageShown(id: Long) = model.messageShown(id)
            override fun openUrl(url: String) = uriHandler.openUri(url)
            override fun applySaved(saved: SavedFilter) = model.applySaved(saved)
            override fun saveFilter(name: String) = model.saveFilter(name)
            override fun deleteFilter(name: String) = model.deleteFilter(name)
            override fun undo(domain: String, kind: ListKind) = model.undo(domain, kind)
        }
    }
    LogsScreen(state, actions, modifier)
}

/** A file name part from a profile name: letters, digits and dashes only. */
private fun fileSafe(name: String): String =
    name.lowercase().map { if (it.isLetterOrDigit()) it else '-' }.joinToString("").trim('-').take(40).ifEmpty { "profile" }

@Composable
fun LogsScreen(
    state: LogsUiState,
    actions: LogsActions,
    modifier: Modifier = Modifier,
    navigator: ThreePaneScaffoldNavigator<Long> = rememberListDetailPaneScaffoldNavigator<Long>(),
    clock: () -> Instant = Instant::now,
) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    MessageEffect(state.message, snackbar, actions)
    val selectedKey = navigator.currentDestination?.contentKey
    val selected = state.feed.items.firstOrNull { it.key == selectedKey }
    val detailOnly = navigator.scaffoldValue[ListDetailPaneScaffoldRole.List] == PaneAdaptedValue.Hidden
    // Phones inspect a query in a sheet over the list, so the scroll position stays.
    // Wide windows keep the inspector beside the list.
    val twoPane = navigator.scaffoldDirective.maxHorizontalPartitions > 1
    var sheetKey by rememberSaveable { mutableStateOf<Long?>(null) }
    val sheetItem = state.feed.items.firstOrNull { it.key == sheetKey }
    Box(modifier.fillMaxSize()) {
        NavigableListDetailPaneScaffold(
            navigator = navigator,
            listPane = {
                // The guide's split: list 45%, inspector 55%.
                AnimatedPane(Modifier.preferredWidth(0.46f)) {
                    LogList(state, actions, if (twoPane) selectedKey else sheetKey, clock) { item ->
                        if (twoPane) {
                            scope.launch { navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, item.key) }
                        } else {
                            sheetKey = item.key
                        }
                    }
                }
            },
            detailPane = {
                AnimatedPane {
                    if (selected == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            MessageState(icon = Icons.Outlined.TouchApp, title = stringResource(R.string.logs_pick), body = "")
                        }
                    } else {
                        LogDetail(
                            item = selected,
                            state = state,
                            actions = actions,
                            onBack = if (detailOnly) ({ scope.launch { navigator.navigateBack() } }) else null,
                        )
                    }
                }
            },
        )
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
    if (!twoPane && sheetItem != null) {
        ModalBottomSheet(onDismissRequest = { sheetKey = null }, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
            // Block or Allow closes the sheet, back to the same place in the list; the
            // snackbar then offers Undo.
            val closing = remember(actions) {
                object : LogsActions by actions {
                    override fun addTo(kind: ListKind, domain: String) {
                        sheetKey = null
                        actions.addTo(kind, domain)
                    }
                }
            }
            LogDetail(sheetItem, state, closing, onBack = null, sheet = true)
        }
    }
}

@Composable
private fun MessageEffect(message: LogsMessage?, snackbar: SnackbarHostState, actions: LogsActions) {
    val text = message?.let { messageText(it) }
    val undo = stringResource(R.string.undo)
    val haptics = rememberHaptics()
    LaunchedEffect(message?.id) {
        if (message != null && text != null) {
            when (message) {
                is LogsMessage.Added -> haptics.confirm()
                is LogsMessage.Failed -> haptics.reject()
                else -> Unit
            }
            // A Block or Allow can be taken back for a few seconds.
            val added = message as? LogsMessage.Added
            val result = snackbar.showSnackbar(text, actionLabel = added?.let { undo }, duration = if (added != null) SnackbarDuration.Long else SnackbarDuration.Short)
            if (added != null && result == SnackbarResult.ActionPerformed) actions.undo(added.domain, added.kind)
            actions.messageShown(message.id)
        }
    }
}

@Composable
private fun messageText(message: LogsMessage): String = when (message) {
    is LogsMessage.Added -> stringResource(
        if (message.kind == ListKind.Allowlist) R.string.logs_added_allowlist else R.string.logs_added_denylist,
        message.domain,
    )
    is LogsMessage.AlreadyListed -> stringResource(
        if (message.kind == ListKind.Allowlist) R.string.logs_already_allowlist else R.string.logs_already_denylist,
        message.domain,
    )
    is LogsMessage.Cleared -> stringResource(R.string.logs_cleared)
    is LogsMessage.Saved -> stringResource(R.string.logs_saved)
    is LogsMessage.Failed -> errorMessage(message.error)
    is LogsMessage.Domain -> domainOutcomeText(message.outcome)
}

// ---- List pane ----

@Composable
private fun LogList(state: LogsUiState, actions: LogsActions, selectedKey: Long?, clock: () -> Instant, onOpen: (LogItem) -> Unit) {
    val feed = state.feed
    val listState = rememberLazyListState()
    val now by produceState(clock()) {
        // Relative times move on by themselves.
        while (true) {
            delay(30_000)
            value = clock()
        }
    }
    val nearEnd by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= listState.layoutInfo.totalItemsCount - 10
        }
    }
    LaunchedEffect(nearEnd, feed.items.size) {
        if (nearEnd && feed.items.isNotEmpty() && feed.moreError == null) actions.loadMore()
    }
    Column(Modifier.fillMaxSize()) {
        Filters(state, actions)
        // With nothing to show, the full-screen error already says what failed.
        if (!(feed.items.isEmpty() && feed.error != null)) LiveBanner(feed.live)
        AppPullToRefresh(isRefreshing = feed.refreshing, onRefresh = actions::refresh, modifier = Modifier.weight(1f)) {
            when {
                feed.loading -> Skeleton(Modifier.fillMaxWidth(), lines = 8)
                feed.items.isEmpty() && feed.error != null -> Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    MessageState(
                        icon = Icons.Outlined.ErrorOutline,
                        title = errorMessage(feed.error!!),
                        body = "",
                        actionLabel = stringResource(R.string.retry),
                        onAction = actions::refresh,
                    )
                }
                feed.items.isEmpty() -> Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    // A filter or search that matches nothing offers a way back, so it isn't mistaken for empty logs.
                    val filtered = !feed.filter.isDefault || state.search.isNotEmpty()
                    if (filtered) {
                        MessageState(
                            icon = Icons.Outlined.SearchOff,
                            title = stringResource(R.string.logs_no_match),
                            body = "",
                            actionLabel = stringResource(R.string.logs_clear_filters),
                            onAction = { actions.setSearch(""); actions.setFilter { LogFilter() } },
                        )
                    } else {
                        MessageState(icon = Icons.Outlined.Inbox, title = stringResource(R.string.logs_empty), body = stringResource(R.string.logs_empty_body))
                    }
                }
                else -> Box(Modifier.fillMaxSize()) {
                    // At the top, new live queries slide in. Scrolled down, the list holds still
                    // and a pill counts what arrived, so reading older queries never jumps.
                    val atTop by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 } }
                    val topKey = feed.items.first().key
                    var seenKey by remember { mutableStateOf(topKey) }
                    LaunchedEffect(topKey, atTop) {
                        if (atTop) {
                            seenKey = topKey
                            listState.requestScrollToItem(0)
                        }
                    }
                    val fresh = if (atTop) 0 else feed.items.indexOfFirst { it.key == seenKey }.coerceAtLeast(0)
                    LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
                        items(feed.items, key = { it.key }) { item ->
                            Box(Modifier.animateItem()) {
                                SwipeTriage(item.entry.domain, actions) {
                                    LogRow(item.entry, state.absoluteTime, now, selected = item.key == selectedKey, devices = state.devices, actions = actions) { onOpen(item) }
                                }
                            }
                        }
                        item(key = "footer") { Footer(state, actions) }
                    }
                    val scope = rememberCoroutineScope()
                    androidx.compose.animation.AnimatedVisibility(
                        visible = fresh > 0,
                        enter = fadeIn() + slideInVertically { -it },
                        exit = fadeOut() + slideOutVertically { -it },
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
                    ) {
                        ExtendedFloatingActionButton(
                            onClick = { scope.launch { listState.animateScrollToItem(0) } },
                            icon = { Icon(Icons.Filled.ArrowUpward, contentDescription = null) },
                            text = { Text(pluralStringResource(R.plurals.logs_new_queries, fresh, fresh)) },
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Footer(state: LogsUiState, actions: LogsActions) {
    val feed = state.feed
    val moreError = feed.moreError
    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
        when {
            feed.loadingMore -> LoadingIndicator()
            moreError != null -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(errorMessage(moreError), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f, fill = false))
                TextButton(onClick = actions::loadMore) { Text(stringResource(R.string.retry)) }
            }
            feed.endReached -> Text(stringResource(R.string.logs_end), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Filters(state: LogsUiState, actions: LogsActions) {
    val filter = state.feed.filter
    Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp, end = 4.dp)) {
            SearchField(
                value = state.search,
                onValueChange = actions::setSearch,
                placeholder = stringResource(R.string.logs_search),
                modifier = Modifier.weight(1f),
            )
            SavedFiltersButton(state, actions)
            Overflow(state, actions)
        }
        // One scrolling row: the live stream, the status, the device, and raw queries.
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        ) {
            LiveChip(state.feed.live) { actions.setLive(it) }
            listOf(StatusFilter.All, StatusFilter.Blocked, StatusFilter.Allowed).forEach { status ->
                FilterChip(
                    selected = filter.status == status,
                    onClick = { actions.setFilter { it.copy(status = status) } },
                    label = { Text(statusLabel(status)) },
                    leadingIcon = if (filter.status == status) ({ Icon(Icons.Filled.Check, contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) }) else null,
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer),
                )
            }
            // Resolved and errors are rarer, so they sit behind one chip.
            StatusFilterChip(filter.status) { status -> actions.setFilter { it.copy(status = status) } }
            DeviceFilterChip(filter.device, state.devices) { device -> actions.setFilter { it.copy(device = device) } }
            FilterChip(
                selected = filter.raw,
                onClick = { actions.setFilter { it.copy(raw = !it.raw) } },
                label = { Text(stringResource(R.string.logs_raw)) },
                leadingIcon = { Icon(Icons.Filled.Code, contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) },
            )
        }
    }
}

/** The live stream as a pill: a dot that pulses while connected. Tap to pause or resume. */
@Composable
private fun LiveChip(live: LiveState, onLive: (Boolean) -> Unit) {
    val on = live != LiveState.Off && live !is LiveState.Stopped
    val connected = live == LiveState.Connected
    val dot = AppTheme.status.blocked.color
    val still = AppTheme.reducedMotion || !connected
    val pulse = if (still) {
        1f
    } else {
        val transition = rememberInfiniteTransition(label = "live")
        val value by transition.animateFloat(1f, 0.3f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "dot")
        value
    }
    FilterChip(
        selected = on,
        onClick = { onLive(!on) },
        label = { Text(stringResource(R.string.logs_live)) },
        leadingIcon = {
            Icon(
                Icons.Filled.FiberManualRecord,
                contentDescription = null,
                tint = if (connected) dot else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(12.dp).graphicsLayer { alpha = pulse },
            )
        },
        shape = CircleShape,
    )
}

/** Named filters: apply one, save the one on screen, or delete one. */
@Composable
private fun SavedFiltersButton(state: LogsUiState, actions: LogsActions) {
    var open by remember { mutableStateOf(false) }
    var naming by rememberSaveable { mutableStateOf(false) }
    val current = state.feed.filter.copy(search = state.search)
    val applied = state.savedFilters.firstOrNull { it.filter == current && current != LogFilter() }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(
                if (applied != null) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                contentDescription = applied?.let { stringResource(R.string.logs_saved_applied, it.name) } ?: stringResource(R.string.logs_saved_filters),
                tint = if (applied != null) MaterialTheme.colorScheme.primary else LocalContentColor.current,
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            state.savedFilters.forEach { saved ->
                DropdownMenuItem(
                    text = { Text(saved.name) },
                    onClick = { open = false; actions.applySaved(saved) },
                    trailingIcon = {
                        IconButton(onClick = { actions.deleteFilter(saved.name) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.logs_saved_delete, saved.name))
                        }
                    },
                )
            }
            if (state.savedFilters.isNotEmpty()) HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.logs_saved_add)) },
                leadingIcon = { Icon(Icons.Outlined.BookmarkAdd, contentDescription = null) },
                enabled = current != LogFilter(),
                onClick = { open = false; naming = true },
            )
        }
    }
    if (naming) {
        var name by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { naming = false },
            title = { Text(stringResource(R.string.logs_saved_add)) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text(stringResource(R.string.logs_saved_name)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = { naming = false; actions.saveFilter(name) }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { naming = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun statusLabel(status: StatusFilter): String = when (status) {
    StatusFilter.All -> stringResource(R.string.logs_filter_all)
    StatusFilter.Blocked -> stringResource(R.string.status_blocked)
    StatusFilter.Allowed -> stringResource(R.string.status_allowed)
    StatusFilter.Default -> stringResource(R.string.status_default)
    StatusFilter.Error -> stringResource(R.string.logs_status_error)
}

@Composable
private fun StatusFilterChip(selected: StatusFilter, onSelect: (StatusFilter) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        val rare = selected == StatusFilter.Default || selected == StatusFilter.Error
        FilterChip(
            selected = rare,
            onClick = { open = true },
            label = { Text(if (rare) statusLabel(selected) else stringResource(R.string.logs_status_more)) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null, Modifier.size(18.dp)) },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            listOf(StatusFilter.Default, StatusFilter.Error).forEach { status ->
                DropdownMenuItem(
                    text = { Text(statusLabel(status)) },
                    onClick = { open = false; onSelect(status) },
                    trailingIcon = { if (status == selected) Icon(Icons.Filled.Check, contentDescription = null) },
                )
            }
        }
    }
}

@Composable
private fun deviceName(row: AnalyticsRow): String =
    if (row.key == UNIDENTIFIED) stringResource(R.string.overview_unidentified_device) else row.label ?: row.key

private const val UNIDENTIFIED = "__UNIDENTIFIED__"

@Composable
private fun DeviceFilterChip(selected: String?, devices: List<AnalyticsRow>, onSelect: (String?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val selectedName = selected?.let { id -> devices.firstOrNull { it.key == id }?.let { deviceName(it) } ?: id }
    Box {
        FilterChip(
            selected = selected != null,
            onClick = { open = true },
            label = {
                Text(
                    selectedName?.let { stringResource(R.string.overview_device_named, it) } ?: stringResource(R.string.overview_all_devices),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 200.dp),
                )
            },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null, Modifier.size(18.dp)) },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.overview_all_devices)) },
                onClick = { open = false; onSelect(null) },
                trailingIcon = { if (selected == null) Icon(Icons.Filled.Check, contentDescription = null) },
            )
            devices.forEach { device ->
                DropdownMenuItem(
                    text = { Text(deviceName(device)) },
                    onClick = { open = false; onSelect(device.key) },
                    trailingIcon = { if (selected == device.key) Icon(Icons.Filled.Check, contentDescription = null) },
                )
            }
        }
    }
}

@Composable
private fun Overflow(state: LogsUiState, actions: LogsActions) {
    var open by remember { mutableStateOf(false) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    val canEdit = LocalCanEdit.current
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.logs_more_options))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(if (state.absoluteTime) R.string.logs_time_relative else R.string.logs_time_absolute)) },
                leadingIcon = { Icon(Icons.Outlined.Schedule, contentDescription = null) },
                onClick = { open = false; actions.setAbsoluteTime(!state.absoluteTime) },
            )
            DropdownMenuItem(
                text = { Text(stringResource(if (state.downloading) R.string.logs_downloading else R.string.logs_download)) },
                leadingIcon = { Icon(Icons.Outlined.FileDownload, contentDescription = null) },
                enabled = !state.downloading,
                onClick = { open = false; actions.download() },
            )
            // Clearing logs changes the profile, so viewers do not get it.
            if (canEdit) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.logs_clear)) },
                    leadingIcon = { Icon(Icons.Outlined.DeleteSweep, contentDescription = null) },
                    onClick = { open = false; confirmClear = true },
                )
            }
        }
    }
    if (confirmClear) {
        ConfirmDialog(
            title = stringResource(R.string.logs_clear),
            text = stringResource(R.string.logs_clear_confirm),
            confirmVerb = stringResource(R.string.logs_clear),
            dismissLabel = stringResource(R.string.cancel),
            onConfirm = { confirmClear = false; actions.clearLogs() },
            onDismiss = { confirmClear = false },
        )
    }
}

@Composable
private fun LiveBanner(live: LiveState) {
    val text = when (live) {
        LiveState.Off -> null
        LiveState.Connecting -> stringResource(R.string.logs_live_connecting)
        LiveState.Connected -> stringResource(R.string.logs_live_connected)
        is LiveState.Reconnecting -> stringResource(R.string.logs_live_reconnecting, ((live.delayMillis + 999) / 1000).toInt())
        is LiveState.Stopped -> stringResource(R.string.logs_live_stopped, errorMessage(live.error))
    } ?: return
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

// ---- Rows ----

private data class StatusLook(val status: QueryStatus, val label: Int, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private fun look(status: String): StatusLook = when (status) {
    "blocked" -> StatusLook(QueryStatus.Blocked, R.string.status_blocked, Icons.Outlined.Block)
    "allowed" -> StatusLook(QueryStatus.Allowed, R.string.status_allowed, Icons.Outlined.CheckCircle)
    "error" -> StatusLook(QueryStatus.Default, R.string.logs_status_error, Icons.Outlined.ErrorOutline)
    else -> StatusLook(QueryStatus.Default, R.string.status_default, Icons.Outlined.Circle)
}

@Composable
private fun role(status: QueryStatus): StatusRole = when (status) {
    QueryStatus.Blocked -> AppTheme.status.blocked
    QueryStatus.Allowed -> AppTheme.status.allowed
    QueryStatus.Default -> AppTheme.status.neutral
}

@Composable
private fun formatTime(time: Instant, absolute: Boolean, now: Instant): String {
    if (!absolute) {
        if (now.toEpochMilli() - time.toEpochMilli() < DateUtils.MINUTE_IN_MILLIS) return stringResource(R.string.logs_just_now)
        return DateUtils.getRelativeTimeSpanString(time.toEpochMilli(), now.toEpochMilli(), DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE).toString()
    }
    val zone = ZoneId.systemDefault()
    val sameDay = time.atZone(zone).toLocalDate() == now.atZone(zone).toLocalDate()
    val formatter = remember(sameDay) {
        (if (sameDay) DateTimeFormatter.ofLocalizedTime(FormatStyle.MEDIUM) else DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT, FormatStyle.MEDIUM))
            .withZone(zone)
    }
    return formatter.format(time)
}

/**
 * One query on two lines. A 32dp tonal circle carries the status icon. The first line is
 * the domain, with the root domain in full contrast and its subdomain dimmer and cut from
 * the start, so the root always shows, then the time. The second line is the device and
 * protocol, with the reason as a pill when a list decided the answer. TalkBack reads it as
 * one sentence, with Block and Allow as actions.
 */
@Composable
private fun LogRow(entry: LogEntry, absolute: Boolean, now: Instant, selected: Boolean, devices: List<AnalyticsRow>, actions: LogsActions, onClick: () -> Unit) {
    val look = look(entry.status)
    val role = role(look.status)
    val statusText = stringResource(look.label)
    val deviceLabel = entry.device?.let { d -> d.name ?: devices.firstOrNull { it.key == d.id }?.label ?: d.id }
    val time = formatTime(entry.timestamp, absolute, now)
    val reason = entry.reasons.firstOrNull()?.name
    val meta = listOfNotNull(deviceLabel, entry.protocol).joinToString(" · ")
    val root = entry.root?.takeIf { entry.domain.endsWith(it) } ?: entry.domain
    val sub = entry.domain.removeSuffix(root)
    val canEdit = LocalCanEdit.current
    val description = stringResource(
        R.string.logs_row_description,
        statusText,
        entry.domain,
        time,
        listOfNotNull(deviceLabel?.let { stringResource(R.string.logs_row_from, it) }, reason?.let { stringResource(R.string.logs_row_by, it) }).joinToString(", "),
    )
    val blockLabel = stringResource(R.string.domain_block)
    val allowLabel = stringResource(R.string.domain_allow)
    val inspect = stringResource(R.string.logs_inspect)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .clickable(onClickLabel = inspect, onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clearAndSetSemantics {
                contentDescription = description
                if (canEdit) {
                    customActions = listOf(
                        CustomAccessibilityAction(blockLabel) { actions.addTo(ListKind.Denylist, entry.domain); true },
                        CustomAccessibilityAction(allowLabel) { actions.addTo(ListKind.Allowlist, entry.domain); true },
                    )
                }
            },
    ) {
        Box(Modifier.size(32.dp).clip(CircleShape).background(role.container), contentAlignment = Alignment.Center) {
            Icon(look.icon, contentDescription = null, tint = role.onContainer, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // A domain reads left to right in every language, so its two parts never swap
                // places in a right-to-left layout. It still sits on the layout's side.
                val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(Modifier.weight(1f), horizontalArrangement = if (rtl) Arrangement.End else Arrangement.Start) {
                    // The root is measured first, so only the subdomain is ever cut.
                    if (sub.isNotEmpty()) {
                        Text(
                            sub,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.StartEllipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                    Text(root, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.StartEllipsis)
                }
                }
                Text(
                    time,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    meta,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (reason != null) {
                    val pill = if (look.status == QueryStatus.Default) null else role
                    Surface(
                        color = pill?.container ?: MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = pill?.onContainer ?: MaterialTheme.colorScheme.onTertiaryContainer,
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Text(reason, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp).widthIn(max = 160.dp))
                    }
                }
            }
        }
    }
}

/**
 * With swipe-to-triage on (App Settings, Behavior) and edit rights, a row swipes right to
 * allow its domain and left to block it. Past 30% of the width a haptic snap says that
 * letting go will act. The row springs back, and the snackbar offers Undo.
 */
@Composable
private fun SwipeTriage(domain: String, actions: LogsActions, content: @Composable () -> Unit) {
    if (!LocalBehavior.current.swipeTriage || !LocalCanEdit.current) {
        content()
        return
    }
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val state = rememberSwipeToDismissBoxState(positionalThreshold = { it * 0.3f })
    LaunchedEffect(state.targetValue) {
        if (state.targetValue != SwipeToDismissBoxValue.Settled) haptics.threshold()
    }
    val status = AppTheme.status
    SwipeToDismissBox(
        state = state,
        onDismiss = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> actions.addTo(ListKind.Allowlist, domain)
                SwipeToDismissBoxValue.EndToStart -> actions.addTo(ListKind.Denylist, domain)
                SwipeToDismissBoxValue.Settled -> Unit
            }
            scope.launch { state.reset() }
        },
        backgroundContent = {
            val direction = state.dismissDirection
            val allow = direction == SwipeToDismissBoxValue.StartToEnd
            val role = if (allow) status.allowed else status.blocked
            if (direction != SwipeToDismissBoxValue.Settled) {
                Row(
                    Modifier.fillMaxSize().background(role.container).padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (allow) Arrangement.Start else Arrangement.End,
                ) {
                    Icon(if (allow) Icons.Outlined.CheckCircle else Icons.Outlined.Block, contentDescription = null, tint = role.onContainer)
                    Text(
                        stringResource(if (allow) R.string.domain_allow else R.string.domain_block),
                        color = role.onContainer,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                }
            }
        },
    ) {
        Box(Modifier.background(MaterialTheme.colorScheme.surface)) { content() }
    }
}

// ---- Detail pane ----

/**
 * The query inspector: the full domain (tap to copy) with its status, the quick actions,
 * then the technical details as one grouped card. In a sheet on phones, a pane on tablets.
 */
@Composable
private fun LogDetail(item: LogItem, state: LogsUiState, actions: LogsActions, onBack: (() -> Unit)?, sheet: Boolean = false) {
    val entry = item.entry
    val look = look(entry.status)
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    LaunchedEffect(entry.tracker) { entry.tracker?.let(actions::loadTracker) }
    Column(
        Modifier
            .fillMaxWidth()
            .let { if (sheet) it else it.fillMaxSize() }
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp, top = if (sheet) 0.dp else 16.dp)
            .widthIn(max = 640.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.navigate_back))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DomainIcon(entry.domain, size = 32.dp)
                StatusLabel(look.status, stringResource(look.label))
            }
            Text(
                bidiIsolate(entry.domain),
                style = AppTheme.text.mono.copy(fontSize = MaterialTheme.typography.titleLarge.fontSize, lineHeight = MaterialTheme.typography.titleLarge.lineHeight),
                modifier = Modifier
                    .clickable(onClickLabel = stringResource(R.string.domain_copy)) {
                        haptics.tick()
                        scope.launch { clipboard.setClipEntry(ClipEntry(android.content.ClipData.newPlainText(entry.domain, entry.domain))) }
                    }
                    .semantics { heading() },
            )
        }
        DomainActionButtons(entry.domain, actions, root = entry.root, blocked = look.status == QueryStatus.Blocked)
        val zone = ZoneId.systemDefault()
        val timeText = remember(entry.timestamp) {
            DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM).withZone(zone).format(entry.timestamp)
        }
        ListGroup(inset = 0.dp) {
            Field(R.string.logs_detail_time, timeText)
            entry.reasons.forEach { reason -> ReasonField(reason) }
            entry.root?.takeIf { it != entry.domain }?.let { Field(R.string.logs_detail_root, it, mono = true) }
            entry.device?.let { device ->
                Field(R.string.logs_detail_device, listOfNotNull(device.name ?: device.id, device.model).joinToString(" · "))
            }
            entry.clientIp?.let { Field(R.string.logs_detail_ip, it, mono = true) }
            entry.protocol?.let { Field(R.string.logs_detail_protocol, it) }
            Field(R.string.overview_encrypted, stringResource(if (entry.encrypted) R.string.logs_yes else R.string.logs_no))
        }
        entry.tracker?.let { id -> TrackerCard(id, state.trackers[id] ?: Section.Loading, actions) }
    }
}

/**
 * The rule that decided the query. When the rule lives in a Protection section, the row
 * opens it, so a blocklist or a security setting is one tap from the query it caught.
 */
@Composable
private fun ReasonField(reason: LogReason) {
    val section = reasonSection(reason.id)
    val open = LocalOpenSection.current
    val label = stringResource(R.string.logs_detail_reasons)
    ListItem(
        overlineContent = { Text(label) },
        headlineContent = { Text(reason.name) },
        trailingContent = section?.let { { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) } },
        modifier = if (section != null) Modifier.clickable(onClickLabel = stringResource(R.string.logs_open_rule, stringResource(section.label))) { open(section) } else Modifier,
    )
}

/** The Protection section that holds the rule behind a log reason, from its id. */
internal fun reasonSection(id: String): ProfileSection? {
    val key = id.lowercase()
    return when {
        key == "denylist" || key.startsWith("denylist:") -> ProfileSection.Denylist
        key == "allowlist" || key.startsWith("allowlist:") -> ProfileSection.Allowlist
        key.startsWith("blocklist") -> ProfileSection.Blocklists
        key.startsWith("native") || key.startsWith("disguised") || key.startsWith("privacy") -> ProfileSection.Privacy
        key.startsWith("security") || key.startsWith("threat") || key.startsWith("tld") -> ProfileSection.Security
        key.startsWith("parental") || key.startsWith("service") || key.startsWith("categor") || key.startsWith("safesearch") -> ProfileSection.ParentalControl
        else -> null
    }
}

@Composable
private fun Field(label: Int, value: String, mono: Boolean = false, tile: Boolean = true) {
    val labelText = stringResource(label)
    Column(Modifier.fillMaxWidth().padding(horizontal = if (tile) 16.dp else 0.dp, vertical = if (tile) 12.dp else 0.dp).semantics(mergeDescendants = true) { contentDescription = "$labelText, $value" }) {
        Text(labelText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (mono) MonoText(value, small = true) else Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun TrackerCard(id: String, section: Section<Tracker>, actions: LogsActions) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), shape = MaterialTheme.shapes.large, border = AppTheme.cardOutline, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.logs_detail_tracker), style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            when (section) {
                Section.Loading -> Skeleton(lines = 2)
                is Section.Failed -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(errorMessage(section.error), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = { actions.loadTracker(id) }) { Text(stringResource(R.string.retry)) }
                }
                is Section.Ready -> {
                    val tracker = section.value
                    Text(tracker.name, style = MaterialTheme.typography.bodyLarge)
                    tracker.category?.let { Field(R.string.logs_detail_category, it, tile = false) }
                    tracker.company?.let { company ->
                        Field(R.string.logs_detail_company, company.name, tile = false)
                        company.description?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        company.privacyUrl?.takeIf { it.startsWith("https://") }?.let { url ->
                            TextButton(onClick = { actions.openUrl(url) }) { Text(stringResource(R.string.logs_privacy_policy)) }
                        }
                    }
                }
            }
        }
    }
}
