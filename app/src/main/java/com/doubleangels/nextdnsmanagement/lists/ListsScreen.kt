package com.doubleangels.nextdnsmanagement.lists

import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.doubleangels.nextdnsmanagement.design.components.PastedUrlToHost
import kotlinx.coroutines.flow.drop
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.lazy.rememberLazyListState
import com.doubleangels.nextdnsmanagement.design.components.HighlightBox
import com.doubleangels.nextdnsmanagement.design.components.Highlight
import com.doubleangels.nextdnsmanagement.shell.LocalOpenDevice
import com.doubleangels.nextdnsmanagement.shell.LocalOpenDomain
import androidx.compose.material3.Surface
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.material.icons.outlined.WarningAmber
import com.doubleangels.nextdnsmanagement.design.components.segmentShape
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import com.doubleangels.nextdnsmanagement.design.components.SearchField
import androidx.compose.material3.TextButton
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import com.doubleangels.nextdnsmanagement.design.AppTheme
import androidx.compose.ui.semantics.heading
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.foundation.combinedClickable
import kotlinx.coroutines.launch
import java.time.LocalDate
import com.doubleangels.nextdnsmanagement.design.components.SwitchThumb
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

    /** Takes the domain off the opposite list, then adds it to [kind]. */
    fun move(kind: ListKind, text: String): AddOutcome = AddOutcome.Unavailable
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
fun ListsRoute(graph: AppGraph, account: AccountId, profile: ProfileSummary, kind: ListKind, modifier: Modifier = Modifier) {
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
            override fun move(kind: ListKind, text: String) = model.add(kind, text, moving = true)
            override fun setActive(kind: ListKind, domain: String, active: Boolean) = model.setActive(kind, domain, active)
            override fun remove(kind: ListKind, entry: ListEntry) = model.remove(kind, entry)
            override fun undo(removal: Removal) = model.undo(removal)
            override fun removalShown(id: Long) = model.removalShown(id)
            override fun failureShown(kind: ListKind, id: Long) { model.failureShown(kind, id) }
        }
    }
    ListsScreen(kind, state, actions, modifier)
}

private const val IMPORT_LIMIT = 4 * 1024 * 1024

/** A file name part from a profile name: letters, digits and dashes only. */
private fun fileSafe(name: String): String =
    name.lowercase().map { if (it.isLetterOrDigit()) it else '-' }.joinToString("").trim('-').take(40).ifEmpty { "profile" }

/**
 * The denylist or the allowlist of the profile, as a section of Protection. A search bar
 * filters the list, and Add Domain opens a sheet with a focused field.
 */
@Composable
fun ListsScreen(
    kind: ListKind,
    state: ListsUiState,
    actions: ListsActions,
    modifier: Modifier = Modifier,
    addOpen: Boolean = false,
) {
    val snackbar = remember { SnackbarHostState() }
    val canEdit = LocalCanEdit.current
    var adding by rememberSaveable { mutableStateOf(addOpen) }
    Messages(state, actions, snackbar)
    // The button shrinks to its icon while the list scrolls down, and grows back on the way up.
    var fabExpanded by remember { mutableStateOf(true) }
    val shrink = remember {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPreScroll(available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                if (available.y < -1f) fabExpanded = false else if (available.y > 1f) fabExpanded = true
                return androidx.compose.ui.geometry.Offset.Zero
            }
        }
    }
    Box(modifier.fillMaxSize().nestedScroll(shrink)) {
        ListPane(kind, state[kind], actions, onAdd = { adding = true })
        if (canEdit && state[kind].base is Section.Ready) {
            ExtendedFloatingActionButton(
                expanded = fabExpanded,
                onClick = { adding = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.lists_add_domain)) },
                modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(16.dp),
            )
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 80.dp))
    }
    if (adding) AddDomainSheet(kind, actions, onDismiss = { adding = false })
}

/**
 * Adds one domain, or several pasted at once. The field is focused on open, and says
 * while typing what NextDNS will do with the text.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddDomainSheet(kind: ListKind, actions: ListsActions, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
        AddDomainForm(kind, actions, onDismiss)
    }
}

/**
 * The domain is already on the opposite list, where the allowlist would win. A quiet
 * amber notice explains, with the fix as one button.
 */
@Composable
private fun ConflictNotice(other: ListKind, onMove: () -> Unit) {
    val warning = AppTheme.status.warning
    Surface(color = warning.container, contentColor = warning.onContainer, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                Icon(Icons.Outlined.WarningAmber, contentDescription = null, modifier = Modifier.padding(top = 2.dp).size(20.dp))
                Text(
                    stringResource(if (other == ListKind.Allowlist) R.string.lists_conflict_allowlist else R.string.lists_conflict_denylist),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            TextButton(
                onClick = onMove,
                colors = ButtonDefaults.textButtonColors(contentColor = warning.onContainer),
                modifier = Modifier.align(Alignment.End),
            ) { Text(stringResource(if (other == ListKind.Allowlist) R.string.lists_move_from_allowlist else R.string.lists_move_from_denylist)) }
        }
    }
}

/** The sheet's content, apart so previews can show it: bottom sheets do not render there. */
@Composable
internal fun AddDomainForm(kind: ListKind, actions: ListsActions, onDismiss: () -> Unit, autofocus: Boolean = true, initial: String = "") {
    val field = rememberTextFieldState(initial)
    val text = field.text.toString()
    var multiple by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<AddOutcome?>(null) }
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.drop(1).collect { error = null } }
    val hint = remember(text) { if (multiple) null else patternHint(text) }
    val count = remember(text, multiple) { if (multiple) ListText.parse(text).domains.size else 0 }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (autofocus) focus.requestFocus() }

    fun submit(move: Boolean = false) {
        if (multiple) {
            if (actions.addAll(kind, text) != null) onDismiss()
            return
        }
        val outcome = if (move) actions.move(kind, text) else actions.add(kind, text)
        error = outcome.takeUnless { it == AddOutcome.Added }
        if (outcome == AddOutcome.Added) onDismiss()
    }

    run {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp).imePadding(),
        ) {
            Text(
                stringResource(if (kind == ListKind.Denylist) R.string.lists_add_to_denylist else R.string.lists_add_to_allowlist),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(if (kind == ListKind.Denylist) R.string.lists_denylist_help else R.string.lists_allowlist_help),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                state = field,
                // A pasted link becomes its hostname as it lands, so what is added is visible.
                inputTransformation = if (multiple) null else PastedUrlToHost,
                label = { Text(stringResource(if (multiple) R.string.lists_domains else R.string.lists_domain)) },
                lineLimits = if (multiple) TextFieldLineLimits.MultiLine(minHeightInLines = 4, maxHeightInLines = 8) else TextFieldLineLimits.SingleLine,
                isError = error is AddOutcome.Invalid,
                supportingText = when (val e = error) {
                    is AddOutcome.Invalid -> ({ Text(validationMessage(e.error)) })
                    AddOutcome.AlreadyListed -> ({ Text(stringResource(R.string.error_duplicate)) })
                    else -> when {
                        multiple -> ({ Text(stringResource(R.string.lists_paste_hint)) })
                        hint != null -> ({ Text(stringResource(hint)) })
                        else -> ({ Text(stringResource(R.string.lists_domain_hint)) })
                    }
                },
                textStyle = AppTheme.text.mono,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = if (multiple) ImeAction.Default else ImeAction.Done,
                    autoCorrectEnabled = false,
                ),
                onKeyboardAction = { if (!multiple) submit() },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            (error as? AddOutcome.InOtherList)?.let { conflict -> ConflictNotice(conflict.other) { submit(move = true) } }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = 48.dp)
                    .toggleable(value = multiple, role = Role.Switch) { multiple = it; error = null },
            ) {
                Text(stringResource(R.string.lists_paste_multiple), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Switch(checked = multiple, onCheckedChange = null, thumbContent = { SwitchThumb(multiple) })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                Button(onClick = ::submit, enabled = if (multiple) count > 0 else text.isNotBlank()) {
                    Text(if (multiple) pluralStringResource(R.plurals.lists_add_many, count, count) else stringResource(R.string.lists_add))
                }
            }
        }
    }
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
private fun ListPane(kind: ListKind, list: EditState<List<ListEntry>>, actions: ListsActions, onAdd: () -> Unit) {
    val canEdit = LocalCanEdit.current
    var text by rememberSaveable(kind) { mutableStateOf("") }
    var sort by rememberSaveable(kind) { mutableStateOf(ListSort.Newest) }
    var show by rememberSaveable(kind) { mutableStateOf(ListShow.All) }
    val entries = list.shown.valueOrNull.orEmpty()
    val query = text.trim().lowercase()
    val shown = remember(entries, query, sort, show) {
        entries
            .filter { query.isEmpty() || query in it.domain || query in displayDomain(it.domain) }
            .filter { show == ListShow.All || it.active == (show == ListShow.On) }
            .let { if (sort == ListSort.Name) it.sortedBy { e -> displayDomain(e.domain) } else it }
    }

    Column(Modifier.fillMaxSize()) {
        SearchField(
            value = text,
            onValueChange = { text = it },
            placeholder = stringResource(R.string.lists_search),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        ListTools(kind, sort, show, canEdit, entries.isNotEmpty(), onSort = { sort = it }, onShow = { show = it }, actions = actions)
        AppPullToRefresh(isRefreshing = list.refreshing, onRefresh = { actions.refresh(kind) }, modifier = Modifier.weight(1f)) {
            when (val base = list.base) {
                Section.Loading -> Skeleton(Modifier.fillMaxWidth(), lines = 6)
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
                            // Says which list is empty and what adding to it does, with the way to add.
                            MessageState(
                                icon = if (kind == ListKind.Denylist) Icons.Outlined.Block else Icons.Outlined.CheckCircle,
                                title = stringResource(if (kind == ListKind.Denylist) R.string.lists_empty_denylist else R.string.lists_empty_allowlist),
                                body = if (canEdit) stringResource(if (kind == ListKind.Denylist) R.string.lists_empty_denylist_body else R.string.lists_empty_allowlist_body) else "",
                                actionLabel = if (canEdit) stringResource(R.string.lists_add_domain) else null,
                                onAction = onAdd,
                            )
                        } else {
                            MessageState(icon = Icons.Outlined.SearchOff, title = stringResource(R.string.lists_no_match), body = "")
                        }
                    }
                } else {
                    // Segmented tiles: 20dp round at the ends, 4dp inside, 2dp of canvas between.
                    // A jump from a query scrolls to the entry that decided it, which then pulses.
                    val listState = rememberLazyListState()
                    val target by Highlight.target.collectAsStateWithLifecycle()
                    LaunchedEffect(target, shown) {
                        val index = shown.indexOfFirst { Highlight.matches(it.domain, target) }
                        if (index >= 0) listState.animateScrollToItem(index)
                    }
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                    ) {
                        itemsIndexed(shown, key = { _, entry -> entry.domain }) { index, entry ->
                            HighlightBox(entry.domain, Modifier.clip(segmentShape(index, shown.size)).animateItem()) {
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
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            trailingContent = {
                if (canEdit) {
                    Switch(checked = entry.active, onCheckedChange = { actions.setActive(kind, entry.domain, it) }, thumbContent = { SwitchThumb(entry.active) })
                } else {
                    StateText(entry.active)
                }
            },
            modifier = modifier,
        ) { MonoText(shownDomain, selectable = false, maxLines = 2) }
    }
    val removeLabel = stringResource(R.string.lists_remove)
    val menuLabel = stringResource(R.string.lists_entry_options)
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var menuOpen by remember { mutableStateOf(false) }
    val openDomain = LocalOpenDomain.current
    // A tap opens the domain's details, with its recent traffic. Touch and hold opens the
    // options, so a horizontal swipe always changes the list.
    Box {
        row(
            Modifier
                .combinedClickable(onClickLabel = stringResource(R.string.domain_details), onLongClickLabel = menuLabel, onLongClick = { menuOpen = true }, onClick = { openDomain(entry.domain) })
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
