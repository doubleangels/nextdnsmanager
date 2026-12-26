@file:OptIn(ExperimentalMaterial3Api::class)

package com.doubleangels.nextdnsmanagement.overview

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
    OverviewScreen(state, actions, modifier)
}

@Composable
fun OverviewScreen(state: OverviewUiState, actions: OverviewActions, modifier: Modifier = Modifier) {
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
            item(key = "headline", span = StaggeredGridItemSpan.FullLine) { Headline(overview) }
            item(key = "glance", span = StaggeredGridItemSpan.FullLine) { Glance(overview) }
            item(key = "chart", span = StaggeredGridItemSpan.FullLine) {
                SectionCard(stringResource(R.string.overview_queries_over_time), overview.series, actions, icon = Icons.AutoMirrored.Outlined.ShowChart) { series ->
                    QueriesChart(series, state.filter.range)
                }
            }
            item(key = "domains") { DomainsCard(overview, actions, count) { domain = it } }
            item(key = "reasons") {
                SectionCard(stringResource(R.string.overview_block_reasons), overview[Breakdown.Reasons], actions, stringResource(R.string.overview_tap_reason), icon = Icons.Outlined.Block) { rows ->
                    BarList(rows.map { BarItem(it.key, it.label ?: it.key, it.queries) }, AppTheme.status.blocked.color, count) {
                        actions.openReason(it.key, it.label)
                    }
                }
            }
            item(key = "devices") {
                val unidentified = stringResource(R.string.overview_unidentified_device)
                SectionCard(stringResource(R.string.overview_devices), overview[Breakdown.Devices], actions, icon = Icons.Outlined.Devices) { rows ->
                    // A tap shows that device alone, as the device filter would.
                    BarList(rows.map { BarItem(it.key, deviceName(it, unidentified), it.queries) }, MaterialTheme.colorScheme.primary, count) {
                        actions.setDevice(it.key)
                    }
                }
            }
            item(key = "ips") {
                val vpn = stringResource(R.string.overview_vpn)
                val cellular = stringResource(R.string.overview_cellular)
                SectionCard(stringResource(R.string.overview_client_ips), overview[Breakdown.ClientIps], actions, icon = Icons.Outlined.Router) { rows ->
                    BarList(rows.map { it.toIpItem(vpn, cellular) }, MaterialTheme.colorScheme.primary, count)
                }
            }
            distributionCard("protocols", R.string.overview_protocols, Icons.Outlined.SwapHoriz, Breakdown.Protocols, overview, actions, count)
            distributionCard("types", R.string.overview_query_types, Icons.Outlined.Category, Breakdown.QueryTypes, overview, actions, count)
            distributionCard("ipversions", R.string.overview_ip_versions, Icons.Outlined.Lan, Breakdown.IpVersions, overview, actions, count) { "IPv" + it.key }
            item(key = "countries") {
                SectionCard(stringResource(R.string.overview_countries), overview[Breakdown.Countries], actions, icon = Icons.Outlined.Public) { rows ->
                    val byCountry = remember(rows) { rows.associate { it.key.uppercase() to it.queries } }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CountryHeatMap(byCountry, Modifier.padding(vertical = 4.dp))
                        BarList(
                            rows.sortedByDescending { it.queries }.take(6).map { row -> BarItem(row.key, listOfNotNull(flagOf(row.key), row.label ?: row.key).joinToString(" "), row.queries) },
                            MaterialTheme.colorScheme.primary,
                            count,
                        ) { country = it.key }
                    }
                }
            }
            item(key = "companies") {
                val others = stringResource(R.string.overview_others)
                SectionCard(
                    stringResource(R.string.overview_companies),
                    overview[Breakdown.Companies],
                    actions,
                    stringResource(R.string.overview_companies_subtitle),
                    icon = Icons.Outlined.Business,
                ) { rows ->
                    val palette = chartPalette()
                    // Named companies by size, with everything else last.
                    val slices = rows.sortedWith(compareBy<AnalyticsRow> { it.key == "others" }.thenByDescending { it.queries }).mapIndexed { i, row ->
                        val other = row.key == "others"
                        Slice(if (other) others else row.key.replaceFirstChar(Char::titlecase), row.queries, if (other) palette.last() else palette[i % (palette.size - 1)])
                    }
                    Distribution(slices, count)
                }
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

/** A card with a donut and legend, for breakdowns with a few parts. */
private fun androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope.distributionCard(
    key: String,
    title: Int,
    icon: ImageVector,
    breakdown: Breakdown,
    overview: Overview,
    actions: OverviewActions,
    count: (Long) -> String,
    label: @Composable (AnalyticsRow) -> String = { it.label ?: it.key },
) = item(key = key) {
    SectionCard(stringResource(title), overview[breakdown], actions, icon = icon) { rows ->
        val palette = chartPalette()
        val others = stringResource(R.string.overview_others)
        val slices = rows.mapIndexed { i, row -> Slice(label(row), row.queries, palette[i % (palette.size - 1)]) }
            .top(6, others, palette.last())
            .mapIndexed { i, slice -> if (slice.label == others) slice else slice.copy(color = palette[i % (palette.size - 1)]) }
        Distribution(slices, count)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Headline(overview: Overview) {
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
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.semantics(mergeDescendants = true) {}) {
                    Text(stringResource(R.string.overview_total_queries), style = MaterialTheme.typography.titleMedium)
                    Text(
                        total?.let(format::format) ?: "–",
                        style = MaterialTheme.typography.displayMediumEmphasized,
                        maxLines = 1,
                        autoSize = TextAutoSize.StepBased(minFontSize = 24.sp, maxFontSize = MaterialTheme.typography.displayMediumEmphasized.fontSize),
                    )
                }
                val previous = overview.previousTotals
                if (previous != null && total != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            ChangeLine(stringResource(R.string.overview_change_queries), Change(total, previous.values.sum()))
                            ChangeLine(stringResource(R.string.overview_change_blocked), Change(blocked ?: 0L, previous["blocked"] ?: 0L))
                        }
                        Text(stringResource(R.string.report_vs_previous), style = MaterialTheme.typography.labelSmall, color = LocalContentColor.current.copy(alpha = 0.75f))
                    }
                }
                // The legend stays compact on wide windows, next to the number it explains.
                Column(Modifier.widthIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    slices.zip(listOf(resolved, allowed, blocked)).forEach { (slice, value) ->
                        LegendRow(slice.label, share(value), value?.let(format::format) ?: "–", slice.color, LocalContentColor.current.copy(alpha = 0.8f))
                    }
                }
            }
            Donut(slices, Modifier.size(128.dp), thickness = 18.dp, track = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.1f)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(share(blocked), style = MaterialTheme.typography.titleLargeEmphasized)
                    Text(stringResource(R.string.status_blocked), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

/** "Queries ▲ 12% vs previous period". Nothing when the previous period had no queries. */
@Composable
private fun ChangeLine(label: String, change: Change) {
    val ratio = change.ratio ?: return
    val percent = remember { NumberFormat.getPercentInstance().apply { maximumFractionDigits = 0 } }
    val up = ratio >= 0
    val text = "${percent.format(kotlin.math.abs(ratio))} $label"
    val description = stringResource(if (up) R.string.overview_change_up else R.string.overview_change_down, label, percent.format(kotlin.math.abs(ratio)))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = description },
    ) {
        Icon(
            if (up) Icons.Outlined.ArrowUpward else Icons.Outlined.ArrowDownward,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
        )
        Text(text, style = MaterialTheme.typography.labelMedium)
    }
}

/**
 * Key numbers under the headline, two or four to a row: blocked and allowed counts,
 * the shares of encrypted, DNSSEC-validated and IPv6 queries, the average, the busiest
 * time and the number of devices.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Glance(overview: Overview) {
    val format = remember { NumberFormat.getIntegerInstance() }
    val percent = remember { NumberFormat.getPercentInstance().apply { maximumFractionDigits = 1 } }
    val totals = overview.totals
    val total = totals?.values?.sum()
    val series = overview.series.valueOrNull
    val status = AppTheme.status
    val timeFormatter = remember { DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withZone(ZoneId.systemDefault()) }
    val average = remember(series) { series?.let { averageRate(it) } }
    val peak = remember(series) { series?.peak() }
    val devices = overview[Breakdown.Devices].valueOrNull?.size
    val blocked = totals?.let { it["blocked"] ?: 0L }
    val allowed = totals?.let { it["allowed"] ?: 0L }
    fun of(value: Long?) = if (value != null && total != null && total > 0) value.toDouble() / total else null
    val encrypted = overview[Breakdown.Encryption].valueOrNull?.let { share(it, "true") }
    val dnssec = overview[Breakdown.Dnssec].valueOrNull?.let { share(it, "true") }
    val ipv6 = overview[Breakdown.IpVersions].valueOrNull?.let { share(it, "6") }
    val resources = LocalResources.current
    val ofAll = { value: Double? -> value?.let { resources.getString(R.string.overview_blocked_share, percent.format(it)) } }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.overview_glance),
            style = MaterialTheme.typography.titleMediumEmphasized,
            modifier = Modifier.padding(start = 4.dp, top = 4.dp).semantics { heading() },
        )
        BoxWithConstraints {
            val perRow = if (maxWidth >= 600.dp) 4 else 2
            FlowRow(
                maxItemsInEachRow = perRow,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                val tile = Modifier.weight(1f).fillMaxRowHeight()
                GlanceTile(stringResource(R.string.status_blocked), blocked?.let(format::format), Icons.Outlined.Block, status.blocked.color, tile, detail = ofAll(of(blocked)), progress = of(blocked))
                GlanceTile(stringResource(R.string.status_allowed), allowed?.let(format::format), Icons.Outlined.Verified, status.allowed.color, tile, detail = ofAll(of(allowed)), progress = of(allowed))
                GlanceTile(stringResource(R.string.overview_encrypted), encrypted?.let(percent::format), Icons.Outlined.Lock, MaterialTheme.colorScheme.tertiary, tile, progress = encrypted)
                GlanceTile(stringResource(R.string.overview_dnssec), dnssec?.let(percent::format), Icons.Outlined.VerifiedUser, MaterialTheme.colorScheme.secondary, tile, progress = dnssec)
                GlanceTile(stringResource(R.string.overview_ipv6), ipv6?.let(percent::format), Icons.Outlined.Lan, MaterialTheme.colorScheme.primary, tile, progress = ipv6)
                GlanceTile(
                    stringResource(if (average?.perHour == true) R.string.overview_per_hour else R.string.overview_per_day),
                    average?.let { format.format(it.value) },
                    Icons.Outlined.Speed,
                    MaterialTheme.colorScheme.primary,
                    tile,
                )
                GlanceTile(
                    stringResource(R.string.overview_peak),
                    peak?.let { format.format(it.second) },
                    Icons.AutoMirrored.Outlined.TrendingUp,
                    MaterialTheme.colorScheme.tertiary,
                    tile,
                    detail = peak?.let { timeFormatter.format(it.first) },
                )
                GlanceTile(stringResource(R.string.overview_devices), devices?.let(format::format), Icons.Outlined.Devices, MaterialTheme.colorScheme.secondary, tile)
            }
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

@Composable
private fun GlanceTile(
    label: String,
    value: String?,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    detail: String? = null,
    progress: Double? = null,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
        modifier = modifier.semantics(mergeDescendants = true) {},
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                }
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            AnimatedContent(targetState = value ?: "–", transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, label = "glance") {
                Text(it, style = MaterialTheme.typography.titleLargeEmphasized, maxLines = 1)
            }
            if (progress != null) {
                val animated by animateFloatAsState(progress.toFloat(), MaterialTheme.motionScheme.slowEffectsSpec(), label = "progress")
                Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(accent.copy(alpha = 0.16f))) {
                    Box(Modifier.fillMaxWidth(animated.coerceIn(0f, 1f)).height(6.dp).clip(CircleShape).background(accent))
                }
            }
            if (detail != null) {
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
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
private fun DomainsCard(overview: Overview, actions: OverviewActions, count: (Long) -> String, onDomain: (String) -> Unit) {
    var blockedOnly by rememberSaveable { mutableStateOf(false) }
    val breakdown = if (blockedOnly) Breakdown.BlockedDomains else Breakdown.Domains
    val color = if (blockedOnly) AppTheme.status.blocked.color else MaterialTheme.colorScheme.primary
    SectionCard(stringResource(R.string.overview_top_domains), overview[breakdown], actions, icon = Icons.Outlined.Language, header = {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            SegmentedButton(selected = !blockedOnly, onClick = { blockedOnly = false }, shape = SegmentedButtonDefaults.itemShape(0, 2), icon = {}) {
                Text(stringResource(R.string.overview_all_queries))
            }
            SegmentedButton(selected = blockedOnly, onClick = { blockedOnly = true }, shape = SegmentedButtonDefaults.itemShape(1, 2), icon = {}) {
                Text(stringResource(R.string.status_blocked))
            }
        }
    }) { rows ->
        BarList(rows.map { BarItem(it.key, it.key, it.queries, mono = true, favicon = true) }, color, count) { onDomain(it.key) }
    }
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
    icon: ImageVector? = null,
    header: (@Composable () -> Unit)? = null,
    content: @Composable (T) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (icon != null) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.size(36.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(20.dp))
                        }
                    }
                }
                Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            }
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                    BarList(domains.value.map { BarItem(it.key, it.key, it.queries, mono = true, favicon = true) }, AppTheme.status.blocked.color, count) { onDomain(it.key) }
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
