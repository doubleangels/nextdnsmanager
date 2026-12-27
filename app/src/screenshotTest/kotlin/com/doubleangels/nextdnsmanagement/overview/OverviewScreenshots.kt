package com.doubleangels.nextdnsmanagement.overview

import com.doubleangels.nextdnsmanagement.core.setup.HostnameMatch
import com.doubleangels.nextdnsmanagement.core.setup.PrivateDnsStatus
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.doubleangels.nextdnsmanagement.core.analytics.Breakdown
import com.doubleangels.nextdnsmanagement.core.analytics.CustomRange
import com.doubleangels.nextdnsmanagement.core.analytics.Overview
import com.doubleangels.nextdnsmanagement.core.analytics.OverviewFilter
import com.doubleangels.nextdnsmanagement.core.analytics.Section
import com.doubleangels.nextdnsmanagement.core.api.AnalyticsRow
import com.doubleangels.nextdnsmanagement.core.api.AnalyticsSeries
import com.doubleangels.nextdnsmanagement.core.api.IpGeo
import com.doubleangels.nextdnsmanagement.core.api.IpNetwork
import com.doubleangels.nextdnsmanagement.core.api.SeriesRow
import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.design.AppTheme
import com.doubleangels.nextdnsmanagement.design.color.ContrastLevel
import java.time.Instant
import kotlin.math.sin

private object NoActions : OverviewActions

private fun row(key: String, queries: Long, label: String? = null) = AnalyticsRow(key, label, queries)

private val start = Instant.parse("2026-12-09T00:00:00Z")

private val series = AnalyticsSeries(
    rows = listOf(
        SeriesRow("default", null, List(28) { (900 + 600 * sin(it / 2.0)).toLong() }),
        SeriesRow("blocked", null, List(28) { (180 + 120 * sin(it / 2.0 + 1)).toLong() }),
        SeriesRow("allowed", null, List(28) { 12L }),
    ),
    times = List(28) { start.plusSeconds(21_600L * it) },
    intervalSeconds = 21_600,
)

private fun ip(address: String, queries: Long, vpn: Boolean = false, cellular: Boolean = false) = AnalyticsRow(
    key = address,
    label = null,
    queries = queries,
    network = IpNetwork(cellular = cellular, vpn = vpn, isp = "Example Fibre", asn = 64496),
    geo = IpGeo("NL", "Netherlands", "Amsterdam", null, null),
)

private val loaded = Overview(
    breakdowns = mapOf(
        Breakdown.Status to Section.Ready(listOf(row("default", 25_210), row("blocked", 5_904), row("allowed", 336))),
        Breakdown.Domains to Section.Ready(
            listOf(row("connectivitycheck.gstatic.com", 4_210), row("i.instagram.com", 2_380), row("api.github.com", 1_120), row("wikipedia.org", 640)),
        ),
        Breakdown.BlockedDomains to Section.Ready(listOf(row("app-measurement.com", 1_830), row("doubleclick.net", 990))),
        Breakdown.Reasons to Section.Ready(
            listOf(
                row("blocklist:nextdns-recommended", 4_120, "NextDNS Ads & Trackers Blocklist"),
                row("native:samsung", 1_400, "Native Tracking Protection (Samsung)"),
                row("denylist", 384, "Denylist"),
            ),
        ),
        Breakdown.Devices to Section.Ready(
            listOf(row("8F2C1", 18_300, "Pixel 9"), row("A1B2C", 9_200, "Living room TV"), row("__UNIDENTIFIED__", 3_950)),
        ),
        Breakdown.ClientIps to Section.Ready(listOf(ip("192.0.2.10", 21_000), ip("2001:db8::7", 7_400, vpn = true), ip("198.51.100.4", 3_050, cellular = true))),
        Breakdown.Protocols to Section.Ready(listOf(row("DNS-over-HTTPS", 24_800), row("DNS-over-TLS", 6_400), row("UDP", 250))),
        Breakdown.Encryption to Section.Ready(listOf(row("true", 31_200), row("false", 250))),
        Breakdown.Dnssec to Section.Ready(listOf(row("true", 2_900), row("false", 28_550))),
        Breakdown.IpVersions to Section.Ready(listOf(row("4", 19_900), row("6", 11_550))),
        Breakdown.QueryTypes to Section.Ready(listOf(row("1", 17_000, "A"), row("28", 9_800, "AAAA"), row("65", 4_650, "HTTPS"))),
        Breakdown.Countries to Section.Ready(
            listOf(
                row("US", 14_800, "United States"), row("NL", 9_900, "Netherlands"), row("IE", 3_100, "Ireland"), row("DE", 1_400, "Germany"),
                row("GB", 900, "United Kingdom"), row("FR", 420, "France"), row("JP", 260, "Japan"), row("SG", 180, "Singapore"),
                row("BR", 90, "Brazil"), row("CA", 60, "Canada"), row("AU", 25, "Australia"),
            ),
        ),
        Breakdown.Companies to Section.Ready(listOf(row("others", 17_000), row("google", 8_400), row("apple", 3_900), row("meta", 2_150))),
    ),
    series = Section.Ready(series),
    previous = Section.Ready(listOf(row("default", 23_900), row("blocked", 6_620), row("allowed", 300))),
)

@Composable
private fun Themed(dark: Boolean = false, content: @Composable () -> Unit) =
    AppTheme(darkTheme = dark, dynamicColor = false, contrast = ContrastLevel.Standard, reducedMotion = false) {
        Surface { content() }
    }

/** Tall enough to show every section in one column. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=4600dp")
@Composable
fun OverviewPhone() = Themed { OverviewScreen(OverviewUiState(overview = loaded), NoActions, protection = protected) }

/** Wide windows lay the sections out in columns, with filters for a device and a custom range. */
@PreviewTest
@Preview(device = "spec:width=1280dp,height=1400dp")
@Composable
fun OverviewTabletFilteredDark() = Themed(dark = true) {
    val filter = OverviewFilter(
        range = CustomRange(Instant.parse("2026-11-01T00:00:00Z"), Instant.parse("2026-11-15T00:00:00Z")),
        device = "8F2C1",
        root = true,
    )
    OverviewScreen(OverviewUiState(filter = filter, overview = loaded), NoActions, protection = failing, topBlocked = true)
}

/** Sections load and fail on their own. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=1400dp")
@Composable
fun OverviewLoadingAndFailed() = Themed {
    val partial = Overview(
        breakdowns = mapOf(
            Breakdown.Status to Section.Ready(listOf(row("default", 120), row("blocked", 30))),
            Breakdown.Domains to Section.Failed(AppError.Offline),
            Breakdown.Reasons to Section.Ready(emptyList()),
        ),
        series = Section.Failed(AppError.Server(503)),
    )
    OverviewScreen(OverviewUiState(overview = partial), NoActions)
}

/** Everything failed: one banner with one Retry, and quiet sections. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=1400dp")
@Composable
fun OverviewAllFailed() = Themed(dark = true) {
    val failed = Overview(
        breakdowns = Breakdown.entries.associateWith { Section.Failed(AppError.Offline) },
        series = Section.Failed(AppError.Offline),
    )
    OverviewScreen(OverviewUiState(overview = failed), NoActions, protection = protected)
}

/** 200% font (M21): nothing clips or overlaps. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=3600dp", fontScale = 2f)
@Composable
fun OverviewPhoneLargeFont() = Themed { OverviewScreen(OverviewUiState(overview = loaded), NoActions, protection = unprotected) }

/** Right to left (M21). */
@PreviewTest
@Preview(device = "spec:width=411dp,height=2400dp", locale = "ar")
@Composable
fun OverviewPhoneRtl() = Themed { OverviewScreen(OverviewUiState(overview = loaded), NoActions, protection = protected) }

/** The Overview with sample data, for the store screenshots in the shell (M24). */
@Composable
internal fun StoreOverview(modifier: Modifier) = OverviewScreen(OverviewUiState(overview = loaded), NoActions, modifier, protection = protected)

private val protected = Protection(PrivateDnsStatus.Hostname("abc123.dns.nextdns.io", working = true, match = HostnameMatch.ThisProfile), "Family")
private val failing = Protection(PrivateDnsStatus.Hostname("abc123.dns.nextdns.io", working = false, match = HostnameMatch.ThisProfile), "Family")
private val unprotected = Protection(PrivateDnsStatus.Off, "Family")
