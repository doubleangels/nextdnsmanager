package com.doubleangels.nextdnsmanagement.core

import com.doubleangels.nextdnsmanagement.core.alerts.Change
import com.doubleangels.nextdnsmanagement.core.alerts.StatusTotals
import com.doubleangels.nextdnsmanagement.core.alerts.SummaryFrequency
import com.doubleangels.nextdnsmanagement.core.alerts.TemporaryAllow
import com.doubleangels.nextdnsmanagement.core.alerts.Watch
import com.doubleangels.nextdnsmanagement.core.analytics.Breakdown
import com.doubleangels.nextdnsmanagement.core.analytics.CustomRange
import com.doubleangels.nextdnsmanagement.core.analytics.Overview
import com.doubleangels.nextdnsmanagement.core.analytics.OverviewCache
import com.doubleangels.nextdnsmanagement.core.analytics.PresetRange
import com.doubleangels.nextdnsmanagement.core.analytics.Section
import com.doubleangels.nextdnsmanagement.core.api.AnalyticsRow
import com.doubleangels.nextdnsmanagement.core.api.AnalyticsSeries
import com.doubleangels.nextdnsmanagement.core.api.IpGeo
import com.doubleangels.nextdnsmanagement.core.api.IpNetwork
import com.doubleangels.nextdnsmanagement.core.api.ListEntry
import com.doubleangels.nextdnsmanagement.core.api.LogDevice
import com.doubleangels.nextdnsmanagement.core.api.LogEntry
import com.doubleangels.nextdnsmanagement.core.api.SeriesRow
import com.doubleangels.nextdnsmanagement.core.lists.ListText
import com.doubleangels.nextdnsmanagement.core.logs.LogFilter
import com.doubleangels.nextdnsmanagement.core.logs.SavedFilter
import com.doubleangels.nextdnsmanagement.core.logs.SavedFilters
import com.doubleangels.nextdnsmanagement.core.logs.StatusFilter
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

class AlertsAndListsTest {
    private val now = Instant.parse("2026-12-26T12:00:00Z")

    @Test
    fun summaryIsDueOncePerPeriod() {
        assertFalse(SummaryFrequency.Off.due(null, now))
        assertTrue(SummaryFrequency.Daily.due(null, now))
        assertFalse(SummaryFrequency.Daily.due(now.minus(Duration.ofHours(23)), now))
        assertTrue(SummaryFrequency.Daily.due(now.minus(Duration.ofHours(24)), now))
        assertFalse(SummaryFrequency.Weekly.due(now.minus(Duration.ofDays(6)), now))
        assertEquals("-7d", SummaryFrequency.Weekly.apiFrom)
        assertEquals(SummaryFrequency.Weekly, SummaryFrequency.fromName("Weekly"))
        assertEquals(SummaryFrequency.Off, SummaryFrequency.fromName("Hourly"))
        assertEquals(SummaryFrequency.Off, SummaryFrequency.fromName(null))
    }

    @Test
    fun totalsTreatAMissingStatusAsZero() {
        val totals = StatusTotals.of(listOf(AnalyticsRow("default", null, 80), AnalyticsRow("blocked", null, 20)))
        assertEquals(100L, totals.total)
        assertEquals(0L, totals.allowed)
        assertEquals(80L, totals.resolved)
        assertEquals(0.2, totals.blockedShare!!, 1e-9)
        assertNull(StatusTotals.of(emptyList()).blockedShare)
    }

    @Test
    fun changeComparesWithThePreviousPeriod() {
        assertEquals(0.5, Change(150, 100).ratio!!, 1e-9)
        assertEquals(-0.25, Change(75, 100).ratio!!, 1e-9)
        assertNull(Change(10, 0).ratio)
    }

    @Test
    fun previousRangeHasTheSameLength() {
        assertEquals("-14d" to "-7d", PresetRange.Week.previous)
        assertEquals("-48h" to "-24h", PresetRange.Day.previous)
        assertEquals(null, PresetRange.All.previous)
        val custom = CustomRange(Instant.parse("2026-12-10T00:00:00Z"), Instant.parse("2026-12-13T00:00:00Z"))
        assertEquals("2026-12-07T00:00:00Z" to "2026-12-10T00:00:00Z", custom.previous)
    }

    @Test
    fun temporaryAllowRoundTripsAndExpires() {
        val account = AccountId.parse("account-a").valueOrNull()!!
        val profile = ProfileId.parse("abc123").valueOrNull()!!
        val allow = TemporaryAllow(account, profile, "example.com", now)
        assertEquals(allow, TemporaryAllow.parse(allow.encode()))
        assertTrue(allow.expired(now))
        assertFalse(allow.expired(now.minusSeconds(1)))
        for (bad in listOf("", "a|b|c", "account-a|abc123|example.com|soon", "account-a|abc123| |1", "!!|abc123|x.com|1", "account-a|!!|x.com|1")) {
            assertNull(bad, TemporaryAllow.parse(bad))
        }
    }

    @Test
    fun watchMatchesSubdomainsAndCountsHits() {
        assertTrue(Watch.matches("example.com", "example.com"))
        assertTrue(Watch.matches("a.b.Example.com.", "example.com"))
        assertFalse(Watch.matches("notexample.com", "example.com"))
        fun entry(domain: String, minutes: Long, device: LogDevice?) =
            LogEntry(now.minus(Duration.ofMinutes(minutes)), domain, null, null, true, null, null, "default", emptyList(), device)
        val tablet = LogDevice("t1", "Tablet", null)
        val entries = listOf(
            entry("game.example", 1, tablet),
            entry("cdn.game.example", 2, LogDevice("p1", null, null)),
            entry("game.example", 90, tablet),
            entry("other.example", 1, tablet),
        )
        val hits = Watch.hits(entries, listOf("game.example", "quiet.example"), since = now.minus(Duration.ofMinutes(30)))
        assertEquals(1, hits.size)
        assertEquals(2, hits[0].count)
        assertEquals(listOf("Tablet", "p1"), hits[0].devices)
        assertEquals(now.minus(Duration.ofMinutes(1)), hits[0].last)
    }

    @Test
    fun listTextReadsPastesAndHostsFiles() {
        val parsed = ListText.parse(
            """
            # a comment
            ! another comment
            0.0.0.0 ads.example.com
            https://www.tracker.example/path, *.cdn.example
            ads.example.com
            not a domain!
            """.trimIndent(),
        )
        assertEquals(listOf("ads.example.com", "www.tracker.example", "cdn.example"), parsed.domains.map { it.ascii })
        assertTrue(parsed.rejected.isNotEmpty())
        val exported = listOf(ListEntry("a.example", true), ListEntry("b.example", false))
        assertEquals("a.example\nb.example # off\n", ListText.export(exported))
        assertEquals("An export reads back as it was", exported, ListText.parse(ListText.export(exported)).entries)
    }

    @Test
    fun savedFiltersRoundTripAndReplaceByName() {
        val kids = SavedFilter("Kids", LogFilter(search = "game", status = StatusFilter.Blocked, device = "t1", raw = true))
        val all = SavedFilter("All", LogFilter())
        val text = SavedFilters.encode(listOf(kids, all))
        assertEquals(listOf(kids, all), SavedFilters.decode(text))
        assertEquals(emptyList<SavedFilter>(), SavedFilters.decode(null))
        assertEquals(emptyList<SavedFilter>(), SavedFilters.decode("{not json"))
        assertEquals(listOf(all), SavedFilters.decode("""[{"name":" "},{"nope":1},{"name":"All","status":"Odd"}]"""))
        val replaced = SavedFilters.upsert(listOf(kids, all), SavedFilter("kids", LogFilter(search = "x")))
        assertEquals(listOf("All", "kids"), replaced.map { it.name })
        val many = (1..20).fold(emptyList<SavedFilter>()) { acc, i -> SavedFilters.upsert(acc, SavedFilter("f$i", LogFilter())) }
        assertEquals(SavedFilters.MAX, many.size)
    }

    @Test
    fun overviewCacheKeepsLoadedSections() {
        val rows = listOf(
            AnalyticsRow("192.0.2.1", null, 5, network = IpNetwork(cellular = true, vpn = false, isp = "Example", asn = 64496), geo = IpGeo("NL", "Netherlands", "Amsterdam", 1.0, 2.0)),
            AnalyticsRow("US", "United States", 9, domains = listOf("a.example")),
            AnalyticsRow("x.example", null, 3, root = "example", tracker = "t"),
        )
        val series = AnalyticsSeries(listOf(SeriesRow("blocked", null, listOf(1, 2))), listOf(now, now.plusSeconds(3600)), 3600)
        val overview = Overview(
            breakdowns = mapOf(Breakdown.ClientIps to Section.Ready(rows), Breakdown.Devices to Section.Loading),
            series = Section.Ready(series),
            previous = Section.Ready(listOf(AnalyticsRow("default", null, 4))),
        )
        val cached = OverviewCache.decode(OverviewCache.encode(overview, now))!!
        assertEquals(now, cached.savedAt)
        assertEquals(series, cached.overview.series.valueOrNull)
        assertEquals(mapOf("default" to 4L), cached.overview.previousTotals)
        val back = cached.overview[Breakdown.ClientIps].valueOrNull!!
        assertEquals(rows[0].copy(geo = IpGeo("NL", "Netherlands", "Amsterdam", null, null)), back[0])
        assertEquals(rows.drop(1), back.drop(1))
        assertEquals(Section.Loading, cached.overview[Breakdown.Devices])
        val empty = OverviewCache.decode(OverviewCache.encode(Overview.Loading, now))!!
        assertEquals(Section.Loading, empty.overview.series)
        for (bad in listOf(null, "", "nope", """{"v":2}""", """{"v":1}""")) assertNull(bad, OverviewCache.decode(bad))
    }

    @Test
    fun serviceDomainsCoverTheirSites() {
        assertEquals("steampowered.com", com.doubleangels.nextdnsmanagement.core.model.CatalogNames.serviceDomain("steam"))
        assertEquals("tiktok.com", com.doubleangels.nextdnsmanagement.core.model.CatalogNames.serviceDomain("tiktok"))
        assertEquals("primevideo.com", com.doubleangels.nextdnsmanagement.core.model.CatalogNames.serviceDomain("primevideo"))
    }
}
