package com.doubleangels.nextdnsmanagement.lists

import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.foundation.combinedClickable
import kotlinx.coroutines.launch
import java.time.LocalDate
import com.doubleangels.nextdnsmanagement.core.lists.ListText
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.annotation.StringRes
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import com.doubleangels.nextdnsmanagement.design.components.AppPullToRefresh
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

    /** Adds every domain in [text] at once. */
    fun addAll(kind: ListKind, text: String): BulkResult? = null
    fun bulkShown(id: Long) {}

    /** Opens "Save as" for the list as a text file. */
    fun export(kind: ListKind) {}

    /** Opens a text file and adds the domains in it. */
    fun import(kind: ListKind) {}
}

@Composable
fun ListsRoute(graph: AppGraph, account: AccountId, profile: ProfileSummary, modifier: Modifier = Modifier) {
    val model = viewModel { ListsViewModel(graph) }
    val state by model.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(account, profile.id) {
        model.show(profile.id)
        onStopOrDispose { }
    }
    val context = LocalContext.current
    var pending by rememberSaveable { mutableStateOf<ListKind?>(null) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val kind = pending
        pending = null
        val text = kind?.let(model::exportText)
        if (uri != null && text != null) {
            runCatching { context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) } }
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val kind = pending
        pending = null
        if (uri != null && kind != null) {
            // A list file is small. Anything past 4 MB is not one, so it is cut off there.
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.use { String(it.readNBytes(IMPORT_LIMIT)) }
            }.getOrNull()
            if (text != null) model.addAll(kind, text)
        }
    }
    val actions = remember(model, profile.name) {
        object : ListsActions {
            override fun addAll(kind: ListKind, text: String) = model.addAll(kind, text)
            override fun bulkShown(id: Long) = model.bulkShown(id)
            override fun export(kind: ListKind) {
                pending = kind
                save.launch("nextdns-${kind.wire}-${fileSafe(profile.name)}-${LocalDate.now()}.txt")
            }
            override fun import(kind: ListKind) {
                pending = kind
                open.launch(arrayOf("text/*"))
            }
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

private const val IMPORT_LIMIT = 4 * 1024 * 1024

/** A file name part from a profile name: letters, digits and dashes only. */
private fun fileSafe(name: String): String =
    name.lowercase().map { if (it.isLetterOrDigit()) it else '-' }.joinToString("").trim('-').take(40).ifEmpty { "profile" }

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
                            // Swipe between the three lists, or tap a tab. Rows of a list keep their own swipe to remove.
                            val pager = rememberPagerState(initialPage = listTabs.indexOf(list)) { listTabs.size }
                            val scope = rememberCoroutineScope()
                            LaunchedEffect(pager.currentPage) { list = listTabs[pager.currentPage] }
                            SecondaryTabRow(selectedTabIndex = pager.currentPage) {
                                listTabs.forEachIndexed { index, entry ->
                                    Tab(
                                        selected = pager.currentPage == index,
                                        onClick = { scope.launch { pager.animateScrollToPage(index) } },
                                        text = { Text(tabLabel(entry, state, blocklists), maxLines = 2, textAlign = TextAlign.Center) },
                                    )
                                }
                            }
                            HorizontalPager(pager, Modifier.fillMaxSize(), key = { listTabs[it] }) { index ->
                                TabContent(listTabs[index], state, actions, blocklists, onOpenSection)
                            }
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
    val bulk = state.bulk
    val bulkText = bulk?.let { bulkMessage(it) }
    LaunchedEffect(bulk?.id) {
        if (bulk != null && bulkText != null) {
            snackbar.showSnackbar(bulkText, duration = SnackbarDuration.Long)
            actions.bulkShown(bulk.id)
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
    var sort by rememberSaveable(kind) { mutableStateOf(ListSort.Newest) }
    var show by rememberSaveable(kind) { mutableStateOf(ListShow.All) }
    val entries = list.shown.valueOrNull.orEmpty()
    val query = text.trim().lowercase()
    // A paste of several domains adds them all at once.
    val many = remember(text) { text.trim().let { t -> t.any { it == '\n' || it == ',' || it == ' ' } && ListText.parse(t).domains.size > 1 } }
    val manyCount = if (many) ListText.parse(text).domains.size else 0
    val hint = remember(text) { patternHint(text) }
    val shown = remember(entries, query, sort, show, many) {
        entries
            .filter { if (many || query.isEmpty()) true else query in it.domain || query in displayDomain(it.domain) }
            .filter { show == ListShow.All || it.active == (show == ListShow.On) }
            .let { if (sort == ListSort.Name) it.sortedBy { e -> displayDomain(e.domain) } else it }
    }

    fun submit() {
        if (many) {
            if (actions.addAll(kind, text) != null) text = ""
            return
        }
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
                    else -> when {
                        many && canEdit -> ({ Text(pluralStringResource(R.plurals.lists_add_many, manyCount, manyCount)) })
                        hint != null -> ({ Text(stringResource(hint)) })
                        else -> null
                    }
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
        ListTools(kind, sort, show, canEdit, entries.isNotEmpty(), onSort = { sort = it }, onShow = { show = it }, actions = actions)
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
                            // Says which list is empty and what adding to it does.
                            MessageState(
                                icon = Icons.Outlined.Inbox,
                                title = stringResource(if (kind == ListKind.Denylist) R.string.lists_empty_denylist else R.string.lists_empty_allowlist),
                                body = if (canEdit) stringResource(if (kind == ListKind.Denylist) R.string.lists_empty_denylist_body else R.string.lists_empty_allowlist_body) else "",
                            )
                        } else {
                            MessageState(icon = Icons.Outlined.SearchOff, title = stringResource(R.string.lists_no_match), body = "")
                        }
                    }
                } else {
                    // One rounded panel, with a hairline between rows.
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 80.dp)) {
                        itemsIndexed(shown, key = { _, entry -> entry.domain }) { index, entry ->
                            val outer = 20.dp
                            val inner = 0.dp
                            val shape = RoundedCornerShape(
                                topStart = if (index == 0) outer else inner,
                                topEnd = if (index == 0) outer else inner,
                                bottomStart = if (index == shown.lastIndex) outer else inner,
                                bottomEnd = if (index == shown.lastIndex) outer else inner,
                            )
                            Box(Modifier.clip(shape).animateItem()) {
                                EntryRow(kind, entry, canEdit, actions)
                                if (index > 0) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                        modifier = Modifier.align(Alignment.TopCenter).padding(start = 56.dp),
                                    )
                                }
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
    val removeLabel = stringResource(R.string.lists_remove)
    val menuLabel = stringResource(R.string.lists_entry_options)
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var menuOpen by remember { mutableStateOf(false) }
    // Touch and hold opens the options, so a horizontal swipe always changes the list.
    Box {
        row(
            Modifier
                .combinedClickable(onClickLabel = null, onLongClickLabel = menuLabel, onLongClick = { menuOpen = true }, onClick = {})
                .semantics {
                    if (canEdit) customActions = listOf(CustomAccessibilityAction(removeLabel) { actions.remove(kind, entry); true })
                },
        )
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, offset = DpOffset(24.dp, 0.dp)) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.domain_copy)) },
                leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                onClick = {
                    menuOpen = false
                    scope.launch { clipboard.setClipEntry(ClipEntry(android.content.ClipData.newPlainText(entry.domain, entry.domain))) }
                },
            )
            if (canEdit) {
                DropdownMenuItem(
                    text = { Text(removeLabel, color = MaterialTheme.colorScheme.error) },
                    leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                    onClick = {
                        menuOpen = false
                        actions.remove(kind, entry)
                    },
                )
            }
        }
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

enum class ListSort { Newest, Name }
enum class ListShow { All, On, Off }

/**
 * NextDNS lists take plain domains, and each covers its subdomains. A leading `*.`
 * is dropped when added, and pattern characters are not accepted, so say so while typing.
 */
@StringRes
private fun patternHint(text: String): Int? {
    val t = text.trim()
    return when {
        t.startsWith("*.") && '*' !in t.drop(2) -> R.string.lists_hint_wildcard
        t.any { it in "*^$|()[]{}\\+?" } -> R.string.lists_hint_pattern
        else -> null
    }
}

@Composable
private fun bulkMessage(result: BulkResult): String {
    val parts = mutableListOf(pluralStringResource(R.plurals.lists_bulk_added, result.added, result.added))
    if (result.alreadyListed > 0) parts += pluralStringResource(R.plurals.lists_bulk_listed, result.alreadyListed, result.alreadyListed)
    if (result.rejected > 0) parts += pluralStringResource(R.plurals.lists_bulk_rejected, result.rejected, result.rejected)
    return parts.joinToString(" ")
}

/** Sort, a filter on the state of entries, and export and import. */
@Composable
private fun ListTools(
    kind: ListKind,
    sort: ListSort,
    show: ListShow,
    canEdit: Boolean,
    hasEntries: Boolean,
    onSort: (ListSort) -> Unit,
    onShow: (ListShow) -> Unit,
    actions: ListsActions,
) {
    var sortOpen by remember { mutableStateOf(false) }
    var showOpen by remember { mutableStateOf(false) }
    var moreOpen by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
    ) {
        Box {
            FilterChip(
                selected = sort != ListSort.Newest,
                onClick = { sortOpen = true },
                label = { Text(stringResource(if (sort == ListSort.Name) R.string.lists_sort_name else R.string.lists_sort_newest)) },
                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Sort, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) },
            )
            DropdownMenu(expanded = sortOpen, onDismissRequest = { sortOpen = false }) {
                ListSort.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(stringResource(if (option == ListSort.Name) R.string.lists_sort_name else R.string.lists_sort_newest)) },
                        onClick = { sortOpen = false; onSort(option) },
                        trailingIcon = { if (option == sort) Icon(Icons.Outlined.Check, contentDescription = null) },
                    )
                }
            }
        }
        Box {
            FilterChip(
                selected = show != ListShow.All,
                onClick = { showOpen = true },
                label = { Text(stringResource(R.string.lists_show_named, stringResource(show.label()))) },
                leadingIcon = { Icon(Icons.Outlined.FilterList, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) },
            )
            DropdownMenu(expanded = showOpen, onDismissRequest = { showOpen = false }) {
                ListShow.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(stringResource(option.label())) },
                        onClick = { showOpen = false; onShow(option) },
                        trailingIcon = { if (option == show) Icon(Icons.Outlined.Check, contentDescription = null) },
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Box {
            IconButton(onClick = { moreOpen = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.lists_more, stringResource(if (kind == ListKind.Denylist) R.string.lists_denylist else R.string.lists_allowlist)))
            }
            DropdownMenu(expanded = moreOpen, onDismissRequest = { moreOpen = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.lists_export)) },
                    leadingIcon = { Icon(Icons.Outlined.FileUpload, contentDescription = null) },
                    enabled = hasEntries,
                    onClick = { moreOpen = false; actions.export(kind) },
                )
                if (canEdit) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.lists_import)) },
                        leadingIcon = { Icon(Icons.Outlined.FileDownload, contentDescription = null) },
                        onClick = { moreOpen = false; actions.import(kind) },
                    )
                }
            }
        }
    }
}

@StringRes
private fun ListShow.label(): Int = when (this) {
    ListShow.All -> R.string.lists_show_all
    ListShow.On -> R.string.lists_show_on
    ListShow.Off -> R.string.lists_show_off
}
