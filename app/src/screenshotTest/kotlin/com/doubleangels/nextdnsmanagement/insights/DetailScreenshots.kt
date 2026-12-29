package com.doubleangels.nextdnsmanagement.insights

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.doubleangels.nextdnsmanagement.core.analytics.Section
import com.doubleangels.nextdnsmanagement.core.api.AnalyticsRow
import com.doubleangels.nextdnsmanagement.core.api.ListKind
import com.doubleangels.nextdnsmanagement.core.api.LogDevice
import com.doubleangels.nextdnsmanagement.core.api.LogEntry
import com.doubleangels.nextdnsmanagement.core.api.LogReason
import com.doubleangels.nextdnsmanagement.core.api.Tracker
import com.doubleangels.nextdnsmanagement.core.api.TrackerCompany
import com.doubleangels.nextdnsmanagement.core.insights.Insight
import com.doubleangels.nextdnsmanagement.design.AppTheme
import com.doubleangels.nextdnsmanagement.design.color.ContrastLevel
import java.time.Instant

private object NoActions : DomainDetailActions

private val now = Instant.parse("2026-12-16T12:20:00Z")
private val phone = LogDevice("8F2C1", "Pixel 9", "Google Pixel 9")
private val tv = LogDevice("A1B2C", "Living room TV", null)
private val laptop = LogDevice("C3D4E", "MacBook Air", "MacBook Air")
private val list = LogReason("blocklist:nextdns-recommended", "NextDNS Ads & Trackers Blocklist")
private val native = LogReason("native:apple", "Native Tracking (Apple)")

private fun entry(minutesAgo: Long, domain: String, status: String, device: LogDevice, reasons: List<LogReason> = emptyList(), protocol: String = "DNS-over-HTTPS") =
    LogEntry(now.minusSeconds(minutesAgo * 60), domain, "app-measurement.com", "google_analytics", protocol != "DNS", protocol, "192.0.2.10", status, reasons, device)

private val entries = buildList {
    val sample = listOf(
        "app-measurement.com", "app-measurement.com", "region1.app-measurement.com", "app-measurement.com",
        "ssl.app-measurement.com", "app-measurement.com", "region1.app-measurement.com",
    )
    for (i in 0 until 140) {
        val device = when (i % 5) { 0, 1, 2 -> phone; 3 -> laptop; else -> tv }
        val blocked = i % 6 != 5
        val minutes = (i * 9L + (i % 7) * 13L) % (24 * 60)
        add(entry(minutes, sample[i % sample.size], if (blocked) "blocked" else "default", device, if (blocked) listOf(if (i % 4 == 0) native else list) else emptyList(), if (device == tv) "DNS" else "DNS-over-HTTPS"))
    }
}.sortedByDescending { it.timestamp }

private val tracker = Tracker(
    id = "google_analytics",
    name = "Google Analytics",
    category = "Analytics",
    website = "https://marketingplatform.google.com",
    company = TrackerCompany("Google", "Advertising and analytics", "https://policies.google.com/privacy"),
)

private val domainState = DomainDetailState(
    insight = Section.Ready(Insight.of(entries, now, 1000, exclude = "app-measurement.com")),
    recent = entries.take(5),
    listings = Section.Ready(listOf(Listing(ListKind.Denylist, "app-measurement.com", true))),
    tracker = Section.Ready(tracker),
)

@Composable
private fun Themed(dark: Boolean = false, content: @Composable () -> Unit) =
    AppTheme(darkTheme = dark, dynamicColor = false, contrast = ContrastLevel.Standard, reducedMotion = false) {
        Surface { content() }
    }

/** A domain's details: its week, its devices and rules, and the actions. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=2000dp")
@Composable
fun DomainDetailPhone() = Themed { DomainDetailScreen("app-measurement.com", domainState, NoActions, now = now) }

@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp")
@Composable
fun DomainDetailDark() = Themed(dark = true) { DomainDetailScreen("region1.app-measurement.com", domainState.copy(listings = Section.Ready(emptyList())), NoActions, now = now) }

private val deviceState = DeviceDetailState(
    status = Section.Ready(listOf(AnalyticsRow("default", null, 18_204), AnalyticsRow("blocked", null, 3_911), AnalyticsRow("allowed", null, 120))),
    domains = Section.Ready(
        listOf("connectivitycheck.gstatic.com" to 2_410L, "i.instagram.com" to 1_802L, "api.github.com" to 1_330L, "www.google.com" to 980L, "wikipedia.org" to 406L)
            .map { (d, n) -> AnalyticsRow(d, null, n) },
    ),
    blocked = Section.Ready(
        listOf("app-measurement.com" to 1_204L, "doubleclick.net" to 832L, "graph.facebook.com" to 318L).map { (d, n) -> AnalyticsRow(d, null, n) },
    ),
    protocols = Section.Ready(listOf(AnalyticsRow("DNS-over-HTTPS", null, 21_880), AnalyticsRow("DNS-over-TLS", null, 355))),
    insight = Section.Ready(Insight.of(entries.filter { it.device == phone }, now, 1000)),
    recent = entries.filter { it.device == phone }.take(4),
    model = "Google Pixel 9",
)

/** A device's details: its week, top and blocked domains and its last day. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=1900dp")
@Composable
fun DeviceDetailPhone() = Themed { DeviceDetailScreen("8F2C1", "Pixel 9", deviceState, onRetry = {}, onMessageShown = {}, now = now) }

/** Loading, on a tablet. */
@PreviewTest
@Preview(device = "spec:width=1280dp,height=800dp")
@Composable
fun DeviceDetailLoadingTablet() = Themed { DeviceDetailScreen("8F2C1", "Living room TV", DeviceDetailState(), onRetry = {}, onMessageShown = {}, now = now) }
