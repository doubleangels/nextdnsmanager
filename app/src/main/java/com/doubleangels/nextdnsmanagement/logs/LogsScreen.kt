@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3AdaptiveApi::class)

package com.doubleangels.nextdnsmanagement.logs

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
}

/** A search other screens hand to Logs before opening it. */
object LogsRequest {
    val search = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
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
    Box(modifier.fillMaxSize()) {
        NavigableListDetailPaneScaffold(
            navigator = navigator,
            listPane = {
                AnimatedPane {
                    LogList(state, actions, selectedKey, clock) { item ->
                        scope.launch { navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, item.key) }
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
}

@Composable
private fun MessageEffect(message: LogsMessage?, snackbar: SnackbarHostState, actions: LogsActions) {
    val text = message?.let { messageText(it) }
    LaunchedEffect(message?.id) {
        if (message != null && text != null) {
            snackbar.showSnackbar(text)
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
                else -> LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    items(feed.items, key = { it.key }) { item ->
                        // Live queries slide in at the top instead of jumping the list.
                        Box(Modifier.animateItem()) {
                            LogRow(item.entry, state.absoluteTime, now, selected = item.key == selectedKey, devices = state.devices) { onOpen(item) }
                        }
                    }
                    item(key = "footer") { Footer(state, actions) }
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
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = state.search,
                onValueChange = actions::setSearch,
                placeholder = { Text(stringResource(R.string.logs_search)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.search.isNotEmpty()) {
                        IconButton(onClick = { actions.setSearch("") }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.logs_clear_search))
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Search),
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.weight(1f),
            )
            SavedFiltersButton(state, actions)
            Overflow(state, actions)
        }
        // Three chips that fit a phone. Saved filters sit by the search, raw queries in the menu.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val live = state.feed.live
            val liveOn = live != LiveState.Off && live !is LiveState.Stopped
            FilterChip(
                selected = liveOn,
                onClick = { actions.setLive(!liveOn) },
                label = { Text(stringResource(R.string.logs_live)) },
                leadingIcon = {
                    Icon(
                        Icons.Filled.FiberManualRecord,
                        contentDescription = null,
                        tint = if (live == LiveState.Connected) AppTheme.status.blocked.color else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp),
                    )
                },
            )
            StatusFilterChip(filter.status) { status -> actions.setFilter { it.copy(status = status) } }
            DeviceFilterChip(filter.device, state.devices) { device -> actions.setFilter { it.copy(device = device) } }
            if (filter.raw) {
                InputChip(
                    selected = true,
                    onClick = { actions.setFilter { it.copy(raw = false) } },
                    label = { Text(stringResource(R.string.logs_raw)) },
                    trailingIcon = { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.logs_raw_off), Modifier.size(18.dp)) },
                )
            }
        }
    }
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
        FilterChip(
            selected = selected != StatusFilter.All,
            onClick = { open = true },
            label = { Text(stringResource(R.string.logs_status_named, statusLabel(selected))) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null, Modifier.size(18.dp)) },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            StatusFilter.entries.forEach { status ->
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
                text = { Text(stringResource(R.string.logs_raw)) },
                leadingIcon = { Icon(Icons.Outlined.Code, contentDescription = null) },
                trailingIcon = { if (state.feed.filter.raw) Icon(Icons.Filled.Check, contentDescription = null) },
                onClick = { open = false; actions.setFilter { it.copy(raw = !it.raw) } },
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

@Composable
private fun LogRow(entry: LogEntry, absolute: Boolean, now: Instant, selected: Boolean, devices: List<AnalyticsRow>, onClick: () -> Unit) {
    val look = look(entry.status)
    val role = role(look.status)
    val statusText = stringResource(look.label)
    val deviceLabel = entry.device?.let { d -> d.name ?: devices.firstOrNull { it.key == d.id }?.label ?: d.id }
    val time = formatTime(entry.timestamp, absolute, now)
    // The reason takes the status colour, so why a query was blocked or allowed reads at a glance.
    val reason = entry.reasons.firstOrNull()?.name
    val meta = listOfNotNull(time, deviceLabel).joinToString(" · ")
    val reasonColor = if (look.status == QueryStatus.Default) MaterialTheme.colorScheme.onSurfaceVariant else role.color
    val supporting = buildAnnotatedString {
        append(meta)
        if (reason != null) {
            if (meta.isNotEmpty()) append(" · ")
            withStyle(SpanStyle(color = reasonColor)) { append(reason) }
        }
    }
    ListItem(
        leadingContent = {
            // The favicon, with the status as a badge so blocked rows still stand out (D7).
            Box(Modifier.size(32.dp)) {
                DomainIcon(entry.domain, Modifier.align(Alignment.TopStart), size = 26.dp)
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, modifier = Modifier.align(Alignment.BottomEnd)) {
                    Icon(look.icon, contentDescription = statusText, tint = role.color, modifier = Modifier.padding(1.dp).size(14.dp))
                }
            }
        },
        supportingContent = { Text(supporting, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        colors = if (selected) {
            androidx.compose.material3.ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        } else {
            androidx.compose.material3.ListItemDefaults.colors()
        },
        modifier = Modifier.clickable(onClick = onClick),
    ) { MonoText(entry.domain, selectable = false, maxLines = 1) }
}

// ---- Detail pane ----

@Composable
private fun LogDetail(item: LogItem, state: LogsUiState, actions: LogsActions, onBack: (() -> Unit)?) {
    val entry = item.entry
    val look = look(entry.status)
    val canEdit = LocalCanEdit.current
    LaunchedEffect(entry.tracker) { entry.tracker?.let(actions::loadTracker) }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .widthIn(max = 640.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.navigate_back))
                }
            }
            Text(stringResource(R.string.logs_detail_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        }
        MonoText(entry.domain)
        StatusLabel(look.status, stringResource(look.label))
        val zone = ZoneId.systemDefault()
        val timeText = remember(entry.timestamp) {
            DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM).withZone(zone).format(entry.timestamp)
        }
        Field(R.string.logs_detail_time, timeText)
        if (entry.reasons.isNotEmpty()) Field(R.string.logs_detail_reasons, entry.reasons.joinToString("\n") { it.name })
        entry.root?.takeIf { it != entry.domain }?.let { Field(R.string.logs_detail_root, it, mono = true) }
        entry.device?.let { device ->
            Field(R.string.logs_detail_device, listOfNotNull(device.name ?: device.id, device.model).joinToString(" · "))
        }
        entry.clientIp?.let { Field(R.string.logs_detail_ip, it, mono = true) }
        entry.protocol?.let { Field(R.string.logs_detail_protocol, it) }
        Field(R.string.overview_encrypted, stringResource(if (entry.encrypted) R.string.logs_yes else R.string.logs_no))
        entry.tracker?.let { id -> TrackerCard(id, state.trackers[id] ?: Section.Loading, actions) }
        HorizontalDivider()
        // Block and Allow need edit rights. Watch and Copy stay on this device, so viewers get them too.
        DomainActionButtons(entry.domain, actions)
    }
}

@Composable
private fun Field(label: Int, value: String, mono: Boolean = false) {
    val labelText = stringResource(label)
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = "$labelText, $value" }) {
        Text(labelText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (mono) MonoText(value, small = true) else Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun TrackerCard(id: String, section: Section<Tracker>, actions: LogsActions) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), modifier = Modifier.fillMaxWidth()) {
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
                    tracker.category?.let { Field(R.string.logs_detail_category, it) }
                    tracker.company?.let { company ->
                        Field(R.string.logs_detail_company, company.name)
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
