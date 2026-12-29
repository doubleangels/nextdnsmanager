@file:OptIn(ExperimentalMaterial3AdaptiveApi::class)

package com.doubleangels.nextdnsmanagement.logs

import androidx.compose.material3.Surface
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.layout.ThreePaneScaffoldDestinationItem
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.doubleangels.nextdnsmanagement.core.analytics.Section
import com.doubleangels.nextdnsmanagement.core.api.AnalyticsRow
import com.doubleangels.nextdnsmanagement.core.api.LogDevice
import com.doubleangels.nextdnsmanagement.core.api.LogEntry
import com.doubleangels.nextdnsmanagement.core.api.LogReason
import com.doubleangels.nextdnsmanagement.core.api.Tracker
import com.doubleangels.nextdnsmanagement.core.api.TrackerCompany
import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.core.logs.LiveState
import com.doubleangels.nextdnsmanagement.core.logs.LogFeedState
import com.doubleangels.nextdnsmanagement.core.logs.LogFilter
import com.doubleangels.nextdnsmanagement.core.logs.LogItem
import com.doubleangels.nextdnsmanagement.core.logs.StatusFilter
import com.doubleangels.nextdnsmanagement.design.AppTheme
import com.doubleangels.nextdnsmanagement.design.color.ContrastLevel
import java.time.Instant

private object NoActions : LogsActions

private val now = Instant.parse("2026-12-16T12:00:00Z")
private val phone = LogDevice("8F2C1", "Pixel 9", "Google Pixel 9")
private val tv = LogDevice("A1B2C", "Living room TV", null)

private fun entry(
    secondsAgo: Long,
    domain: String,
    status: String = "default",
    reasons: List<LogReason> = emptyList(),
    device: LogDevice? = phone,
    tracker: String? = null,
    root: String? = domain.split('.').takeLast(2).joinToString("."),
) = LogEntry(
    timestamp = now.minusSeconds(secondsAgo),
    domain = domain,
    root = root,
    tracker = tracker,
    encrypted = true,
    protocol = "DNS-over-HTTPS",
    clientIp = "192.0.2.10",
    status = status,
    reasons = reasons,
    device = device,
)

private val blocklist = LogReason("blocklist:nextdns-recommended", "NextDNS Ads & Trackers Blocklist")

private val items = listOf(
    entry(4, "app-measurement.com", "blocked", listOf(blocklist), tracker = "google_analytics"),
    entry(9, "connectivitycheck.gstatic.com"),
    entry(31, "i.instagram.com", device = tv),
    entry(75, "doubleclick.net", "blocked", listOf(blocklist), tracker = "doubleclick"),
    entry(140, "api.github.com"),
    entry(600, "allowed.example.com", "allowed", listOf(LogReason("allowlist", "Allowlist"))),
    entry(3_700, "wikipedia.org", device = null),
    entry(7_400, "updates.example.net", "error"),
    entry(108_000, "rewritten.example.org", reasons = listOf(LogReason("rewrite", "Rewrite"))),
).mapIndexed { i, e -> LogItem(i.toLong(), e) }

private val devices = listOf(AnalyticsRow("8F2C1", "Pixel 9", 18_300), AnalyticsRow("A1B2C", "Living room TV", 9_200))

private val loaded = LogsUiState(
    feed = LogFeedState(items = items, loading = false),
    devices = devices,
)

@Composable
private fun Themed(dark: Boolean = false, content: @Composable () -> Unit) =
    AppTheme(darkTheme = dark, dynamicColor = false, contrast = ContrastLevel.Standard, reducedMotion = false) {
        Surface { content() }
    }

/** A phone shows the list alone, with relative times. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp")
@Composable
fun LogsPhone() = Themed { LogsScreen(loaded, NoActions, clock = { now }) }

/** Live mode with filters set. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp")
@Composable
fun LogsPhoneLiveFilteredDark() = Themed(dark = true) {
    val state = loaded.copy(
        feed = loaded.feed.copy(
            filter = LogFilter(status = StatusFilter.Blocked, device = "8F2C1"),
            items = items.filter { it.entry.status == "blocked" },
            live = LiveState.Connected,
        ),
    )
    LogsScreen(state, NoActions, clock = { now })
}

/** Wide windows show the list beside the selected entry, with its tracker. */
@PreviewTest
@Preview(device = "spec:width=1280dp,height=800dp")
@Composable
fun LogsTabletDetail() = Themed {
    val state = loaded.copy(
        trackers = mapOf(
            "google_analytics" to Section.Ready(
                Tracker(
                    id = "google_analytics",
                    name = "Google Analytics",
                    category = "Analytics",
                    website = "https://marketingplatform.google.com",
                    company = TrackerCompany("Google", "Advertising and analytics", "https://policies.google.com/privacy"),
                ),
            ),
        ),
    )
    val navigator = rememberListDetailPaneScaffoldNavigator(
        initialDestinationHistory = listOf(ThreePaneScaffoldDestinationItem(ListDetailPaneScaffoldRole.Detail, 0L)),
    )
    LogsScreen(state, NoActions, navigator = navigator, clock = { now })
}

/** No entries for the filter. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp")
@Composable
fun LogsEmpty() = Themed {
    val state = LogsUiState(feed = LogFeedState(filter = LogFilter(search = "nothing"), loading = false, endReached = true), search = "nothing")
    LogsScreen(state, NoActions, clock = { now })
}

/** The first page failed, and live mode gave up. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp")
@Composable
fun LogsFailed() = Themed {
    val state = LogsUiState(feed = LogFeedState(loading = false, error = AppError.Offline, live = LiveState.Stopped(AppError.Offline)))
    LogsScreen(state, NoActions, clock = { now })
}

/** 200% font (M21). */
@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp", fontScale = 2f)
@Composable
fun LogsPhoneLargeFont() = Themed { LogsScreen(loaded, NoActions, clock = { now }) }

/** Right to left (M21). */
@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp", locale = "ar")
@Composable
fun LogsPhoneRtl() = Themed { LogsScreen(loaded, NoActions, clock = { now }) }

/** Logs with sample data, for the store screenshots in the shell (M24). */
@Composable
internal fun StoreLogs(modifier: Modifier) = LogsScreen(loaded, NoActions, modifier = modifier, clock = { now })
