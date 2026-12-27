@file:OptIn(ExperimentalMaterial3Api::class)

package com.doubleangels.nextdnsmanagement.overview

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
            override fun messageShown(id: Long) = model.messageShown(id)
            override fun shareReport(rangeLabel: String, colors: ReportColors) {
                val overview = model.state.value.overview
                runCatching { ReportImage.share(context, ReportImage.render(context, overview, rangeLabel, colors)) }
            }
            override fun addTo(kind: ListKind, domain: String) = model.addTo(kind, domain)
            override fun allowFor(domain: String) = model.allowFor(domain)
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
    LaunchedEffect(state.message?.id) {
        val message = state.message ?: return@LaunchedEffect
        if (messageText != null) snackbar.showSnackbar(messageText)
        actions.messageShown(message.id)
    }
    Box(modifier.fillMaxSize()) {
    AppPullToRefresh(isRefreshing = state.refreshing, onRefresh = actions::refresh, modifier = Modifier.fillMaxSize()) {
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Adaptive(minSize = 360.dp),
            contentPadding = PaddingValues(16.dp),
            verticalItemSpacing = 12.dp,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "filters", span = StaggeredGridItemSpan.FullLine) { Filters(state, actions) }
            state.cachedAt?.let { at ->
                item(key = "cached", span = StaggeredGridItemSpan.FullLine) { CachedNote(at) }
            }
            item(key = "headline", span = StaggeredGridItemSpan.FullLine) { Hero(overview, state.filter.range, actions, protection) }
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
                // A tap shows that device alone, as the device filter would.
                RankedCard(
                    stringResource(R.string.overview_devices),
                    overview[Breakdown.Devices],
                    actions,
                    count,
                    limit = 4,
                    toItem = { BarItem(it.key, deviceName(it, unidentified), it.queries) },
                ) { actions.setDevice(it.key) }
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
        }
    }
    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
    state.reason?.let { reason -> ReasonSheet(reason, actions, count) { actions.closeReason(); domain = it } }
    country?.let { code ->
        val row = overview[Breakdown.Countries].valueOrNull?.firstOrNull { it.key == code }
        if (row == null) {
            country = null
        } else {
            CountrySheet(row, onDismiss = { country = null }) { country = null; domain = it }
        }
    }
    domain?.let { DomainSheet(it, actions, onDismiss = { domain = null }) }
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
                is Section.Failed -> {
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
                    Donut(slices, Modifier.size(84.dp).align(Alignment.CenterHorizontally), thickness = 12.dp) {
                        Text(percent.format(slices.first().value.toDouble() / total), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                    }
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
    onClick: ((BarItem) -> Unit)? = null,
) {
    var all by rememberSaveable { mutableStateOf(false) }
    SectionCard(title, section, actions, subtitle, header = header, trailing = trailing) { rows ->
        val ordered = if (sort) rows.sortedByDescending { it.queries } else rows
        val items = ordered.map { toItem(it) }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            above?.invoke(rows)
            BarList(items.take(limit), color, count, onClick)
            if (items.size > limit) {
                TextButton(onClick = { all = true }, modifier = Modifier.align(Alignment.End)) {
                    Text(stringResource(R.string.overview_see_all, items.size))
                }
            }
        }
        if (all) {
            ModalBottomSheet(onDismissRequest = { all = false }) {
                Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                    BarList(items, color, count, onClick?.let { click -> { item: BarItem -> all = false; click(item) } })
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
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val presets = PresetRange.entries
            val labels = listOf(R.string.range_day, R.string.range_week, R.string.range_month, R.string.range_quarter)
            SingleChoiceSegmentedButtonRow(Modifier.weight(1f, fill = false).widthIn(max = 480.dp)) {
                presets.forEachIndexed { index, preset ->
                    SegmentedButton(
                        selected = filter.range == preset,
                        onClick = { actions.setRange(preset) },
                        shape = SegmentedButtonDefaults.itemShape(index, presets.size),
                        icon = {},
                    ) { Text(stringResource(labels[index]), maxLines = 1) }
                }
            }
            IconButton(onClick = { picking = true }) {
                Icon(Icons.Outlined.DateRange, contentDescription = stringResource(R.string.overview_range_custom))
            }
            val rangeLabel = rangeLabel(filter.range)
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
        // Wraps rather than scrolls, so no chip is hidden off screen at large font sizes.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val range = filter.range
            if (range is CustomRange) {
                InputChip(
                    selected = true,
                    onClick = { picking = true },
                    label = { Text(formatRange(range)) },
                    trailingIcon = {
                        IconButton(onClick = { actions.setRange(PresetRange.Week) }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.overview_range_clear), modifier = Modifier.size(18.dp))
                        }
                    },
                )
            }
            DeviceFilter(state, actions)
            FilterChip(
                selected = filter.root,
                onClick = { actions.setRoot(!filter.root) },
                label = { Text(stringResource(R.string.overview_group_root)) },
                leadingIcon = if (filter.root) { { Icon(Icons.Filled.Check, contentDescription = null, Modifier.size(18.dp)) } } else null,
            )
        }
    }
    if (picking) RangePicker(onDismiss = { picking = false }) { picked -> picking = false; actions.setRange(picked) }
}

@Composable
private fun DeviceFilter(state: OverviewUiState, actions: OverviewActions) {
    val unidentified = stringResource(R.string.overview_unidentified_device)
    val devices = state.overview[Breakdown.Devices].valueOrNull.orEmpty()
    val selected = state.filter.device
    var open by remember { mutableStateOf(false) }
    val selectedName = selected?.let { id -> devices.firstOrNull { it.key == id }?.let { deviceName(it, unidentified) } ?: id }
    Column {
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
                onClick = { open = false; actions.setDevice(null) },
                trailingIcon = { if (selected == null) Icon(Icons.Filled.Check, contentDescription = null) },
            )
            devices.forEach { device ->
                DropdownMenuItem(
                    text = { Text(deviceName(device, unidentified)) },
                    onClick = { open = false; actions.setDevice(device.key) },
                    trailingIcon = { if (selected == device.key) Icon(Icons.Filled.Check, contentDescription = null) },
                )
            }
        }
    }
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
    PresetRange.Day -> stringResource(R.string.report_range_day)
    PresetRange.Week -> stringResource(R.string.report_range_week)
    PresetRange.Month -> stringResource(R.string.report_range_month)
    PresetRange.Quarter -> stringResource(R.string.report_range_quarter)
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
@Composable
private fun Hero(overview: Overview, range: TimeRange, actions: OverviewActions, protection: Protection?) {
    val totals = overview.totals
    val format = remember { NumberFormat.getIntegerInstance() }
    val percent = remember { NumberFormat.getPercentInstance().apply { maximumFractionDigits = 1 } }
    val status = AppTheme.status
    val total = totals?.values?.sum()
    // A status with no queries is missing from the answer: that is zero, not unknown.
    val blocked = totals?.let { it["blocked"] ?: 0L }
    val allowed = totals?.let { it["allowed"] ?: 0L }
    val resolved = if (total != null) (total - (blocked ?: 0L) - (allowed ?: 0L)).coerceAtLeast(0L) else null
    val slices = listOf(
        Slice(stringResource(R.string.status_default), resolved ?: 0L, MaterialTheme.colorScheme.primary),
        Slice(stringResource(R.string.status_allowed), allowed ?: 0L, status.allowed.color),
        Slice(stringResource(R.string.status_blocked), blocked ?: 0L, status.blocked.color),
    )
    fun share(value: Long?) = if (value != null && total != null && total > 0) percent.format(value.toDouble() / total) else "–"
    val previous = overview.previousTotals
    Panel {
        Column {
        protection?.let { ProtectionRow(it) }
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Overline(stringResource(R.string.overview_total_queries))
                    Text(
                        total?.let(format::format) ?: "–",
                        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        autoSize = TextAutoSize.StepBased(minFontSize = 22.sp, maxFontSize = MaterialTheme.typography.displaySmall.fontSize),
                    )
                    if (previous != null && total != null) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ChangePill(stringResource(R.string.overview_change_queries), Change(total, previous.values.sum()))
                            Text(stringResource(R.string.report_vs_previous), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.semantics(mergeDescendants = true) {}) {
                    Overline(stringResource(R.string.status_blocked))
                    Text(share(blocked), style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.SemiBold), color = status.blocked.color, maxLines = 1)
                    if (previous != null && total != null) ChangePill(stringResource(R.string.overview_change_blocked), Change(blocked ?: 0L, previous["blocked"] ?: 0L))
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StatusBar(slices)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    slices.zip(listOf(resolved, allowed, blocked)).forEach { (slice, value) ->
                        val amount = value?.let(format::format) ?: "–"
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "${slice.label}, ${share(value)}, $amount" },
                        ) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(slice.color))
                            Text(slice.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(amount, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            Text(stringResource(R.string.overview_queries_over_time), style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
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
}

/**
 * The first thing the Overview says: whether this phone is protected by the
 * selected profile. Red only when Private DNS is set but failing, which is an
 * error; the other states are facts, since the profile may protect other
 * devices. Hidden with no network, where the offline banner already speaks.
 * A tap opens Setup, which explains each state and how to fix it.
 */
@Composable
private fun ProtectionRow(protection: Protection) {
    val status = protection.status
    if (status is PrivateDnsStatus.NoNetwork) return
    val open = LocalOpenSection.current
    val scheme = MaterialTheme.colorScheme
    val (icon, tint, text) = when {
        status is PrivateDnsStatus.Hostname && !status.working ->
            Triple(Icons.Outlined.ErrorOutline, scheme.error, stringResource(R.string.overview_protection_failing))
        status is PrivateDnsStatus.Hostname && status.match == HostnameMatch.ThisProfile ->
            Triple(Icons.Outlined.VerifiedUser, AppTheme.status.allowed.color, stringResource(R.string.overview_protection_on, protection.profileName))
        status is PrivateDnsStatus.Hostname && status.match == HostnameMatch.OtherProfile ->
            Triple(Icons.Outlined.Info, scheme.onSurfaceVariant, stringResource(R.string.overview_protection_other))
        else -> Triple(Icons.Outlined.GppMaybe, scheme.onSurfaceVariant, stringResource(R.string.overview_protection_off))
    }
    val failing = tint == scheme.error
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .background(if (failing) scheme.errorContainer.copy(alpha = 0.5f) else Color.Transparent)
                .clickable(onClickLabel = stringResource(R.string.section_setup)) { open(ProfileSection.Setup) }
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = if (failing) scheme.error else scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.6f))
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
private fun ChangePill(label: String, change: Change) {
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
            Text(amount, style = MaterialTheme.typography.labelMedium)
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
    val timeFormatter = remember { DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withZone(ZoneId.systemDefault()) }
    val average = remember(series) { series?.let { averageRate(it) } }
    val peak = remember(series) { series?.peak() }
    val devices = overview[Breakdown.Devices].valueOrNull?.size
    val encrypted = overview[Breakdown.Encryption].valueOrNull?.let { share(it, "true") }
    val dnssec = overview[Breakdown.Dnssec].valueOrNull?.let { share(it, "true") }
    val ipv6 = overview[Breakdown.IpVersions].valueOrNull?.let { share(it, "6") }
    val metrics = listOf(
        Metric(stringResource(R.string.overview_encrypted), encrypted?.let(percent::format)),
        Metric(stringResource(R.string.overview_dnssec), dnssec?.let(percent::format)),
        Metric(stringResource(R.string.overview_ipv6), ipv6?.let(percent::format)),
        Metric(stringResource(if (average?.perHour == true) R.string.overview_per_hour else R.string.overview_per_day), average?.let { format.format(it.value) }),
        Metric(stringResource(R.string.overview_peak), peak?.let { format.format(it.second) }, peak?.let { timeFormatter.format(it.first) }),
        Metric(stringResource(R.string.overview_devices), devices?.let(format::format)),
    )
    val line = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    Panel {
        Column(Modifier.padding(vertical = 4.dp)) {
            BoxWithConstraints {
                val perRow = if (maxWidth >= 600.dp) 3 else 2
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

private data class Metric(val label: String, val value: String?, val detail: String? = null)

@Composable
private fun MetricCell(metric: Metric, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxHeight().semantics(mergeDescendants = true) {}.padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(metric.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        AnimatedContent(targetState = metric.value ?: "–", transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, label = "metric") {
            Text(it, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold), maxLines = 1)
        }
        if (metric.detail != null) {
            Text(metric.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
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
    val style = if (range == PresetRange.Day) FormatStyle.SHORT else FormatStyle.MEDIUM
    val formatter = remember(style) {
        (if (range == PresetRange.Day) DateTimeFormatter.ofLocalizedTime(style) else DateTimeFormatter.ofLocalizedDate(style))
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
    ) { onDomain(it.key) }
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

/** The container every dashboard section sits in: a quiet surface with a hairline edge. */
@Composable
private fun Panel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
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
                    BarList(domains.value.map { BarItem(it.key, it.key, it.queries, favicon = true) }, AppTheme.status.blocked.color, count) { onDomain(it.key) }
                }
            }
        }
    }
}

/** A failed section: the reason and a retry, small enough that a screen of failures stays readable. */
@Composable
private fun InlineError(message: String, onRetry: () -> Unit) {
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
