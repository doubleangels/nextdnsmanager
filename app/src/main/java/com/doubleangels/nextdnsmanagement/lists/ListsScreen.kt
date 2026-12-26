package com.doubleangels.nextdnsmanagement.lists

import androidx.compose.ui.text.style.TextAlign
import com.doubleangels.nextdnsmanagement.shell.LocalOpenSection
import com.doubleangels.nextdnsmanagement.shell.ProfileSection
import com.doubleangels.nextdnsmanagement.shell.ProfileHub
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.material3.ListItemDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import com.doubleangels.nextdnsmanagement.design.components.AppPullToRefresh
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.doubleangels.nextdnsmanagement.AppGraph
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.design.favicon.DomainIcon
import com.doubleangels.nextdnsmanagement.core.analytics.Section
import com.doubleangels.nextdnsmanagement.core.api.ListEntry
import com.doubleangels.nextdnsmanagement.core.api.ListKind
import com.doubleangels.nextdnsmanagement.core.session.ProfileSummary
import com.doubleangels.nextdnsmanagement.core.edit.EditState
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.design.components.MessageState
import com.doubleangels.nextdnsmanagement.design.components.MonoText
import com.doubleangels.nextdnsmanagement.design.components.Skeleton
import com.doubleangels.nextdnsmanagement.design.components.errorMessage
import com.doubleangels.nextdnsmanagement.design.components.validationMessage
import com.doubleangels.nextdnsmanagement.profile.StateText
import com.doubleangels.nextdnsmanagement.shell.LocalCanEdit
import java.net.IDN

/** What the Lists screen asks of its owner. Defaults do nothing, for previews. */
interface ListsActions {
    fun refresh(kind: ListKind) {}
    fun add(kind: ListKind, text: String): AddOutcome = AddOutcome.Unavailable
    fun setActive(kind: ListKind, domain: String, active: Boolean) {}
    fun remove(kind: ListKind, entry: ListEntry) {}
    fun undo(removal: Removal) {}
    fun removalShown(id: Long) {}
    fun failureShown(kind: ListKind, id: Long) {}
}

@Composable
fun ListsRoute(graph: AppGraph, account: AccountId, profile: ProfileSummary, modifier: Modifier = Modifier) {
    val model = viewModel { ListsViewModel(graph) }
    val state by model.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(account, profile.id) {
        model.show(profile.id)
        onStopOrDispose { }
    }
    val actions = remember(model) {
        object : ListsActions {
            override fun refresh(kind: ListKind) { model.refresh(kind) }
            override fun add(kind: ListKind, text: String) = model.add(kind, text)
            override fun setActive(kind: ListKind, domain: String, active: Boolean) = model.setActive(kind, domain, active)
            override fun remove(kind: ListKind, entry: ListEntry) = model.remove(kind, entry)
            override fun undo(removal: Removal) = model.undo(removal)
            override fun removalShown(id: Long) = model.removalShown(id)
            override fun failureShown(kind: ListKind, id: Long) { model.failureShown(kind, id) }
        }
    }
    ListsScreen(state, actions, modifier, blocklists = rememberBlocklists(graph, account, profile), onOpenSection = LocalOpenSection.current)
}

/** The tabs of Filtering: the NextDNS blocklists the profile uses, its own two lists, then its settings. */
enum class ListsTab(val kind: ListKind?) { Blocklists(null), Denylist(ListKind.Denylist), Allowlist(ListKind.Allowlist), Profile(null) }

/** The three lists, shown under the Lists tab. */
private val listTabs = ListsTab.entries.filter { it != ListsTab.Profile }

/**
 * Filtering: two primary tabs, Lists and Profile. Under Lists, phones switch between
 * the blocklists, the denylist and the allowlist with secondary tabs, and wide windows
 * show the three side by side (section 9.2). Profile opens the profile's settings.
 */
@Composable
fun ListsScreen(
    state: ListsUiState,
    actions: ListsActions,
    modifier: Modifier = Modifier,
    initialTab: ListsTab = ListsTab.Blocklists,
    blocklists: BlocklistsUi = BlocklistsUi(),
    onOpenSection: (ProfileSection) -> Unit = {},
) {
    val snackbar = remember { SnackbarHostState() }
    Messages(state, actions, snackbar)
    Box(modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth >= 840.dp
            var profile by rememberSaveable { mutableStateOf(initialTab == ListsTab.Profile) }
            var list by rememberSaveable { mutableStateOf(if (initialTab == ListsTab.Profile) ListsTab.Blocklists else initialTab) }
            Column(Modifier.fillMaxSize()) {
                PrimaryTabRow(selectedTabIndex = if (profile) 1 else 0) {
                    Tab(selected = !profile, onClick = { profile = false }, text = { Text(stringResource(R.string.tab_lists)) })
                    Tab(selected = profile, onClick = { profile = true }, text = { Text(stringResource(R.string.tab_profile)) })
                }
                SlidingTabs(if (profile) 1 else 0) { shown ->
                    when {
                        shown == 1 -> ProfileHub(onOpen = onOpenSection, modifier = Modifier.fillMaxSize())
                        wide -> Row(Modifier.fillMaxSize()) {
                            listTabs.forEachIndexed { index, tab ->
                                if (index > 0) VerticalDivider()
                                Column(Modifier.weight(1f).fillMaxHeight()) {
                                    Text(
                                        tabLabel(tab, state, blocklists),
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp),
                                    )
                                    TabContent(tab, state, actions, blocklists, onOpenSection)
                                }
                            }
                        }
                        else -> Column(Modifier.fillMaxSize()) {
                            SecondaryTabRow(selectedTabIndex = listTabs.indexOf(list)) {
                                listTabs.forEach { entry ->
                                    Tab(
                                        selected = list == entry,
                                        onClick = { list = entry },
                                        text = { Text(tabLabel(entry, state, blocklists), maxLines = 2, textAlign = TextAlign.Center) },
                                    )
                                }
                            }
                            SlidingTabs(listTabs.indexOf(list)) { index -> TabContent(listTabs[index], state, actions, blocklists, onOpenSection) }
                        }
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

/** Tabs slide toward the one picked, as a pager would. */
@Composable
private fun SlidingTabs(index: Int, content: @Composable (Int) -> Unit) {
    AnimatedContent(
        targetState = index,
        transitionSpec = {
            val sign = if (targetState > initialState) 1 else -1
            (slideInHorizontally(tween(260)) { sign * it / 10 } + fadeIn(tween(200, delayMillis = 60))) togetherWith
                (slideOutHorizontally(tween(260)) { -sign * it / 10 } + fadeOut(tween(90)))
        },
        label = "filtering tab",
    ) { shown -> content(shown) }
}

@Composable
private fun TabContent(tab: ListsTab, state: ListsUiState, actions: ListsActions, blocklists: BlocklistsUi, onOpenSection: (ProfileSection) -> Unit) {
    val kind = tab.kind
    when {
        kind != null -> ListPane(kind, state[kind], actions)
        tab == ListsTab.Blocklists -> BlocklistsPane(blocklists)
        else -> ProfileHub(onOpen = onOpenSection, modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun tabLabel(tab: ListsTab, state: ListsUiState, blocklists: BlocklistsUi): String {
    val name = stringResource(
        when (tab) {
            ListsTab.Denylist -> R.string.lists_denylist
            ListsTab.Allowlist -> R.string.lists_allowlist
            ListsTab.Blocklists -> R.string.privacy_blocklists
            ListsTab.Profile -> R.string.tab_profile
        },
    )
    val count = when (tab) {
        ListsTab.Profile -> null
        ListsTab.Blocklists -> blocklists.state.shown.valueOrNull?.blocklists?.size
        else -> tab.kind?.let { state[it].shown.valueOrNull?.size }
    } ?: return name
    return stringResource(R.string.lists_tab_count, name, count)
}

/** Shows refused edits, and offers to undo a removal. */
@Composable
private fun Messages(state: ListsUiState, actions: ListsActions, snackbar: SnackbarHostState) {
    ListKind.entries.forEach { kind ->
        val failure = state[kind].failure
        val text = failure?.let { errorMessage(it.error) }
        LaunchedEffect(kind, failure?.id) {
            if (failure != null && text != null) {
                snackbar.showSnackbar(text)
                actions.failureShown(kind, failure.id)
            }
        }
    }
    val removal = state.removal
    val removed = removal?.let { stringResource(R.string.lists_removed, displayDomain(it.entry.domain)) }
    val undo = stringResource(R.string.undo)
    LaunchedEffect(removal?.id) {
        if (removal != null && removed != null) {
            val result = snackbar.showSnackbar(removed, actionLabel = undo, duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) actions.undo(removal) else actions.removalShown(removal.id)
        }
    }
}

@Composable
private fun ListPane(kind: ListKind, list: EditState<List<ListEntry>>, actions: ListsActions) {
    val canEdit = LocalCanEdit.current
    // One field both filters the list and adds to it, so a duplicate shows before it is added.
    var text by rememberSaveable(kind) { mutableStateOf("") }
    var error by remember(kind) { mutableStateOf<AddOutcome?>(null) }
    val entries = list.shown.valueOrNull.orEmpty()
    val query = text.trim().lowercase()
    val shown = if (query.isEmpty()) entries else entries.filter { query in it.domain || query in displayDomain(it.domain) }

    fun submit() {
        val outcome = actions.add(kind, text)
        error = outcome.takeUnless { it == AddOutcome.Added }
        if (outcome == AddOutcome.Added) text = ""
    }

    Column(Modifier.fillMaxSize()) {
        Text(
            stringResource(if (kind == ListKind.Denylist) R.string.lists_denylist_help else R.string.lists_allowlist_help),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = {
                    text = it
                    error = null
                },
                label = { Text(stringResource(if (canEdit) R.string.lists_add_or_search else R.string.lists_search)) },
                singleLine = true,
                isError = error is AddOutcome.Invalid,
                supportingText = when (val e = error) {
                    is AddOutcome.Invalid -> ({ Text(validationMessage(e.error)) })
                    AddOutcome.AlreadyListed -> ({ Text(stringResource(R.string.error_duplicate)) })
                    else -> null
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = if (canEdit) ImeAction.Done else ImeAction.Search),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.weight(1f),
            )
            if (canEdit) {
                Button(
                    onClick = ::submit,
                    enabled = text.isNotBlank() && list.base is Section.Ready,
                    modifier = Modifier.padding(top = 10.dp).sizeIn(minHeight = 48.dp),
                ) {
                    Text(stringResource(R.string.lists_add))
                }
            }
        }
        AppPullToRefresh(isRefreshing = list.refreshing, onRefresh = { actions.refresh(kind) }, modifier = Modifier.weight(1f)) {
            when (val base = list.base) {
                Section.Loading -> Skeleton(Modifier.fillMaxWidth().padding(16.dp), lines = 6)
                is Section.Failed -> Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    MessageState(
                        icon = Icons.Outlined.ErrorOutline,
                        title = errorMessage(base.error),
                        body = "",
                        actionLabel = stringResource(R.string.retry),
                        onAction = { actions.refresh(kind) },
                    )
                }
                is Section.Ready -> if (shown.isEmpty()) {
                    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        if (entries.isEmpty()) {
                            MessageState(icon = Icons.Outlined.Inbox, title = stringResource(R.string.lists_empty), body = "")
                        } else {
                            MessageState(icon = Icons.Outlined.SearchOff, title = stringResource(R.string.lists_no_match), body = "")
                        }
                    }
                } else {
                    // Segmented rows: one rounded run of cards, with tighter corners where rows meet.
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 80.dp)) {
                        itemsIndexed(shown, key = { _, entry -> entry.domain }) { index, entry ->
                            val outer = 24.dp
                            val inner = 6.dp
                            val shape = RoundedCornerShape(
                                topStart = if (index == 0) outer else inner,
                                topEnd = if (index == 0) outer else inner,
                                bottomStart = if (index == shown.lastIndex) outer else inner,
                                bottomEnd = if (index == shown.lastIndex) outer else inner,
                            )
                            Box(Modifier.padding(vertical = 1.dp).clip(shape).animateItem()) {
                                EntryRow(kind, entry, canEdit, actions)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EntryRow(kind: ListKind, entry: ListEntry, canEdit: Boolean, actions: ListsActions) {
    val shownDomain = displayDomain(entry.domain)
    val row = @Composable { modifier: Modifier ->
        ListItem(
            leadingContent = { DomainIcon(entry.domain) },
            supportingContent = if (shownDomain != entry.domain) ({ MonoText(entry.domain, small = true, maxLines = 1) }) else null,
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            trailingContent = {
                if (canEdit) {
                    Switch(checked = entry.active, onCheckedChange = { actions.setActive(kind, entry.domain, it) })
                } else {
                    StateText(entry.active)
                }
            },
            modifier = modifier,
        ) { MonoText(shownDomain, maxLines = 2) }
    }
    if (!canEdit) {
        row(Modifier)
        return
    }
    val removeLabel = stringResource(R.string.lists_remove)
    val state = rememberSwipeToDismissBoxState()
    SwipeToDismissBox(
        state = state,
        backgroundContent = {
            Box(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer).padding(horizontal = 24.dp),
                contentAlignment = if (state.dismissDirection == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
            }
        },
        onDismiss = { actions.remove(kind, entry) },
    ) {
        // Swiping is not available to everyone, so removing is also an accessibility action.
        row(Modifier.semantics { customActions = listOf(CustomAccessibilityAction(removeLabel) { actions.remove(kind, entry); true }) })
    }
}

/** The readable form of an entry: `xn--bcher-kva.example` shows as `bücher.example`. */
private fun displayDomain(ascii: String): String =
    if (ascii.split('.').none { it.startsWith("xn--") }) {
        ascii
    } else {
        try {
            IDN.toUnicode(ascii, IDN.USE_STD3_ASCII_RULES)
        } catch (_: IllegalArgumentException) {
            ascii
        }
    }
