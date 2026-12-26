package com.doubleangels.nextdnsmanagement.core

import com.doubleangels.nextdnsmanagement.core.analytics.Breakdown
import com.doubleangels.nextdnsmanagement.core.analytics.CustomRange
import com.doubleangels.nextdnsmanagement.core.analytics.Overview
import com.doubleangels.nextdnsmanagement.core.analytics.OverviewFilter
import com.doubleangels.nextdnsmanagement.core.analytics.OverviewLoader
import com.doubleangels.nextdnsmanagement.core.analytics.PresetRange
import com.doubleangels.nextdnsmanagement.core.analytics.Section
import com.doubleangels.nextdnsmanagement.core.api.NextDnsApi
import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.core.model.ApiKey
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.net.ApiClient
import com.doubleangels.nextdnsmanagement.core.net.ApiHosts
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger

class OverviewLoaderTest {

    private lateinit var server: MockWebServer
    private lateinit var loader: OverviewLoader
    private val requests: MutableList<String> = Collections.synchronizedList(mutableListOf())
    private val inFlight = AtomicInteger()
    private val maxInFlight = AtomicInteger()
    private var failing: String? = null

    private val key = ApiKey.parse("0123456789abcdef0123456789abcdef").valueOrNull()!!
    private val p = ProfileId.parse("abc123").valueOrNull()!!

    private fun fixture(name: String): String =
        checkNotNull(javaClass.getResource("/fixtures/$name.json")) { "missing fixture $name" }.readText()

    @Before
    fun setUp() {
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val now = inFlight.incrementAndGet()
                maxInFlight.accumulateAndGet(now) { a, b -> maxOf(a, b) }
                try {
                    // Long enough for requests to overlap, so the limit is actually exercised.
                    Thread.sleep(20)
                    val path = request.url.encodedPath.substringAfter("/analytics/")
                    val query = request.url.encodedQuery.orEmpty()
                    requests += "$path?$query"
                    if (failing != null && path == failing) return MockResponse.Builder().code(500).build()
                    val type = request.url.queryParameter("type")
                    val name = when {
                        path == "status;series" -> "analytics_status_series"
                        path == "domains" && request.url.queryParameter("status") == "blocked" -> "analytics_domains_blocked"
                        type != null -> "analytics_${path}_$type"
                        else -> "analytics_$path"
                    }
                    return MockResponse.Builder().code(200).body(fixture(name)).build()
                } finally {
                    inFlight.decrementAndGet()
                }
            }
        }
        server.start()
        val client = ApiClient(
            baseUrl = server.url("/"),
            hosts = ApiHosts(setOf(server.hostName), requireHttps = false),
            sleep = {},
        )
        loader = OverviewLoader(NextDnsApi(client, key))
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun requestFor(path: String, vararg contains: String): String? =
        requests.firstOrNull { r -> r.startsWith("$path?") && contains.all { it in r } }

    @Test
    fun loadsEverySectionWithAtMostFourRequestsAtATime() = runBlocking {
        val emissions = loader.load(p, OverviewFilter()).toList()
        val overview = emissions.last()
        assertEquals(Overview.Loading, emissions.first())
        assertTrue(overview.settled)
        // Every breakdown, the series and the previous period's totals.
        assertEquals(Breakdown.entries.size + 3, emissions.size)
        assertEquals(Breakdown.entries.size + 2, requests.size)
        assertTrue(requestFor("status", "from=-14d", "to=-7d") != null)
        assertEquals(mapOf("default" to 6L, "blocked" to 3L), overview.previousTotals)
        assertTrue("at most four requests at once, saw ${maxInFlight.get()}", maxInFlight.get() <= 4)
        assertTrue("requests ran in parallel", maxInFlight.get() > 1)
        Breakdown.entries.forEach { assertTrue("$it loaded", overview[it] is Section.Ready) }
        assertEquals(mapOf("default" to 6L, "blocked" to 3L), overview.totals)
        assertEquals(6, (overview.series as Section.Ready).value.times.size)
        assertEquals("example.org", overview[Breakdown.Domains].valueOrNull!!.first().key)
        assertEquals("192.0.2.10", overview[Breakdown.ClientIps].valueOrNull!!.first().key)
        assertTrue(overview[Breakdown.ClientIps].valueOrNull!!.first().network!!.vpn)
    }

    @Test
    fun theFilterReachesTheRightRequests() = runBlocking {
        loader.load(p, OverviewFilter(range = PresetRange.Day, device = "ABC123", root = true)).last()
        assertTrue(requestFor("status;series", "from=-24h", "interval=3600", "device=ABC123")!!.isNotEmpty())
        val domains = requests.filter { it.startsWith("domains?") }
        assertEquals(2, domains.size)
        domains.forEach { assertTrue(it, "root=true" in it && "device=ABC123" in it && "limit=10" in it) }
        assertTrue(domains.any { "status=blocked" in it })
        // Root only applies to domains. The API answers 400 to unknown parameters.
        assertFalse(requestFor("reasons")!!.contains("root"))
        assertTrue(requestFor("reasons")!!.contains("device=ABC123"))
        // The device list feeds the filter, so the filter never narrows it.
        assertFalse(requestFor("devices")!!.contains("device="))
        assertTrue(requestFor("destinations", "type=countries")!!.isNotEmpty())
        assertTrue(requestFor("destinations", "type=gafam")!!.isNotEmpty())
    }

    @Test
    fun aFailedSectionDoesNotStopTheOthers() = runBlocking {
        failing = "reasons"
        val overview = loader.load(p, OverviewFilter()).last()
        assertEquals(Section.Failed(AppError.Server(500)), overview[Breakdown.Reasons])
        assertTrue(overview[Breakdown.Devices] is Section.Ready)
        assertTrue(overview.settled)
    }

    @Test
    fun aRefreshStartsFromThePreviousValues() = runBlocking {
        val first = loader.load(p, OverviewFilter()).last()
        val again = loader.load(p, OverviewFilter(), previous = first).toList()
        assertEquals(first, again.first())
        assertTrue(again.all { it.settled })
    }

    @Test
    fun reasonDrillDownAsksForBlockedDomainsOfThatReason() = runBlocking {
        val result = loader.reasonDomains(p, OverviewFilter(range = PresetRange.Month), "blocklist:nextdns-recommended")
        assertTrue(result is Section.Ready)
        val request = requestFor("domains")!!
        assertTrue(request, "status=blocked" in request && "reason=blocklist%3Anextdns-recommended" in request && "from=-30d" in request)
        failing = "domains"
        assertEquals(Section.Failed(AppError.Server(500)), loader.reasonDomains(p, OverviewFilter(), "denylist"))
    }

    @Test
    fun customRangesPickABucketSizeThatKeepsTheChartReadable() {
        val start = Instant.parse("2026-12-01T00:00:00Z")
        assertEquals(3_600, CustomRange(start, start.plusSeconds(3_600 * 24)).intervalSeconds)
        assertEquals(10_800, CustomRange(start, start.plusSeconds(86_400 * 3)).intervalSeconds)
        assertEquals(86_400, CustomRange(start, start.plusSeconds(86_400 * 31)).intervalSeconds)
        assertEquals(2_592_000, CustomRange(start, start.plusSeconds(86_400 * 3_650L)).intervalSeconds)
        val range = CustomRange(start, start.plusSeconds(60))
        assertEquals("2026-12-01T00:00:00Z", range.from)
        assertEquals("2026-12-01T00:01:00Z", range.to)
        assertNull(PresetRange.Week.to)
        assertTrue(runCatching { CustomRange(start, start) }.isFailure)
    }

    @Test
    fun sectionsExposeTheirValue() {
        assertNull(Section.Loading.valueOrNull)
        assertNull(Section.Failed(AppError.Offline).valueOrNull)
        assertEquals(1, Section.Ready(1).valueOrNull)
        assertEquals(Section.Loading, Overview.Loading[Breakdown.Status])
        assertNull(Overview.Loading.totals)
        assertFalse(Overview.Loading.settled)
    }
}
