@file:OptIn(ExperimentalMaterial3Api::class)

package com.doubleangels.nextdnsmanagement.overview

import androidx.compose.material.icons.rounded.Refresh
import com.doubleangels.nextdnsmanagement.shell.TopLevel
import com.doubleangels.nextdnsmanagement.shell.Reselect
import kotlinx.coroutines.delay
import androidx.compose.runtime.produceState
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Dns
import com.doubleangels.nextdnsmanagement.shell.LocalConnectionTest
import com.doubleangels.nextdnsmanagement.core.setup.ConnectionReport
import com.doubleangels.nextdnsmanagement.design.components.deviceIcon
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.QueryStats
import com.doubleangels.nextdnsmanagement.shell.LocalOpenDevice
import com.doubleangels.nextdnsmanagement.shell.LocalOpenDomain
import com.doubleangels.nextdnsmanagement.design.components.rememberHaptics
import androidx.compose.runtime.Immutable
import com.doubleangels.nextdnsmanagement.core.logs.StatusFilter
import com.doubleangels.nextdnsmanagement.core.logs.LogFilter
import com.doubleangels.nextdnsmanagement.shell.LocalOpenLogsFiltered
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.role
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FilterChipDefaults
import com.doubleangels.nextdnsmanagement.shell.LocalOpenLogs
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.material.icons.outlined.GppBad
import com.doubleangels.nextdnsmanagement.design.color.StatusRole
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.text.style.TextAlign
import com.doubleangels.nextdnsmanagement.design.components.SwitchThumb
import com.doubleangels.nextdnsmanagement.domains.DomainOutcome
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatterBuilder
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Switch
import androidx.compose.material3.RadioButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Badge
import androidx.compose.material3.rememberTooltipState
import androidx.compose.material3.RichTooltip
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TooltipBox
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarDuration
import androidx.annotation.StringRes
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.GppMaybe
import androidx.compose.material.icons.outlined.Info
import com.doubleangels.nextdnsmanagement.shell.ProfileSection
import com.doubleangels.nextdnsmanagement.shell.LocalOpenSection
import com.doubleangels.nextdnsmanagement.core.setup.HostnameMatch
import com.doubleangels.nextdnsmanagement.core.setup.PrivateDnsStatus
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.horizontalScroll
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.outlined.Share
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import com.doubleangels.nextdnsmanagement.core.alerts.Change
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import com.doubleangels.nextdnsmanagement.design.components.MonoText
import com.doubleangels.nextdnsmanagement.design.favicon.DomainIcon
import androidx.compose.material.icons.outlined.History
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import com.doubleangels.nextdnsmanagement.core.api.ListKind
import com.doubleangels.nextdnsmanagement.domains.domainOutcomeText
import com.doubleangels.nextdnsmanagement.domains.DomainSheet
import com.doubleangels.nextdnsmanagement.domains.DomainActions
import androidx.compose.ui.platform.LocalResources
import androidx.compose.material.icons.outlined.Lan
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.material3.toShape
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Block
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.doubleangels.nextdnsmanagement.design.components.AppPullToRefresh
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.doubleangels.nextdnsmanagement.AppGraph
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.core.analytics.Breakdown
import com.doubleangels.nextdnsmanagement.core.analytics.CustomRange
import com.doubleangels.nextdnsmanagement.core.analytics.Overview
import com.doubleangels.nextdnsmanagement.core.analytics.PresetRange
import com.doubleangels.nextdnsmanagement.core.analytics.Section
import com.doubleangels.nextdnsmanagement.core.analytics.TimeRange
import com.doubleangels.nextdnsmanagement.core.api.AnalyticsRow
import com.doubleangels.nextdnsmanagement.core.api.AnalyticsSeries
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.session.ProfileSummary
import com.doubleangels.nextdnsmanagement.design.AppTheme
import com.doubleangels.nextdnsmanagement.design.components.Skeleton
import com.doubleangels.nextdnsmanagement.design.components.errorMessage
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import androidx.compose.material.icons.outlined.ErrorOutline

/** What the Overview can ask for. Defaults do nothing, so previews implement none. */
interface OverviewActions : DomainActions {
    fun refresh() {}
    fun shareReport(rangeLabel: String, colors: ReportColors) {}
    fun messageShown(id: Long) {}
    fun retry() {}
    fun setRange(range: TimeRange) {}
    fun setDevice(device: String?) {}
    fun setRoot(root: Boolean) {}
    fun openReason(id: String, name: String) {}
    fun closeReason() {}
    /** Takes back a Block or Allow from the snackbar. */
    fun undo(outcome: DomainOutcome.Added) {}
}

/** The Overview of [profile], backed by the activity's [OverviewViewModel]. */
@Composable
fun OverviewRoute(graph: AppGraph, account: AccountId, profile: ProfileSummary, modifier: Modifier = Modifier) {
    val model = viewModel { OverviewViewModel(graph) }
    val state by model.state.collectAsStateWithLifecycle()
    // Runs on first show and every return to the foreground. The model reloads only when the data is stale.
    LifecycleStartEffect(account, profile.id) {
        model.show(profile.id)
        onStopOrDispose {}
    }
    val reading by graph.privateDns.readings.collectAsStateWithLifecycle(null)
    val protection = reading?.let { Protection(PrivateDnsStatus.classify(it.connected, it.serverName, it.active, it.validated, profile.id), profile.name) }
    var topBlocked by remember { mutableStateOf(graph.preferences.overviewTopBlocked) }
    val context = LocalContext.current
    val actions = remember(model, context) {
        object : OverviewActions {
            override fun refresh() = model.refresh()
            override fun retry() = model.retry()
            override fun setRange(range: TimeRange) = model.setRange(range)
            override fun setDevice(device: String?) = model.setDevice(device)
            override fun setRoot(root: Boolean) = model.setRoot(root)
            override fun openReason(id: String, name: String) = model.openReason(id, name)
            override fun closeReason() = model.closeReason()
            override fun undo(outcome: DomainOutcome.Added) = model.undo(outcome)
            override fun messageShown(id: Long) = model.messageShown(id)
            override fun shareReport(rangeLabel: String, colors: ReportColors) {
                val overview = model.state.value.overview
                runCatching { ReportImage.share(context, ReportImage.render(context, overview, rangeLabel, colors)) }
            }
            override fun addTo(kind: ListKind, domain: String) = model.addTo(kind, domain)
            override fun allowFor(domain: String, duration: java.time.Duration) = model.allowFor(domain, duration)
            override fun toggleWatch(domain: String) = model.toggleWatch(domain)
            override fun isWatched(domain: String) = model.isWatched(domain)
        }
    }
    OverviewScreen(
        state,
        actions,
        modifier,
        protection = protection,
        topBlocked = topBlocked,
        onTopBlocked = { topBlocked = it; graph.preferences.overviewTopBlocked = it },
    )
}

/** True when every section failed, so each shows a quiet note and [FailedBanner] holds the one Retry. */
private val LocalQuietFailures = staticCompositionLocalOf { false }

/** One error and one Retry for the whole Overview, in place of a Retry per section. */
@Composable
private fun FailedBanner(series: Section<*>, actions: OverviewActions) {
    val error = (series as? Section.Failed)?.error ?: return
    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
            Text(errorMessage(error), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.weight(1f))
            TextButton(onClick = actions::retry, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onErrorContainer)) { Text(stringResource(R.string.retry_all), fontWeight = FontWeight.SemiBold) }
        }
    }
}

/** Whether this phone's Private DNS uses the selected profile, for the line at the top of the Overview. */
data class Protection(val status: PrivateDnsStatus, val profileName: String)

@Composable
fun OverviewScreen(
    state: OverviewUiState,
    actions: OverviewActions,
    modifier: Modifier = Modifier,
    protection: Protection? = null,
    topBlocked: Boolean = false,
    onTopBlocked: (Boolean) -> Unit = {},
) {
    val overview = state.overview
    val format = remember { NumberFormat.getIntegerInstance() }
    val count: (Long) -> String = { format.format(it) }
    var domain by rememberSaveable { mutableStateOf<String?>(null) }
    var country by rememberSaveable { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val messageText = state.message?.let { domainOutcomeText(it.outcome) }
    val undoLabel = stringResource(R.string.undo)
    val haptics = rememberHaptics()
    LaunchedEffect(state.message?.id) {
        val message = state.message ?: return@LaunchedEffect
        val outcome = message.outcome
        when (outcome) {
            is DomainOutcome.Added, is DomainOutcome.AllowedFor -> haptics.confirm()
            is DomainOutcome.Failed -> haptics.reject()
            else -> Unit
        }
        if (messageText != null) {
            // A Block or Allow can be taken back. The other outcomes have nothing to undo.
            val added = outcome as? DomainOutcome.Added
            val result = snackbar.showSnackbar(
                messageText,
                actionLabel = added?.let { undoLabel },
                duration = if (added != null) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (added != null && result == SnackbarResult.ActionPerformed) actions.undo(added)
        }
        actions.messageShown(message.id)
    }
    // When every section failed, one banner offers one Retry, and the sections stay quiet.
    val allFailed = overview.series is Section.Failed && Breakdown.entries.all { overview[it] is Section.Failed }
    val grid = rememberLazyStaggeredGridState()
    LaunchedEffect(grid) {
        Reselect.events.collect { if (it == TopLevel.Overview) grid.animateScrollToItem(0) }
    }
    val scope = rememberCoroutineScope()
    val openLogs = LocalOpenLogsFiltered.current
    val device = state.filter.device
    // Each KPI leads somewhere: the counts into Logs, the rest to the card that explains them.
    val kpiTaps = KpiTaps(
        queries = { openLogs(LogFilter(device = device)) },
        blocked = { openLogs(LogFilter(status = StatusFilter.Blocked, device = device)) },
        encrypted = { scope.launch { grid.animateScrollToItem(indexOf("breakdowns", state.cachedAt != null)) } },
        devices = { scope.launch { grid.animateScrollToItem(indexOf("devices", state.cachedAt != null)) } },
    )
    Box(modifier.fillMaxSize()) {
    CompositionLocalProvider(LocalQuietFailures provides allFailed) {
    AppPullToRefresh(isRefreshing = state.refreshing, onRefresh = actions::refresh, modifier = Modifier.fillMaxSize()) {
        LazyVerticalStaggeredGrid(
            state = grid,
            columns = StaggeredGridCells.Adaptive(minSize = 360.dp),
            contentPadding = PaddingValues(16.dp),
            verticalItemSpacing = 12.dp,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            // Most urgent first: is this phone protected, then the numbers, then exploration.
            item(key = "headline", span = StaggeredGridItemSpan.FullLine) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (allFailed) FailedBanner(overview.series, actions)
                    protection?.let { ProtectionCard(it) }
                }
            }
            item(key = "filters", span = StaggeredGridItemSpan.FullLine) { Filters(state, actions) }
            state.cachedAt?.let { at ->
                item(key = "cached", span = StaggeredGridItemSpan.FullLine) { CachedNote(at) }
            }
            item(key = "kpis", span = StaggeredGridItemSpan.FullLine) { Kpis(overview, kpiTaps) }
            item(key = "timeline", span = StaggeredGridItemSpan.FullLine) { Timeline(overview, state.filter.range, actions) }
            item(key = "glance", span = StaggeredGridItemSpan.FullLine) { Glance(overview) }
            item(key = "domains") { DomainsCard(overview, actions, count, topBlocked, onTopBlocked) { domain = it } }
            item(key = "reasons") {
                RankedCard(
                    stringResource(R.string.overview_block_reasons),
                    overview[Breakdown.Reasons],
                    actions,
                    count,
                    color = AppTheme.status.blocked.color,
                    subtitle = stringResource(R.string.overview_tap_reason),
                    toItem = { BarItem(it.key, it.label ?: it.key, it.queries) },
                ) { actions.openReason(it.key, it.label) }
            }
            item(key = "breakdowns", span = StaggeredGridItemSpan.FullLine) { BreakdownGrid(overview, actions) }
            item(key = "devices") {
                val unidentified = stringResource(R.string.overview_unidentified_device)
                // A tap opens the device's queries in Logs, a long press its details.
                val openDevice = LocalOpenDevice.current
                val openLogs = LocalOpenLogsFiltered.current
                RankedCard(
                    stringResource(R.string.overview_devices),
                    overview[Breakdown.Devices],
                    actions,
                    count,
                    limit = 4,
                    toItem = { BarItem(it.key, deviceName(it, unidentified), it.queries, icon = deviceIcon(it.label)) },
                    onLongClick = { item -> openDevice(item.key, item.label) },
                    longClickLabel = stringResource(R.string.device_details),
                ) { item -> openLogs(LogFilter(device = item.key)) }
            }
            item(key = "ips") {
                val vpn = stringResource(R.string.overview_vpn)
                val cellular = stringResource(R.string.overview_cellular)
                RankedCard(stringResource(R.string.overview_client_ips), overview[Breakdown.ClientIps], actions, count, limit = 3, toItem = { it.toIpItem(vpn, cellular) })
            }
            item(key = "countries") {
                RankedCard(
                    stringResource(R.string.overview_countries),
                    overview[Breakdown.Countries],
                    actions,
                    count,
                    limit = 3,
                    sort = true,
                    toItem = { row -> BarItem(row.key, listOfNotNull(flagOf(row.key), row.label ?: row.key).joinToString(" "), row.queries) },
                    above = { rows ->
                        val byCountry = remember(rows) { rows.associate { it.key.uppercase() to it.queries } }
                        CountryHeatMap(byCountry, Modifier.padding(vertical = 4.dp))
                    },
                ) { country = it.key }
            }
            state.updatedAt?.let { at ->
                item(key = "updated", span = StaggeredGridItemSpan.FullLine) { UpdatedStamp(at) }
            }
        }
    }
    }
    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
    val openDomain = LocalOpenDomain.current
    state.reason?.let { reason -> ReasonSheet(reason, actions, count) { actions.closeReason(); openDomain(it) } }
    country?.let { code ->
        val row = overview[Breakdown.Countries].valueOrNull?.firstOrNull { it.key == code }
        if (row == null) {
            country = null
        } else {
            CountrySheet(row, onDismiss = { country = null }) { country = null; openDomain(it) }
        }
    }
    domain?.let { DomainSheet(it, actions, onDismiss = { domain = null }, onDetails = { domain = null; openDomain(it) }) }
}

/** When the numbers last loaded, kept current, at the foot of the Dashboard. */
@Composable
private fun UpdatedStamp(at: Instant) {
    val now by produceState(Instant.now(), at) {
        while (true) {
            value = Instant.now()
            delay(30_000)
        }
    }
    val ago = if (java.time.Duration.between(at, now).toMinutes() < 1) stringResource(R.string.logs_just_now)
    else android.text.format.DateUtils.getRelativeTimeSpanString(at.toEpochMilli(), now.toEpochMilli(), android.text.format.DateUtils.MINUTE_IN_MILLIS).toString()
    Text(
        stringResource(R.string.overview_updated, ago),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
    )
}

/** The numbers on screen are the saved ones while the fresh ones load. */
@Composable
private fun CachedNote(at: Instant) {
    val time = remember(at) { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withZone(ZoneId.systemDefault()).format(at) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 4.dp)) {
        Icon(Icons.Outlined.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        Text(stringResource(R.string.overview_cached, time), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The domains NextDNS lists for one country. The API gives no counts for them. */
@Composable
private fun CountrySheet(row: AnalyticsRow, onDismiss: () -> Unit, onDomain: (String) -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(listOfNotNull(flagOf(row.key), row.label ?: row.key).joinToString(" "), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            Text(stringResource(R.string.overview_country_domains), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val domains = row.domains.orEmpty()
            if (domains.isEmpty()) {
                Text(stringResource(R.string.overview_no_data), style = MaterialTheme.typography.bodyMedium)
            } else {
                domains.forEach { name ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onDomain(name) }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        DomainIcon(name, size = 20.dp)
                        MonoText(name, selectable = false, maxLines = 1)
                    }
                }
            }
        }
    }
}

/**
 * The breakdowns with only a few parts, as small cards side by side: two to a row
 * on phones, four on wider windows. Each shows a ring and its largest parts.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BreakdownGrid(overview: Overview, actions: OverviewActions) {
    val others = stringResource(R.string.overview_others)
    BoxWithConstraints {
        val perRow = if (maxWidth >= 600.dp) 4 else 2
        FlowRow(
            maxItemsInEachRow = perRow,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            val cell = Modifier.weight(1f).fillMaxRowHeight()
            MiniBreakdown(stringResource(R.string.overview_protocols), overview[Breakdown.Protocols], actions, cell) { it.label ?: it.key }
            MiniBreakdown(stringResource(R.string.overview_query_types), overview[Breakdown.QueryTypes], actions, cell) { it.label ?: it.key }
            MiniBreakdown(stringResource(R.string.overview_ip_versions), overview[Breakdown.IpVersions], actions, cell) { "IPv" + it.key }
            MiniBreakdown(
                stringResource(R.string.overview_companies),
                overview[Breakdown.Companies].map { rows ->
                    // Named companies by size, with everything else last.
                    rows.sortedWith(compareBy<AnalyticsRow> { it.key == "others" }.thenByDescending { it.queries })
                },
                actions,
                cell,
                othersKey = "others",
                namedTotal = stringResource(R.string.overview_in_total),
            ) { if (it.key == "others") others else it.key.replaceFirstChar(Char::titlecase) }
        }
    }
}

@Composable
private fun MiniBreakdown(
    title: String,
    section: Section<List<AnalyticsRow>>,
    actions: OverviewActions,
    modifier: Modifier = Modifier,
    othersKey: String? = null,
    /** Shows the share of every named part in the centre, captioned with this, in place of the largest part. */
    namedTotal: String? = null,
    label: (AnalyticsRow) -> String,
) {
    val format = remember { NumberFormat.getIntegerInstance() }
    val percent = remember { NumberFormat.getPercentInstance().apply { maximumFractionDigits = 0 } }
    val palette = chartPalette()
    val othersLabel = stringResource(R.string.overview_others)
    Panel(modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
            when (section) {
                Section.Loading -> Skeleton(lines = 3)
                is Section.Failed -> if (LocalQuietFailures.current) {
                    Text(stringResource(R.string.overview_not_loaded), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text(errorMessage(section.error), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = actions::retry, contentPadding = PaddingValues(0.dp)) { Text(stringResource(R.string.retry)) }
                }
                is Section.Ready -> if (section.value.isEmpty()) {
                    Text(stringResource(R.string.overview_no_data), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    val rows = section.value
                    // The three largest parts by name, the rest together.
                    val slices = remember(rows, palette) {
                        val named = rows.filter { it.key != othersKey }
                        val top = named.take(3).mapIndexed { i, row -> Slice(label(row), row.queries, palette[i % (palette.size - 1)]) }
                        val rest = rows.sumOf { it.queries } - top.sumOf { it.value }
                        if (rest > 0) top + Slice(othersLabel, rest, palette.last()) else top
                    }
                    val total = slices.sumOf { it.value }.coerceAtLeast(1L)
                    // The centre always says what its figure is: the largest part, or the named parts together.
                    val named = rows.filter { it.key != othersKey }.sumOf { it.queries }
                    val (centre, caption) = if (namedTotal != null) {
                        named.toDouble() / rows.sumOf { it.queries }.coerceAtLeast(1L) to namedTotal
                    } else {
                        slices.first().value.toDouble() / total to shortProtocol(slices.first().label)
                    }
                    // A horizontal stacked bar compares a few shares more exactly than a ring (spec 4.6).
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(percent.format(centre), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold), maxLines = 1)
                        Text(caption, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 3.dp))
                    }
                    StatusBar(slices)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        slices.forEach { slice ->
                            val share = percent.format(slice.value.toDouble() / total)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "${slice.label}, $share, ${format.format(slice.value)}" },
                            ) {
                                Box(Modifier.size(8.dp).clip(CircleShape).background(slice.color))
                                Text(slice.label, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Text(share, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * A ranked list that shows its first [limit] rows. "See All" opens every row in a
 * sheet, so the dashboard stays short. [above] draws above the rows, such as a map.
 */
@Composable
private fun RankedCard(
    title: String,
    section: Section<List<AnalyticsRow>>,
    actions: OverviewActions,
    count: (Long) -> String,
    color: Color = MaterialTheme.colorScheme.primary,
    subtitle: String? = null,
    limit: Int = 5,
    sort: Boolean = false,
    header: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    above: (@Composable (List<AnalyticsRow>) -> Unit)? = null,
    toItem: @Composable (AnalyticsRow) -> BarItem,
    onLongClick: ((BarItem) -> Unit)? = null,
    longClickLabel: String? = null,
    onClick: ((BarItem) -> Unit)? = null,
) {
    var all by rememberSaveable { mutableStateOf(false) }
    SectionCard(title, section, actions, subtitle, header = header, trailing = trailing) { rows ->
        val ordered = if (sort) rows.sortedByDescending { it.queries } else rows
        val items = ordered.map { toItem(it) }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            above?.invoke(rows)
            BarList(items.take(limit), color, count, onClick, onLongClick, longClickLabel)
            if (items.size > limit) {
                FilledTonalButton(onClick = { all = true }, modifier = Modifier.align(Alignment.End)) {
                    Text(stringResource(R.string.overview_see_all, items.size))
                }
            }
        }
        if (all) {
            ModalBottomSheet(onDismissRequest = { all = false }) {
                Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                    BarList(
                        items,
                        color,
                        count,
                        onClick?.let { click -> { item: BarItem -> all = false; click(item) } },
                        onLongClick?.let { long -> { item: BarItem -> all = false; long(item) } },
                        longClickLabel,
                    )
                }
            }
        }
    }
}

private fun deviceName(row: AnalyticsRow, unidentified: String): String =
    if (row.key == UNIDENTIFIED) unidentified else row.label ?: row.key

private fun AnalyticsRow.toIpItem(vpn: String, cellular: String): BarItem = BarItem(
    key = key,
    label = key,
    count = queries,
    mono = true,
    detail = listOfNotNull(network?.isp, geo?.city, geo?.country).distinct().joinToString(" · ").ifEmpty { null },
    tags = listOfNotNull(vpn.takeIf { network?.vpn == true }, cellular.takeIf { network?.cellular == true }),
)

private const val UNIDENTIFIED = "__UNIDENTIFIED__"

@Composable
private fun Filters(state: OverviewUiState, actions: OverviewActions) {
    val filter = state.filter
    var picking by rememberSaveable { mutableStateOf(false) }
    var sheet by rememberSaveable { mutableStateOf(false) }
    val range = filter.range
    // Range presets and the device stay one tap away. Dates and grouping live in a sheet,
    // and show as chips only when in use, so the first number is close to the top.
    val active = listOf(range is CustomRange, filter.root).count { it }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            // 1h, 24h, 7d, 30d and All. 90 days stays reachable through custom dates, and shows
            // here only while it is the chosen range, such as from a range saved before.
            val presets = PresetRange.entries.filter { it != PresetRange.Quarter || range == it }
            val haptics = rememberHaptics()
            // A connected button group.
            Row(
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                modifier = Modifier.weight(1f, fill = false).widthIn(max = 480.dp).selectableGroup(),
            ) {
                presets.forEachIndexed { index, preset ->
                    val checked = range == preset
                    ToggleButton(
                        checked = checked,
                        onCheckedChange = { if (!checked) haptics.segment(); actions.setRange(preset) },
                        // The selected range turns from a pill into a rounded square, so the
                        // choice reads by shape as well as colour.
                        shapes = when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            presets.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        }.let { it.copy(checkedShape = RoundedCornerShape(12.dp)) },
                        colors = ToggleButtonDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest, contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                        contentPadding = PaddingValues(horizontal = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .widthIn(min = 48.dp)
                            .semantics {
                                role = Role.RadioButton
                                selected = checked
                            },
                    ) {
                        Text(
                            stringResource(
                                when (preset) {
                                    PresetRange.Hour -> R.string.range_hour
                                    PresetRange.Day -> R.string.range_day
                                    PresetRange.Week -> R.string.range_week
                                    PresetRange.Month -> R.string.range_month
                                    PresetRange.Quarter -> R.string.range_quarter
                                    PresetRange.All -> R.string.range_all
                                },
                            ),
                            maxLines = 1,
                            autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = MaterialTheme.typography.labelLarge.fontSize),
                        )
                    }
                }
            }
            val filtersLabel = if (active > 0) pluralStringResource(R.plurals.overview_filters_active, active, active) else stringResource(R.string.overview_filters)
            IconButton(onClick = { sheet = true }, modifier = Modifier.semantics { contentDescription = filtersLabel }) {
                BadgedBox(badge = { if (active > 0) Badge { Text("$active") } }) {
                    Icon(Icons.Outlined.Tune, contentDescription = null)
                }
            }
        }
        // Wraps rather than scrolls, so no chip is hidden off screen at large font sizes.
        // Share sits on this line so the six range buttons keep 48dp targets on a phone.
        Row(verticalAlignment = Alignment.Top) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                DeviceChip(state, actions)
                if (range is CustomRange) {
                    ActiveFilter(formatRange(range), stringResource(R.string.overview_range_clear), onOpen = { picking = true }) { actions.setRange(PresetRange.Week) }
                }
                if (filter.root) {
                    ActiveFilter(stringResource(R.string.overview_group_root), stringResource(R.string.overview_group_off), onOpen = { sheet = true }) { actions.setRoot(false) }
                }
            }
            val rangeLabel = rangeLabel(range)
            val scheme = MaterialTheme.colorScheme
            val colors = ReportColors(
                background = scheme.surfaceContainerLow.toArgb(),
                content = scheme.onSurface.toArgb(),
                muted = scheme.onSurfaceVariant.toArgb(),
                accent = scheme.primary.toArgb(),
                blocked = AppTheme.status.blocked.color.toArgb(),
                card = scheme.surfaceContainerHighest.toArgb(),
            )
            IconButton(onClick = { actions.shareReport(rangeLabel, colors) }, enabled = state.overview.totals != null) {
                Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.report_share))
            }
        }
    }
    if (sheet) FilterSheet(state, actions, onPickDates = { sheet = false; picking = true }) { sheet = false }
    if (picking) RangePicker(onDismiss = { picking = false }) { picked -> picking = false; actions.setRange(picked) }
}

/** The device the numbers cover: All Devices, or one picked from a menu. */
@Composable
private fun DeviceChip(state: OverviewUiState, actions: OverviewActions) {
    val device = state.filter.device
    val unidentified = stringResource(R.string.overview_unidentified_device)
    val devices = state.overview[Breakdown.Devices].valueOrNull.orEmpty()
    val name = device?.let { id -> devices.firstOrNull { it.key == id }?.let { deviceName(it, unidentified) } ?: id }
    var open by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = device != null,
            onClick = { open = true },
            label = { Text(name ?: stringResource(R.string.overview_all_devices), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 220.dp)) },
            leadingIcon = { Icon(if (name != null) deviceIcon(name) else Icons.Outlined.Devices, contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 360.dp)) {
            val options = listOf<Pair<String?, String>>(null to stringResource(R.string.overview_all_devices)) + devices.map { it.key to deviceName(it, unidentified) }
            options.forEach { (id, label) ->
                DropdownMenuItem(
                    text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(if (id == null) Icons.Rounded.Devices else deviceIcon(label), contentDescription = null) },
                    onClick = { open = false; actions.setDevice(id) },
                    trailingIcon = { if (id == device) Icon(Icons.Filled.Check, contentDescription = null) },
                )
            }
        }
    }
}

/** A filter in use: tap to change it, or the cross to clear it. */
@Composable
private fun ActiveFilter(label: String, clearLabel: String, onOpen: () -> Unit, onClear: () -> Unit) {
    InputChip(
        selected = true,
        onClick = onOpen,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 220.dp)) },
        trailingIcon = {
            IconButton(onClick = onClear, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Filled.Close, contentDescription = clearLabel, modifier = Modifier.size(18.dp))
            }
        },
    )
}

/** Dates, device and grouping, with Clear All when any is in use. Changes apply at once. */
@Composable
private fun FilterSheet(state: OverviewUiState, actions: OverviewActions, onPickDates: () -> Unit, onDismiss: () -> Unit) {
    val filter = state.filter
    val unidentified = stringResource(R.string.overview_unidentified_device)
    val devices = state.overview[Breakdown.Devices].valueOrNull.orEmpty()
    val range = filter.range
    val any = range is CustomRange || filter.root
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.overview_filters), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
                if (any) {
                    TextButton(onClick = {
                        if (range is CustomRange) actions.setRange(PresetRange.Week)
                        actions.setRoot(false)
                    }) { Text(stringResource(R.string.overview_clear_all)) }
                }
            }
            SheetHeader(stringResource(R.string.overview_filter_dates))
            ListItem(
                headlineContent = { Text(if (range is CustomRange) formatRange(range) else stringResource(R.string.overview_range_custom)) },
                leadingContent = { Icon(Icons.Outlined.DateRange, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onPickDates),
            )
            SheetHeader(stringResource(R.string.overview_filter_domains))
            ListItem(
                headlineContent = { Text(stringResource(R.string.overview_group_root)) },
                supportingContent = { Text(stringResource(R.string.overview_group_root_body)) },
                trailingContent = { Switch(checked = filter.root, onCheckedChange = null, thumbContent = { SwitchThumb(filter.root) }) },
                modifier = Modifier.toggleable(value = filter.root, role = Role.Switch) { actions.setRoot(it) },
            )
        }
    }
}

@Composable
private fun SheetHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 4.dp).semantics { heading() },
    )
}


/** NextDNS keeps logs for up to two years, so older dates cannot have data. */
private const val MAX_DAYS_BACK = 730L
private const val DAY_MS = 86_400_000L

@Composable
private fun RangePicker(onDismiss: () -> Unit, onPick: (CustomRange) -> Unit) {
    val today = remember { java.time.LocalDate.now() }
    val state = rememberDateRangePickerState(
        selectableDates = remember {
            object : SelectableDates {
                // The picker hands over midnight UTC of each date.
                private val last = today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                private val first = last - MAX_DAYS_BACK * DAY_MS
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis in first..last
                override fun isSelectableYear(year: Int): Boolean = year in today.year - 2..today.year
            }
        },
    )
    val start = state.selectedStartDateMillis
    val end = state.selectedEndDateMillis
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = start != null && end != null,
                onClick = { toRange(start!!, end!!)?.let(onPick) ?: onDismiss() },
            ) { Text(stringResource(R.string.overview_range_apply)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    ) {
        DateRangePicker(state, modifier = Modifier.weight(1f))
    }
}

/** From the first picked day's local midnight to the end of the last picked day, or now if that is sooner. */
private fun toRange(startUtc: Long, endUtc: Long): CustomRange? {
    val zone = ZoneId.systemDefault()
    val firstDay = Instant.ofEpochMilli(startUtc).atZone(ZoneOffset.UTC).toLocalDate()
    val lastDay = Instant.ofEpochMilli(endUtc).atZone(ZoneOffset.UTC).toLocalDate()
    val start = firstDay.atStartOfDay(zone).toInstant()
    val end = minOf(lastDay.plusDays(1).atStartOfDay(zone).toInstant(), Instant.now())
    return if (end.isAfter(start)) CustomRange(start, end) else null
}

@Composable
private fun rangeLabel(range: TimeRange): String = when (range) {
    PresetRange.Hour -> stringResource(R.string.report_range_hour)
    PresetRange.Day -> stringResource(R.string.report_range_day)
    PresetRange.Week -> stringResource(R.string.report_range_week)
    PresetRange.Month -> stringResource(R.string.report_range_month)
    PresetRange.Quarter -> stringResource(R.string.report_range_quarter)
    PresetRange.All -> stringResource(R.string.report_range_all)
    is CustomRange -> formatRange(range)
}

@Composable
private fun formatRange(range: CustomRange): String {
    val context = LocalContext.current
    // The end is exclusive, so the last day shown is the one before it.
    return DateUtils.formatDateRange(
        context,
        range.start.toEpochMilli(),
        range.end.toEpochMilli() - 1,
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH,
    )
}

/**
 * The top of the dashboard: total queries and the blocked share with their change
 * from the period before, a bar split by status, and the queries over time.
 */
@OptIn(ExperimentalLayoutApi::class)
/** The resolved, allowed and blocked counts of the range, with their colours. */
private class StatusCounts(val total: Long?, val resolved: Long?, val allowed: Long?, val blocked: Long?)

private fun Overview.counts(): StatusCounts {
    val totals = totals ?: return StatusCounts(null, null, null, null)
    val total = totals.values.sum()
    // A status with no queries is missing from the answer: that is zero, not unknown.
    val blocked = totals["blocked"] ?: 0L
    val allowed = totals["allowed"] ?: 0L
    return StatusCounts(total, (total - blocked - allowed).coerceAtLeast(0L), allowed, blocked)
}

/**
 * Four key numbers as a 2 by 2 bento: queries and blocked share with their change from
 * the previous period, then encrypted share with the protocol mix, and devices. One
 * column above 130% font, so large numbers never clip.
 */
@Composable
private fun Kpis(overview: Overview, taps: KpiTaps = KpiTaps()) {
    val format = remember { NumberFormat.getIntegerInstance() }
    val percent = remember { NumberFormat.getPercentInstance().apply { maximumFractionDigits = 1 } }
    val status = AppTheme.status
    val counts = overview.counts()
    val total = counts.total
    val previous = overview.previousTotals
    val blockedShare = if (total != null && total > 0) percent.format((counts.blocked ?: 0L).toDouble() / total) else null
    val protocols = overview[Breakdown.Protocols].valueOrNull
    val encrypted = overview[Breakdown.Encryption].valueOrNull?.let { share(it, "true") }
    val mix = protocols?.let { rows ->
        val sum = rows.sumOf { it.queries }.takeIf { it > 0 } ?: return@let null
        rows.sortedByDescending { it.queries }.take(2).joinToString(" · ") { "${shortProtocol(it.label ?: it.key)} ${percent.format(it.queries.toDouble() / sum)}" }
    }
    val devices = overview[Breakdown.Devices].valueOrNull
    val cards: List<@Composable (Modifier) -> Unit> = listOf(
        { m ->
            KpiCard(stringResource(R.string.overview_total_queries), total?.let(format::format), m, onClick = taps.queries, clickLabel = stringResource(R.string.overview_open_logs), icon = Icons.Rounded.QueryStats) {
                if (previous != null && total != null) {
                    ChangePill(stringResource(R.string.overview_change_queries), Change(total, previous.values.sum()), R.string.overview_more_queries, R.string.overview_fewer_queries)
                }
            }
        },
        { m ->
            KpiCard(stringResource(R.string.status_blocked), counts.blocked?.let(format::format), m, valueColor = status.blocked.color, onClick = taps.blocked, clickLabel = stringResource(R.string.overview_open_blocked), icon = Icons.Rounded.Block) {
                if (blockedShare != null) {
                    Surface(color = status.blocked.container, contentColor = status.blocked.onContainer, shape = CircleShape) {
                        Row(Modifier.padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Outlined.Block, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text(stringResource(R.string.overview_of_queries, blockedShare), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }
                }
                if (previous != null && total != null) {
                    ChangePill(stringResource(R.string.overview_change_blocked), Change(counts.blocked ?: 0L, previous["blocked"] ?: 0L), R.string.overview_more_blocked, R.string.overview_fewer_blocked)
                }
            }
        },
        { m ->
            KpiCard(stringResource(R.string.overview_encrypted), encrypted?.let(percent::format), m, help = stringResource(R.string.overview_encrypted_help), onClick = taps.encrypted, clickLabel = stringResource(R.string.overview_show_protocols), icon = Icons.Rounded.Lock) {
                if (mix != null) Text(mix, style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        { m ->
            KpiCard(stringResource(R.string.overview_devices), devices?.size?.let { format.format(it) }, m, onClick = taps.devices, clickLabel = stringResource(R.string.overview_show_devices), icon = Icons.Rounded.Devices) {
                val top = devices?.maxByOrNull { it.queries }
                if (top != null) {
                    Text(
                        stringResource(R.string.overview_most_active, deviceName(top, stringResource(R.string.overview_unidentified_device))),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
    )
    val oneColumn = LocalDensity.current.fontScale > 1.3f
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        cards.chunked(if (oneColumn) 1 else 2).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { card -> card(Modifier.weight(1f).fillMaxHeight()) }
            }
        }
    }
}

/** Where each KPI card leads when tapped. */
@Immutable
private data class KpiTaps(
    val queries: (() -> Unit)? = null,
    val blocked: (() -> Unit)? = null,
    val encrypted: (() -> Unit)? = null,
    val devices: (() -> Unit)? = null,
)

/** The index of the Dashboard item with [key]. The cached note shows only with cached data. */
private fun indexOf(key: String, cached: Boolean): Int =
    listOfNotNull("headline", "filters", "cached".takeIf { cached }, "kpis", "timeline", "glance", "domains", "reasons", "breakdowns", "devices")
        .indexOf(key).coerceAtLeast(0)

/** A KPI tile: a label, an emphasized number in even-width digits, and room for detail below. */
@Composable
private fun KpiCard(
    label: String,
    value: String?,
    modifier: Modifier = Modifier,
    valueColor: Color = Color.Unspecified,
    help: String? = null,
    onClick: (() -> Unit)? = null,
    clickLabel: String? = null,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    detail: @Composable ColumnScope.() -> Unit = {},
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, border = AppTheme.cardOutline, modifier = modifier) {
        Column(
            Modifier
                .then(if (onClick != null) Modifier.clickable(onClickLabel = clickLabel, onClick = onClick) else Modifier)
                .padding(16.dp)
                .semantics(mergeDescendants = true) { help?.let { stateDescription = it } },
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (icon != null) Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            AnimatedContent(targetState = value ?: "–", transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, label = "kpi") {
                Text(
                    it,
                    style = MaterialTheme.typography.headlineLargeEmphasized,
                    color = valueColor,
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = MaterialTheme.typography.headlineLargeEmphasized.fontSize),
                )
            }
            detail()
        }
    }
}

/** Queries over time, with the split by status above the chart. */
@Composable
private fun Timeline(overview: Overview, range: TimeRange, actions: OverviewActions) {
    val format = remember { NumberFormat.getIntegerInstance() }
    val percent = remember { NumberFormat.getPercentInstance().apply { maximumFractionDigits = 1 } }
    val status = AppTheme.status
    val counts = overview.counts()
    val total = counts.total
    val slices = listOf(
        Slice(stringResource(R.string.status_default), counts.resolved ?: 0L, MaterialTheme.colorScheme.primary),
        Slice(stringResource(R.string.status_allowed), counts.allowed ?: 0L, status.allowed.color),
        Slice(stringResource(R.string.status_blocked), counts.blocked ?: 0L, status.blocked.color),
    )
    fun share(value: Long?) = if (value != null && total != null && total > 0) percent.format(value.toDouble() / total) else "–"
    Panel {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(stringResource(R.string.overview_queries_over_time), style = MaterialTheme.typography.titleMediumEmphasized, modifier = Modifier.semantics { heading() })
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StatusBar(slices)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    slices.zip(listOf(counts.resolved, counts.allowed, counts.blocked)).forEach { (slice, value) ->
                        val amount = value?.let(format::format) ?: "–"
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "${slice.label}, ${share(value)}, $amount" },
                        ) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(slice.color))
                            Text(slice.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(amount, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"))
                        }
                    }
                }
            }
            AnimatedContent(targetState = overview.series, contentKey = { it::class }, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, label = "chart") { section ->
                when (section) {
                    Section.Loading -> Skeleton(lines = 4)
                    is Section.Failed -> InlineError(errorMessage(section.error), actions::retry)
                    is Section.Ready -> QueriesChart(section.value, range)
                }
            }
        }
    }
}

/**
 * The first thing the Dashboard says: whether this phone is protected by the selected
 * profile, on a tint that matches. Green when it is, red when Private DNS is set but
 * failing, amber when this phone does not use the profile (it may protect other devices).
 * Hidden with no network, where the offline banner already speaks. The button opens Setup.
 */
@Composable
private fun ProtectionCard(protection: Protection) {
    val status = protection.status
    if (status is PrivateDnsStatus.NoNetwork) return
    val open = LocalOpenSection.current
    val colors = AppTheme.status
    data class Look(val role: StatusRole, val icon: ImageVector, val title: String, val body: String)
    val look = when {
        status is PrivateDnsStatus.Hostname && !status.working ->
            Look(colors.blocked, Icons.Outlined.GppBad, stringResource(R.string.overview_dns_failing), stringResource(R.string.overview_protection_failing))
        status is PrivateDnsStatus.Hostname && status.match == HostnameMatch.ThisProfile ->
            Look(colors.allowed, Icons.Outlined.VerifiedUser, stringResource(R.string.overview_protected), stringResource(R.string.overview_protection_on, protection.profileName))
        status is PrivateDnsStatus.Hostname && status.match == HostnameMatch.OtherProfile ->
            Look(colors.warning, Icons.Outlined.Info, stringResource(R.string.overview_other_profile), stringResource(R.string.overview_protection_other))
        else -> Look(colors.warning, Icons.Outlined.GppMaybe, stringResource(R.string.overview_not_protected), stringResource(R.string.overview_protection_off))
    }
    val healthy = look.role == colors.allowed
    // While protected, NextDNS's own test confirms it live: the server that
    // answered, the protocol and the round trip. Refresh runs it again.
    val test = LocalConnectionTest.current
    var runs by remember { mutableIntStateOf(0) }
    val report by produceState<ConnectionReport?>(null, healthy, runs) {
        value = if (healthy) test() else null
    }
    val protocol = report?.takeIf { it.usingNextDns }?.protocolLabel
    val plain = protocol == "DNS"
    // Plain DNS reaches NextDNS but anyone on the network can read it: amber, not green.
    val role = if (plain) colors.warning else look.role
    val setup = stringResource(R.string.section_setup)
    Surface(
        color = role.container,
        contentColor = role.onContainer,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            Modifier.padding(start = 20.dp, top = 20.dp, bottom = 20.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(Modifier.size(48.dp).clip(CircleShape).background(role.color), contentAlignment = Alignment.Center) {
                Icon(look.icon, contentDescription = null, tint = role.onColor, modifier = Modifier.size(26.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val title = when {
                    plain -> stringResource(R.string.overview_unencrypted)
                    protocol != null -> stringResource(R.string.overview_protected_via, protocol)
                    else -> look.title
                }
                Text(title, style = MaterialTheme.typography.titleLargeEmphasized, modifier = Modifier.semantics { heading() })
                Text(look.body, style = MaterialTheme.typography.bodyMedium)
                report?.takeIf { it.usingNextDns }?.let { ConnectionLine(it) }
                if (!healthy) {
                    // Not protected here: the way out is one labelled tap away, under the reason.
                    FilledTonalButton(
                        onClick = { open(ProfileSection.Setup) },
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = role.color, contentColor = role.onColor),
                        modifier = Modifier.padding(top = 10.dp),
                    ) { Text(stringResource(R.string.overview_fix_setup)) }
                }
            }
            if (healthy) {
                Column {
                    IconButton(onClick = { runs++ }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.overview_test_again))
                    }
                    IconButton(onClick = { open(ProfileSection.Setup) }) {
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = setup)
                    }
                }
            }
        }
    }
}

/** The live test's server, protocol and round trip, as small glyph and text pairs. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConnectionLine(report: ConnectionReport) {
    val description = stringResource(R.string.overview_connection, listOfNotNull(report.server, report.protocolLabel, "${report.latencyMs} ms").joinToString(", "))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(top = 6.dp).clearAndSetSemantics { contentDescription = description },
    ) {
        @Composable
        fun part(icon: ImageVector, text: String) = Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp))
            Text(text, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(start = 4.dp))
        }
        report.server?.let { part(Icons.Rounded.Dns, it) }
        report.protocolLabel?.let { part(Icons.Rounded.Lock, it) }
        part(Icons.Rounded.Speed, "${report.latencyMs} ms")
    }
}

/** One bar split by status, in proportion. */
@Composable
private fun StatusBar(slices: List<Slice>) {
    val total = slices.sumOf { it.value }
    Row(
        Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (total > 0) {
            slices.filter { it.value > 0 }.forEach { slice ->
                val weight by animateFloatAsState(slice.value.toFloat() / total, MaterialTheme.motionScheme.slowEffectsSpec(), label = "status")
                Box(Modifier.weight(weight.coerceAtLeast(0.005f)).fillMaxHeight().background(slice.color))
            }
        }
    }
}

/** A small label above a number. */
@Composable
private fun Overline(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
}

/** "↑ 12%" in a small pill, read as "Queries up 12% from the previous period". Nothing when there is no earlier figure. */
@Composable
private fun ChangePill(label: String, change: Change, @StringRes more: Int, @StringRes fewer: Int) {
    val ratio = change.ratio ?: return
    val percent = remember { NumberFormat.getPercentInstance().apply { maximumFractionDigits = 0 } }
    val up = ratio >= 0
    val amount = percent.format(kotlin.math.abs(ratio))
    val description = stringResource(if (up) R.string.overview_change_up else R.string.overview_change_down, label, amount)
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = CircleShape,
        modifier = Modifier.padding(top = 4.dp).clearAndSetSemantics { contentDescription = description },
    ) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Icon(if (up) Icons.Outlined.ArrowUpward else Icons.Outlined.ArrowDownward, contentDescription = null, modifier = Modifier.size(with(LocalDensity.current) { 13.sp.toDp() }))
            Text(stringResource(if (up) more else fewer, amount), style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

/**
 * Key numbers under the headline, in one panel: the shares of encrypted,
 * DNSSEC-validated and IPv6 queries, the average, the busiest time and the
 * number of devices. Two to a row on phones, three on wider windows.
 */
@Composable
private fun Glance(overview: Overview) {
    val format = remember { NumberFormat.getIntegerInstance() }
    val percent = remember { NumberFormat.getPercentInstance().apply { maximumFractionDigits = 1 } }
    val series = overview.series.valueOrNull
    // Hourly buckets name the hour, daily ones the day: a midnight time on a daily bucket would mislead.
    val daily = (series?.intervalSeconds ?: 0L) >= 86_400
    val timeFormatter = remember(daily) {
        val skeleton = if (daily) "EEEMMMd" else "EEEjmm"
        DateTimeFormatterBuilder().appendPattern(android.text.format.DateFormat.getBestDateTimePattern(java.util.Locale.getDefault(), skeleton)).toFormatter().withZone(ZoneId.systemDefault())
    }
    val average = remember(series) { series?.let { averageRate(it) } }
    val peak = remember(series) { series?.peak() }
    val dnssec = overview[Breakdown.Dnssec].valueOrNull?.let { share(it, "true") }
    val ipv6 = overview[Breakdown.IpVersions].valueOrNull?.let { share(it, "6") }
    val metrics = listOf(
        Metric(stringResource(R.string.overview_dnssec), dnssec?.let(percent::format), help = stringResource(R.string.overview_dnssec_help)),
        Metric(stringResource(R.string.overview_ipv6), ipv6?.let(percent::format), help = stringResource(R.string.overview_ipv6_help)),
        Metric(stringResource(if (average?.perHour == true) R.string.overview_per_hour else R.string.overview_per_day), average?.let { format.format(it.value) }),
        // The label promises a time, so the time is the value and the count is the detail.
        Metric(
            stringResource(R.string.overview_peak),
            peak?.let { timeFormatter.format(it.first) },
            peak?.let { pluralStringResource(R.plurals.overview_peak_queries, it.second.toInt().coerceAtLeast(0), format.format(it.second)) },
        ),
    )
    val line = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    Panel {
        Column(Modifier.padding(vertical = 4.dp)) {
            BoxWithConstraints {
                val perRow = if (maxWidth >= 600.dp) 4 else 2
                Column {
                    metrics.chunked(perRow).forEachIndexed { r, row ->
                        if (r > 0) HorizontalDivider(color = line, modifier = Modifier.padding(horizontal = 20.dp))
                        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(horizontal = 4.dp)) {
                            row.forEachIndexed { i, metric ->
                                if (i > 0) VerticalDivider(color = line, modifier = Modifier.padding(vertical = 12.dp))
                                MetricCell(metric, Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class Metric(val label: String, val value: String?, val detail: String? = null, val help: String? = null)

@Composable
private fun MetricCell(metric: Metric, modifier: Modifier = Modifier) {
    // A metric with a plain-language explanation shows it in a tooltip on tap, marked by an info icon.
    val tooltip = rememberTooltipState(isPersistent = true)
    val scope = rememberCoroutineScope()
    val cell: @Composable (Modifier) -> Unit = { m ->
        Column(
            m.fillMaxHeight().semantics(mergeDescendants = true) {}.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(metric.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (metric.help != null) {
                    Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                }
            }
            AnimatedContent(targetState = metric.value ?: "–", transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, label = "metric") {
                Text(it, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = MaterialTheme.typography.titleLarge.fontSize))
            }
            if (metric.detail != null) {
                Text(metric.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    if (metric.help == null) {
        cell(modifier)
        return
    }
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { RichTooltip(title = { Text(metric.label) }) { Text(metric.help) } },
        state = tooltip,
        modifier = modifier,
    ) {
        cell(
            Modifier.clickable(onClickLabel = stringResource(R.string.overview_explain)) { scope.launch { tooltip.show() } }
                .semantics { stateDescription = metric.help },
        )
    }
}

/** Queries per day, or per hour for ranges shorter than a day and a half. */
private data class Rate(val value: Long, val perHour: Boolean)

private fun averageRate(series: AnalyticsSeries): Rate? {
    val (total, _) = series.lines() ?: return null
    val interval = series.intervalSeconds ?: return null
    val seconds = interval * series.times.size
    if (seconds <= 0) return null
    val sum = total.sum()
    return if (seconds < 36 * 3600) Rate(sum * 3600 / seconds, perHour = true) else Rate(sum * 86_400 / seconds, perHour = false)
}

/** The share of queries whose key is [key], or null when there were none. */
private fun share(rows: List<AnalyticsRow>, key: String): Double? {
    val total = rows.sumOf { it.queries }
    if (total == 0L) return null
    return rows.filter { it.key == key }.sumOf { it.queries }.toDouble() / total
}

@Composable
private fun QueriesChart(series: AnalyticsSeries, range: TimeRange) {
    val (total, blocked) = remember(series) { series.lines() } ?: run {
        Text(stringResource(R.string.overview_no_data), style = MaterialTheme.typography.bodyMedium)
        return
    }
    val format = remember { NumberFormat.getIntegerInstance() }
    val hours = range == PresetRange.Hour || range == PresetRange.Day
    val style = if (hours) FormatStyle.SHORT else FormatStyle.MEDIUM
    val formatter = remember(style, hours) {
        (if (hours) DateTimeFormatter.ofLocalizedTime(style) else DateTimeFormatter.ofLocalizedDate(style))
            .withZone(ZoneId.systemDefault())
    }
    val timeFormatter = remember { DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withZone(ZoneId.systemDefault()) }
    val peak = remember(series) { series.peak() }
    val summary = stringResource(
        R.string.overview_chart_summary,
        format.format(total.sum()),
        format.format(blocked.sum()),
        peak?.let { timeFormatter.format(it.first) } ?: "–",
        format.format(peak?.second ?: 0L),
    )
    LineChart(
        lines = listOf(
            ChartLine(stringResource(R.string.overview_all_queries), MaterialTheme.colorScheme.primary, total),
            ChartLine(stringResource(R.string.status_blocked), AppTheme.status.blocked.color, blocked),
        ),
        startLabel = formatter.format(series.times.first()),
        endLabel = formatter.format(series.times.last()),
        maxLabel = format.format(total.maxOrNull() ?: 0L),
        summary = summary,
        rowLabels = series.times.map(timeFormatter::format),
        format = format::format,
    )
}

@Composable
private fun DomainsCard(
    overview: Overview,
    actions: OverviewActions,
    count: (Long) -> String,
    blockedOnly: Boolean,
    onBlockedOnly: (Boolean) -> Unit,
    onDomain: (String) -> Unit,
) {
    val openLogs = LocalOpenLogsFiltered.current
    val breakdown = if (blockedOnly) Breakdown.BlockedDomains else Breakdown.Domains
    val color = if (blockedOnly) AppTheme.status.blocked.color else MaterialTheme.colorScheme.primary
    RankedCard(
        stringResource(R.string.overview_top_domains),
        overview[breakdown],
        actions,
        count,
        color = color,
        trailing = {
            SingleChoiceSegmentedButtonRow {
                SegmentedButton(selected = !blockedOnly, onClick = { onBlockedOnly(false) }, shape = SegmentedButtonDefaults.itemShape(0, 2), icon = {}) {
                    Text(stringResource(R.string.overview_all_queries), maxLines = 1)
                }
                SegmentedButton(selected = blockedOnly, onClick = { onBlockedOnly(true) }, shape = SegmentedButtonDefaults.itemShape(1, 2), icon = {}) {
                    Text(stringResource(R.string.status_blocked), maxLines = 1)
                }
            }
        },
        toItem = { BarItem(it.key, it.key, it.queries, favicon = true) },
        onLongClick = { onDomain(it.key) },
    ) { openLogs(LogFilter(search = it.key, status = if (blockedOnly) StatusFilter.Blocked else StatusFilter.All)) }
}

/**
 * A card for one section: a skeleton while it loads, the error with a retry
 * when it failed, "no data" when it is empty, and [content] otherwise.
 */
@Composable
private fun <T> SectionCard(
    title: String,
    section: Section<T>,
    actions: OverviewActions,
    subtitle: String? = null,
    header: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable (T) -> Unit,
) {
    Panel {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.semantics { heading() })
                    if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                trailing?.invoke()
            }
            header?.invoke()
            // Fades from the skeleton to the data, or to the error, instead of popping.
            AnimatedContent(targetState = section, contentKey = { it::class }, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, label = "section") { section ->
                when (section) {
                    Section.Loading -> Skeleton(lines = 3)
                    is Section.Failed -> InlineError(errorMessage(section.error), actions::retry)
                    is Section.Ready -> {
                        val value = section.value
                        if (value is List<*> && value.isEmpty()) {
                            Text(stringResource(R.string.overview_no_data), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            content(value)
                        }
                    }
                }
            }
        }
    }
}

/** The container of chart and list cards: a tonal surface, 20dp round, with no shadow. */
@Composable
private fun Panel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        border = AppTheme.cardOutline,
        modifier = modifier.fillMaxWidth(),
        content = content,
    )
}

@Composable
private fun ReasonSheet(reason: ReasonDrillDown, actions: OverviewActions, count: (Long) -> String, onDomain: (String) -> Unit) {
    ModalBottomSheet(onDismissRequest = actions::closeReason) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(reason.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            Text(stringResource(R.string.overview_reason_blocked), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            when (val domains = reason.domains) {
                Section.Loading -> Skeleton(lines = 4)
                is Section.Failed -> InlineError(errorMessage(domains.error)) { actions.openReason(reason.id, reason.name) }
                is Section.Ready -> if (domains.value.isEmpty()) {
                    Text(stringResource(R.string.overview_no_data), style = MaterialTheme.typography.bodyMedium)
                } else {
                    BarList(domains.value.map { BarItem(it.key, it.key, it.queries, favicon = true) }, AppTheme.status.blocked.color, count, onClick = { onDomain(it.key) })
                }
            }
        }
    }
}

/** A failed section: the reason and a retry, small enough that a screen of failures stays readable. */
@Composable
private fun InlineError(message: String, onRetry: () -> Unit) {
    if (LocalQuietFailures.current) {
        Text(stringResource(R.string.overview_not_loaded), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
        Text(message, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
    }
}

private inline fun <T, R> Section<T>.map(transform: (T) -> R): Section<R> = when (this) {
    is Section.Ready -> Section.Ready(transform(value))
    is Section.Failed -> this
    Section.Loading -> Section.Loading
}

/** The usual short names for encrypted DNS, so a ring centre fits "DoH" where "DNS-over-HTTPS" would break. */
private fun shortProtocol(label: String): String = when (label.lowercase()) {
    "dns-over-https" -> "DoH"
    "dns-over-tls" -> "DoT"
    "dns-over-quic" -> "DoQ"
    else -> label
}
