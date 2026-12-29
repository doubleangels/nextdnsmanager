package com.doubleangels.nextdnsmanagement.insights

import com.doubleangels.nextdnsmanagement.design.components.HighlightBox
import com.doubleangels.nextdnsmanagement.design.components.Highlight
import android.content.Intent
import android.text.format.DateUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.ManageSearch
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.doubleangels.nextdnsmanagement.AppGraph
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.core.analytics.Section
import com.doubleangels.nextdnsmanagement.core.api.AnalyticsRow
import com.doubleangels.nextdnsmanagement.core.api.ListKind
import com.doubleangels.nextdnsmanagement.core.api.LogEntry
import com.doubleangels.nextdnsmanagement.core.api.Tracker
import com.doubleangels.nextdnsmanagement.core.insights.HourBucket
import com.doubleangels.nextdnsmanagement.core.insights.Insight
import com.doubleangels.nextdnsmanagement.core.insights.Tally
import com.doubleangels.nextdnsmanagement.core.logs.LogFilter
import com.doubleangels.nextdnsmanagement.core.logs.StatusFilter
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.session.ProfileSummary
import com.doubleangels.nextdnsmanagement.design.AppTheme
import com.doubleangels.nextdnsmanagement.design.components.DomainStatusIcon
import com.doubleangels.nextdnsmanagement.design.components.ListGroup
import com.doubleangels.nextdnsmanagement.design.components.MessageState
import com.doubleangels.nextdnsmanagement.design.components.MonoText
import com.doubleangels.nextdnsmanagement.design.components.QueryStatus
import com.doubleangels.nextdnsmanagement.design.components.ShapedIcon
import com.doubleangels.nextdnsmanagement.design.components.Skeleton
import com.doubleangels.nextdnsmanagement.design.components.copyText
import com.doubleangels.nextdnsmanagement.design.components.copyTick
import com.doubleangels.nextdnsmanagement.design.components.deviceIcon
import com.doubleangels.nextdnsmanagement.design.components.errorMessage
import com.doubleangels.nextdnsmanagement.design.components.protocolIcon
import com.doubleangels.nextdnsmanagement.design.components.reasonIcon
import com.doubleangels.nextdnsmanagement.design.components.rememberHaptics
import com.doubleangels.nextdnsmanagement.design.favicon.DomainIcon
import com.doubleangels.nextdnsmanagement.domains.DomainActionButtons
import com.doubleangels.nextdnsmanagement.domains.DomainActions
import com.doubleangels.nextdnsmanagement.domains.DomainOutcome
import com.doubleangels.nextdnsmanagement.domains.domainOutcomeText
import com.doubleangels.nextdnsmanagement.logs.reasonSection
import com.doubleangels.nextdnsmanagement.shell.LocalCanEdit
import com.doubleangels.nextdnsmanagement.shell.LocalOpenDevice
import com.doubleangels.nextdnsmanagement.shell.LocalOpenDomain
import com.doubleangels.nextdnsmanagement.shell.LocalOpenLogsFiltered
import com.doubleangels.nextdnsmanagement.shell.LocalOpenSection
import java.text.NumberFormat
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

// ---- Domain ----

@Composable
fun DomainRoute(graph: AppGraph, account: AccountId, profile: ProfileSummary, domain: String, modifier: Modifier = Modifier) {
    val model = viewModel(key = "domain:${account.value}:${profile.id.value}:$domain") { DetailViewModel(graph, profile.id) }
    val state by model.domain.collectAsStateWithLifecycle()
    LaunchedEffect(domain) { model.loadDomain(domain) }
    val uri = LocalUriHandler.current
    val actions = remember(model) {
        object : DomainDetailActions {
            override fun addTo(kind: ListKind, domain: String) = model.addTo(kind, domain)
            override fun allowFor(domain: String, duration: Duration) = model.allowFor(domain, duration)
            override fun toggleWatch(domain: String) = model.toggleWatch(domain)
            override fun isWatched(domain: String) = graph.domainOps.watched(domain)
            override fun remove(listing: Listing) = model.removeListing(listing)
            override fun refresh() = model.loadDomain(domain, force = true)
            override fun openUrl(url: String) = uri.openUri(url)
            override fun messageShown(id: Long) = model.messageShown(id)
        }
    }
    DomainDetailScreen(domain, state, actions, modifier)
}

interface DomainDetailActions : DomainActions {
    fun remove(listing: Listing) {}
    fun refresh() {}
    fun openUrl(url: String) {}
    fun messageShown(id: Long) {}
}

/**
 * Everything about one domain: what it is, how often this profile asked for it in the
 * last week and how much was blocked, which devices asked, which rules decided, which of
 * its subdomains appeared, and the list entries that cover it, each one tap from acting.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DomainDetailScreen(domain: String, state: DomainDetailState, actions: DomainDetailActions, modifier: Modifier = Modifier, now: Instant = Instant.now()) {
    val snackbar = remember { SnackbarHostState() }
    DetailMessages(state.message, snackbar, actions::messageShown)
    val context = LocalContext.current
    val openDomain = LocalOpenDomain.current
    val openLogs = LocalOpenLogsFiltered.current
    val insight = state.insight.valueOrNull
    val root = rootOf(domain)
    val listings = state.listings.valueOrNull.orEmpty()
    val blocked = listings.any { it.kind == ListKind.Denylist && it.active } ||
        (listings.none { it.kind == ListKind.Allowlist && it.active } && insight != null && insight.blocked > insight.sampled / 2)
    Box(modifier.fillMaxSize()) {
        DetailColumn {
            item(key = "header") {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    DomainIcon(domain, size = 56.dp)
                    Column(Modifier.padding(start = 16.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        androidx.compose.foundation.text.selection.SelectionContainer {
                            Text(
                                com.doubleangels.nextdnsmanagement.design.components.bidiIsolate(domain),
                                style = AppTheme.text.mono.copy(fontSize = MaterialTheme.typography.titleLarge.fontSize, lineHeight = MaterialTheme.typography.titleLarge.lineHeight),
                                modifier = Modifier.semantics { heading() },
                            )
                        }
                        if (root != domain) {
                            Text(
                                stringResource(R.string.domain_part_of, root),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable(onClickLabel = stringResource(R.string.domain_details)) { openDomain(root) },
                            )
                        }
                        state.tracker?.valueOrNull?.let { tracker ->
                            Text(
                                listOfNotNull(tracker.name, tracker.company?.name).distinct().joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            item(key = "actions") {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DomainActionButtons(domain, actions, root = root, blocked = blocked)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DetailChip(Icons.Rounded.ManageSearch, R.string.domain_search_logs) { openLogs(LogFilter(search = domain)) }
                        DetailChip(Icons.Rounded.Share, R.string.share) { shareText(context, domain) }
                        DetailChip(Icons.Rounded.OpenInBrowser, R.string.domain_open_site) { actions.openUrl("https://$domain") }
                        DetailChip(Icons.Rounded.TravelExplore, R.string.domain_whois) { actions.openUrl("https://lookup.icann.org/en/lookup?name=$root") }
                    }
                }
            }
            sectionOf(state.insight, key = "stats", onRetry = actions::refresh) { value ->
                StatsRow(
                    listOf(
                        stringResource(R.string.domain_queries_week) to count(value.sampled, value.truncated),
                        stringResource(R.string.status_blocked) to percent(value.blockedShare),
                        stringResource(R.string.overview_devices) to count(value.devices.size, false),
                        stringResource(R.string.domain_last_seen) to (value.lastSeen?.let { relative(it, now) } ?: "–"),
                    ),
                )
            }
            insight?.let { value ->
                item(key = "activity") { ActivityCard(value.hours) }
            }
            item(key = "lists") {
                DetailCard(R.string.domain_on_lists) {
                    when (val section = state.listings) {
                        Section.Loading -> Skeleton(lines = 1)
                        is Section.Failed -> Text(errorMessage(section.error), style = MaterialTheme.typography.bodyMedium)
                        is Section.Ready -> if (section.value.isEmpty()) {
                            Text(stringResource(R.string.domain_not_listed), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            section.value.forEach { ListingRow(it, onRemove = { actions.remove(it) }) }
                        }
                    }
                }
            }
            insight?.takeIf { it.reasons.isNotEmpty() }?.let { value ->
                item(key = "reasons") { ReasonsCard(value.reasons, domain) }
            }
            insight?.takeIf { it.devices.isNotEmpty() }?.let { value ->
                item(key = "devices") {
                    val openDevice = LocalOpenDevice.current
                    TallyCard(R.string.overview_devices, value.devices, value.sampled, icon = { deviceIcon(it.label) }, onClick = { openDevice(it.key, it.label) })
                }
            }
            insight?.takeIf { it.domains.isNotEmpty() }?.let { value ->
                item(key = "subdomains") {
                    TallyCard(R.string.domain_subdomains, value.domains.take(12), value.sampled, mono = true, favicon = true, onClick = { openDomain(it.key) })
                }
            }
            insight?.takeIf { it.protocols.isNotEmpty() }?.let { value ->
                item(key = "protocols") { TallyCard(R.string.overview_protocols, value.protocols, value.sampled, icon = { protocolIcon(it.key != "UDP" && it.key != "TCP" && it.key != "DNS") }) }
            }
            state.tracker?.let { tracker -> item(key = "tracker") { TrackerDetail(tracker, actions::openUrl) } }
            if (state.recent.isNotEmpty()) {
                item(key = "recent") {
                    RecentCard(state.recent, now, onAll = { openLogs(LogFilter(search = domain)) })
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun ListingRow(listing: Listing, onRemove: () -> Unit) {
    val role = if (listing.kind == ListKind.Denylist) AppTheme.status.blocked else AppTheme.status.allowed
    val open = LocalOpenSection.current
    ListItem(
        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
        leadingContent = {
            Surface(color = role.container, contentColor = role.onContainer, shape = MaterialTheme.shapes.small) {
                Icon(if (listing.kind == ListKind.Denylist) Icons.Rounded.Block else Icons.Rounded.Check, contentDescription = null, modifier = Modifier.padding(6.dp).size(18.dp))
            }
        },
        headlineContent = { MonoText(listing.entry, small = true, selectable = false, maxLines = 1) },
        supportingContent = {
            Text(
                stringResource(if (listing.kind == ListKind.Denylist) R.string.lists_denylist else R.string.lists_allowlist) +
                    if (!listing.active) " · " + stringResource(R.string.domain_entry_paused) else "",
            )
        },
        trailingContent = if (LocalCanEdit.current) {
            {
                IconButton(onClick = onRemove) { Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.domain_remove_from, listing.entry)) }
            }
        } else null,
        modifier = Modifier.clickable {
            Highlight.target.value = listing.entry
            open(if (listing.kind == ListKind.Denylist) com.doubleangels.nextdnsmanagement.shell.ProfileSection.Denylist else com.doubleangels.nextdnsmanagement.shell.ProfileSection.Allowlist)
        },
    )
}

@Composable
private fun ReasonsCard(reasons: List<Tally>, domain: String) {
    val open = LocalOpenSection.current
    DetailCard(R.string.domain_decided_by) {
        reasons.forEach { reason ->
            val section = reasonSection(reason.key)
            ListItem(
                colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                leadingContent = { Icon(reasonIcon(reason.key), contentDescription = null) },
                headlineContent = { Text(reason.label) },
                supportingContent = { Text(pluralStringResource(R.plurals.domain_query_count, reason.count, reason.count)) },
                trailingContent = section?.let { { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null) } },
                modifier = if (section != null) Modifier.clickable(onClickLabel = stringResource(R.string.logs_open_rule, stringResource(section.label))) {
                    Highlight.target.value = Highlight.keyOf(reason.key, domain)
                    open(section)
                } else Modifier,
            )
        }
    }
}

@Composable
private fun TrackerDetail(section: Section<Tracker>, openUrl: (String) -> Unit) {
    DetailCard(R.string.logs_detail_tracker) {
        when (section) {
            Section.Loading -> Skeleton(lines = 2)
            is Section.Failed -> Text(errorMessage(section.error), style = MaterialTheme.typography.bodyMedium)
            is Section.Ready -> {
                val tracker = section.value
                Text(tracker.name, style = MaterialTheme.typography.titleMedium)
                tracker.category?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                tracker.company?.let { company ->
                    Text(company.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 8.dp))
                    company.description?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    company.privacyUrl?.takeIf { it.startsWith("https://") }?.let { url ->
                        TextButton(onClick = { openUrl(url) }) { Text(stringResource(R.string.logs_privacy_policy)) }
                    }
                }
            }
        }
    }
}

// ---- Device ----

@Composable
fun DeviceRoute(graph: AppGraph, account: AccountId, profile: ProfileSummary, id: String, name: String?, modifier: Modifier = Modifier) {
    val model = viewModel(key = "device:${account.value}:${profile.id.value}:$id") { DetailViewModel(graph, profile.id) }
    val state by model.device.collectAsStateWithLifecycle()
    LaunchedEffect(id) { model.loadDevice(id) }
    DeviceDetailScreen(id, name, state, onRetry = { model.loadDevice(id, force = true) }, onMessageShown = model::messageShown, modifier = modifier)
}

/**
 * One device over the last week: how much it asked and how much was blocked, the domains
 * it asks for most and the ones blocked most, the protocols it uses, its last day by the
 * hour and its latest queries. Every domain opens its own details.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeviceDetailScreen(id: String, name: String?, state: DeviceDetailState, onRetry: () -> Unit, onMessageShown: (Long) -> Unit, modifier: Modifier = Modifier, now: Instant = Instant.now()) {
    val snackbar = remember { SnackbarHostState() }
    DetailMessages(state.message, snackbar, onMessageShown)
    val context = LocalContext.current
    val view = LocalView.current
    val openLogs = LocalOpenLogsFiltered.current
    val openDomain = LocalOpenDomain.current
    val label = name ?: id
    Box(modifier.fillMaxSize()) {
        DetailColumn {
            item(key = "header") {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    ShapedIcon(deviceIcon(name, state.model), MaterialShapes.Cookie9Sided, size = 64.dp)
                    Column(Modifier.padding(start = 16.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(label, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                        state.model?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            MonoText(id, small = true, selectable = false)
                            IconButton(onClick = { view.copyTick(); context.copyText(label, id, sensitive = false) }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.device_copy_id), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
            item(key = "actions") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 16.dp)) {
                    DetailChip(Icons.Rounded.ManageSearch, R.string.device_open_logs) { openLogs(LogFilter(device = id)) }
                    DetailChip(Icons.Rounded.FilterAlt, R.string.device_open_blocked) { openLogs(LogFilter(device = id, status = StatusFilter.Blocked)) }
                }
            }
            sectionOf(state.status, key = "stats", onRetry = onRetry) { rows ->
                val total = rows.sumOf { it.queries }
                val blocked = rows.firstOrNull { it.key == "blocked" }?.queries ?: 0
                val insight = state.insight.valueOrNull
                StatsRow(
                    listOf(
                        stringResource(R.string.domain_queries_week) to NumberFormat.getIntegerInstance().format(total),
                        stringResource(R.string.status_blocked) to percent(if (total == 0L) 0.0 else blocked.toDouble() / total),
                        stringResource(R.string.overview_encrypted) to (insight?.let { percent(it.encryptedShare) } ?: "–"),
                        stringResource(R.string.domain_last_seen) to (insight?.lastSeen?.let { relative(it, now) } ?: "–"),
                    ),
                )
            }
            state.insight.valueOrNull?.let { item(key = "activity") { ActivityCard(it.hours) } }
            rowsCard(state.domains, "top", R.string.device_top_domains) { openDomain(it) }
            rowsCard(state.blocked, "blocked", R.string.device_top_blocked) { openDomain(it) }
            state.protocols.valueOrNull?.takeIf { it.isNotEmpty() }?.let { rows ->
                item(key = "protocols") {
                    val total = rows.sumOf { it.queries }.toInt().coerceAtLeast(1)
                    TallyCard(
                        R.string.overview_protocols,
                        rows.map { Tally(it.key, it.label ?: it.key, it.queries.toInt()) },
                        total,
                        icon = { protocolIcon(it.key != "UDP" && it.key != "TCP" && it.key != "DNS") },
                    )
                }
            }
            if (state.recent.isNotEmpty()) {
                item(key = "recent") { RecentCard(state.recent, now, showDevice = false, onAll = { openLogs(LogFilter(device = id)) }) }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

private fun LazyListScope.rowsCard(section: Section<List<AnalyticsRow>>, key: String, title: Int, onOpen: (String) -> Unit) {
    when (section) {
        Section.Loading -> item(key = key) { DetailCard(title) { Skeleton(lines = 3) } }
        is Section.Failed -> Unit
        is Section.Ready -> if (section.value.isNotEmpty()) item(key = key) {
            val total = section.value.sumOf { it.queries }.toInt().coerceAtLeast(1)
            TallyCard(title, section.value.map { Tally(it.key, it.key, it.queries.toInt()) }, total, mono = true, favicon = true, onClick = { onOpen(it.key) })
        }
    }
}

// ---- Shared pieces ----

@Composable
private fun DetailColumn(content: LazyListScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 760.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

private fun <T> LazyListScope.sectionOf(section: Section<T>, key: String, onRetry: () -> Unit, content: @Composable (T) -> Unit) {
    item(key = key) {
        when (section) {
            Section.Loading -> Skeleton(Modifier.padding(horizontal = 16.dp), lines = 4)
            is Section.Failed -> MessageState(
                icon = Icons.Outlined.ErrorOutline,
                title = errorMessage(section.error),
                body = "",
                actionLabel = stringResource(R.string.retry),
                onAction = onRetry,
            )
            is Section.Ready -> content(section.value)
        }
    }
}

@Composable
private fun DetailMessages(message: DetailMessage?, snackbar: SnackbarHostState, shown: (Long) -> Unit) {
    val text = message?.let { domainOutcomeText(it.outcome) }
    val haptics = rememberHaptics()
    LaunchedEffect(message?.id) {
        if (message != null && text != null) {
            if (message.outcome is DomainOutcome.Failed) haptics.reject() else haptics.confirm()
            snackbar.showSnackbar(text)
            shown(message.id)
        }
    }
}

@Composable
private fun DetailChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: Int, onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        label = { Text(stringResource(label)) },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) },
    )
}

@Composable
private fun DetailCard(title: Int, content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.large,
        border = AppTheme.cardOutline,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Column(Modifier.padding(vertical = 16.dp)) {
            Text(
                stringResource(title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp).semantics { heading() },
            )
            Column(Modifier.padding(horizontal = 0.dp)) {
                Box(Modifier.padding(horizontal = 16.dp)) { Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { content() } }
            }
        }
    }
}

/** Four numbers side by side: the large figure with its label under it. */
@Composable
private fun StatsRow(stats: List<Pair<String, String>>) {
    ListGroup {
        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
            stats.forEach { (label, value) ->
                Column(
                    Modifier.weight(1f).padding(horizontal = 8.dp).semantics(mergeDescendants = true) { contentDescription = "$label, $value" },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(value, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        }
    }
}

/** The last 24 hours as bars, the blocked part of each hour in the blocked colour. */
@Composable
private fun ActivityCard(hours: List<HourBucket>) {
    val total = hours.sumOf { it.total }
    val blocked = hours.sumOf { it.blocked }
    val peak = hours.maxByOrNull { it.total }
    val formatter = remember { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withZone(ZoneId.systemDefault()) }
    val description = stringResource(R.string.domain_activity_description, NumberFormat.getIntegerInstance().format(total), NumberFormat.getIntegerInstance().format(blocked), peak?.takeIf { it.total > 0 }?.let { formatter.format(it.start) } ?: "–")
    DetailCard(R.string.domain_activity) {
        val bar = MaterialTheme.colorScheme.primary
        val block = AppTheme.status.blocked.color
        val track = MaterialTheme.colorScheme.surfaceContainerHighest
        val max = (hours.maxOfOrNull { it.total } ?: 0).coerceAtLeast(1)
        Canvas(Modifier.fillMaxWidth().height(72.dp).padding(top = 8.dp).semantics { contentDescription = description }) {
            val gap = 3.dp.toPx()
            val width = (size.width - gap * (hours.size - 1)) / hours.size
            val radius = CornerRadius(width / 3, width / 3)
            hours.forEachIndexed { i, hour ->
                val x = i * (width + gap)
                drawRoundRect(track, Offset(x, 0f), Size(width, size.height), radius)
                if (hour.total > 0) {
                    val h = (size.height * hour.total / max).coerceAtLeast(3.dp.toPx())
                    drawRoundRect(bar, Offset(x, size.height - h), Size(width, h), radius)
                    if (hour.blocked > 0) {
                        val b = h * hour.blocked / hour.total
                        drawRoundRect(block, Offset(x, size.height - b), Size(width, b), radius)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Text(hours.firstOrNull()?.let { formatter.format(it.start) }.orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.domain_now), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Names with counts and a share bar, most frequent first. */
@Composable
private fun TallyCard(
    title: Int,
    rows: List<Tally>,
    total: Int,
    mono: Boolean = false,
    favicon: Boolean = false,
    icon: ((Tally) -> androidx.compose.ui.graphics.vector.ImageVector)? = null,
    onClick: ((Tally) -> Unit)? = null,
) {
    DetailCard(title) {
        val share = MaterialTheme.colorScheme.primary
        val track = MaterialTheme.colorScheme.surfaceContainerHighest
        rows.forEach { row ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .let { if (onClick != null) it.clickable { onClick(row) } else it }
                    .semantics(mergeDescendants = true) {},
            ) {
                when {
                    favicon -> DomainIcon(row.key, size = 24.dp)
                    icon != null -> Icon(icon(row), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            if (mono) MonoText(row.label, small = true, selectable = false, maxLines = 1)
                            else Text(row.label, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(NumberFormat.getIntegerInstance().format(row.count), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Canvas(Modifier.fillMaxWidth().height(4.dp)) {
                        val r = CornerRadius(size.height / 2, size.height / 2)
                        drawRoundRect(track, cornerRadius = r)
                        drawRoundRect(share, size = Size(size.width * row.count / total.coerceAtLeast(1), size.height), cornerRadius = r)
                    }
                }
                if (onClick != null) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** The latest queries, compact: status badge on the favicon, the time and the device. */
@Composable
private fun RecentCard(entries: List<LogEntry>, now: Instant, showDevice: Boolean = true, onAll: () -> Unit) {
    val openDomain = LocalOpenDomain.current
    DetailCard(R.string.domain_recent) {
        entries.forEach { entry ->
            val status = when (entry.status) {
                "blocked" -> QueryStatus.Blocked
                "allowed" -> QueryStatus.Allowed
                else -> QueryStatus.Default
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { openDomain(entry.domain) },
            ) {
                DomainStatusIcon(entry.domain, status, error = entry.status == "error", size = 24.dp, ring = MaterialTheme.colorScheme.surfaceContainerLow)
                Column(Modifier.weight(1f)) {
                    MonoText(entry.domain, small = true, selectable = false, maxLines = 1)
                    val meta = listOfNotNull(entry.device?.takeIf { showDevice }?.let { it.name ?: it.id }, entry.reasons.firstOrNull()?.name).joinToString(" · ")
                    if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(relative(entry.timestamp, now), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        TextButton(onClick = onAll) {
            Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.domain_see_all), Modifier.padding(start = 8.dp))
        }
    }
}

private fun count(value: Int, truncated: Boolean): String = NumberFormat.getIntegerInstance().format(value) + if (truncated) "+" else ""

private fun percent(share: Double): String = NumberFormat.getPercentInstance().apply { maximumFractionDigits = if (share in 0.0001..0.1) 1 else 0 }.format(share)

private fun relative(time: Instant, now: Instant): String =
    if (Duration.between(time, now).toMinutes() < 1) "<1m"
    else DateUtils.getRelativeTimeSpanString(time.toEpochMilli(), now.toEpochMilli(), DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE).toString()

/** The registrable part of a name, roughly: the last two labels, or three under a two-letter second level such as co.uk. */
internal fun rootOf(domain: String): String {
    val labels = domain.trimEnd('.').split('.')
    if (labels.size <= 2) return domain
    val second = labels[labels.size - 2]
    val take = if (labels.last().length == 2 && second.length <= 3 && second in setOf("co", "com", "net", "org", "gov", "ac", "edu", "ne", "or", "go")) 3 else 2
    return labels.takeLast(take).joinToString(".")
}

private fun shareText(context: android.content.Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
