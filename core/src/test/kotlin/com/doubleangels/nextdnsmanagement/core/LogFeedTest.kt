package com.doubleangels.nextdnsmanagement.core

import com.doubleangels.nextdnsmanagement.core.api.LogDevice
import com.doubleangels.nextdnsmanagement.core.api.LogEntry
import com.doubleangels.nextdnsmanagement.core.api.NextDnsApi
import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.core.logs.LiveState
import com.doubleangels.nextdnsmanagement.core.logs.LogFeed
import com.doubleangels.nextdnsmanagement.core.logs.LogFeedState
import com.doubleangels.nextdnsmanagement.core.logs.LogFilter
import com.doubleangels.nextdnsmanagement.core.logs.StatusFilter
import com.doubleangels.nextdnsmanagement.core.model.ApiKey
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.net.ApiClient
import com.doubleangels.nextdnsmanagement.core.net.ApiHosts
import com.doubleangels.nextdnsmanagement.core.stream.StreamUpdate
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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
import java.util.concurrent.TimeUnit

class LogFeedTest {

    private lateinit var server: MockWebServer
    private lateinit var api: NextDnsApi
    private val key = ApiKey.parse("0123456789abcdef0123456789abcdef").valueOrNull()!!
    private val p = ProfileId.parse("abc123").valueOrNull()!!
    private val streams = Channel<StreamUpdate>(Channel.UNLIMITED)
    private val resumedFrom = mutableListOf<String?>()

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val client = ApiClient(server.url("/"), ApiHosts(setOf(server.hostName), requireHttps = false), sleep = {})
        api = NextDnsApi(client, key)
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun entryJson(domain: String, status: String = "default") =
        """{"timestamp":"2026-12-15T20:44:42Z","domain":"$domain","encrypted":true,"protocol":"DNS-over-HTTPS","clientIp":"192.0.2.1","status":"$status","reasons":[]}"""

    private fun page(vararg domains: String, cursor: String? = null, stream: String? = "s1", delayMs: Long = 0) {
        val meta = buildString {
            append("""{"pagination":{"cursor":${cursor?.let { "\"$it\"" } ?: "null"}}""")
            if (stream != null) append(""","stream":{"id":"$stream"}""")
            append("}")
        }
        val body = """{"data":[${domains.joinToString(",") { entryJson(it) }}],"meta":$meta}"""
        server.enqueue(MockResponse.Builder().code(200).body(body).headersDelay(delayMs, TimeUnit.MILLISECONDS).build())
    }

    private fun entry(domain: String, status: String = "default", device: String? = null) = LogEntry(
        timestamp = Instant.parse("2026-12-15T21:00:00Z"),
        domain = domain,
        root = null,
        tracker = null,
        encrypted = true,
        protocol = null,
        clientIp = null,
        status = status,
        reasons = emptyList(),
        device = device?.let { LogDevice(it, null, null) },
    )

    private fun feed(scope: CoroutineScope, max: Int = LogFeed.MAX_ITEMS): LogFeed =
        LogFeed(api, p, scope, stream = { from: String? -> resumedFrom += from; streams.receiveAsFlow() }, maxItems = max)

    private suspend fun LogFeed.await(condition: (LogFeedState) -> Boolean): LogFeedState =
        withTimeout(5_000) { state.first(condition) }

    private fun LogFeedState.domains() = items.map { it.entry.domain }

    @Test
    fun pagesFollowTheCursorUntilTheEnd() = runBlocking {
        val scope = CoroutineScope(coroutineContext + Job())
        page("a.example", "b.example", cursor = "next")
        page("c.example", cursor = null)
        val feed = feed(scope)
        feed.setFilter(LogFilter(search = " ads ", status = StatusFilter.Blocked, device = "D1", raw = true))
        assertEquals(listOf("a.example", "b.example"), feed.await { !it.loading }.domains())
        val first = server.takeRequest().url
        assertEquals("ads", first.queryParameter("search"))
        assertEquals("blocked", first.queryParameter("status"))
        assertEquals("D1", first.queryParameter("device"))
        assertEquals("1", first.queryParameter("raw"))
        assertEquals("100", first.queryParameter("limit"))
        feed.loadMore()
        val done = feed.await { it.items.size == 3 }
        assertTrue(done.endReached)
        assertEquals("next", server.takeRequest().url.queryParameter("cursor"))
        // Nothing more to load: no request.
        feed.loadMore()
        assertEquals(2, server.requestCount)
        assertEquals(listOf(0L, 1L, 2L), done.items.map { it.key })
        scope.cancel()
    }

    @Test
    fun aLatePageFromAnOldFilterIsDropped() = runBlocking {
        val scope = CoroutineScope(coroutineContext + Job())
        // Answers by filter, so the order the two requests reach the server does not matter.
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val allowed = request.url.queryParameter("status") == "allowed"
                val body = """{"data":[${entryJson(if (allowed) "new.example" else "old.example")}],"meta":{"pagination":{"cursor":null}}}"""
                return MockResponse.Builder().code(200).body(body).headersDelay(if (allowed) 0 else 500, TimeUnit.MILLISECONDS).build()
            }
        }
        val feed = feed(scope)
        feed.start()
        feed.setFilter(LogFilter(status = StatusFilter.Allowed))
        val state = feed.await { !it.loading }
        assertEquals(listOf("new.example"), state.domains())
        // Give the old answer time to arrive. It must not replace the new list.
        kotlinx.coroutines.delay(700)
        assertEquals(listOf("new.example"), feed.state.value.domains())
        scope.cancel()
    }

    @Test
    fun liveEntriesResumeFromTheFirstPageAndFollowTheFilter() = runBlocking {
        val scope = CoroutineScope(coroutineContext + Job())
        page("first.example", stream = "s42")
        val feed = feed(scope)
        feed.setFilter(LogFilter(status = StatusFilter.Blocked, device = "D1"))
        feed.setLive(true)
        feed.await { !it.loading }
        streams.send(StreamUpdate.Connected)
        feed.await { it.live == LiveState.Connected }
        assertEquals(listOf<String?>("s42"), resumedFrom)
        streams.send(StreamUpdate.Entry(entry("allowed.example", "default", "D1"), "e1"))
        streams.send(StreamUpdate.Entry(entry("other-device.example", "blocked", "D2"), "e2"))
        streams.send(StreamUpdate.Entry(entry("ads.example", "blocked", "D1"), "e3"))
        val state = feed.await { it.items.size == 2 }
        assertEquals(listOf("ads.example", "first.example"), state.domains())

        streams.send(StreamUpdate.Reconnecting(1, 1000, AppError.Offline))
        feed.await { it.live is LiveState.Reconnecting }
        streams.send(StreamUpdate.Stopped(AppError.KeyRejected))
        assertEquals(LiveState.Stopped(AppError.KeyRejected), feed.await { it.live is LiveState.Stopped }.live)
        scope.cancel()
    }

    @Test
    fun pauseKeepsLiveWantedAndResumeContinuesFromTheLastEvent() = runBlocking {
        val scope = CoroutineScope(coroutineContext + Job())
        page("first.example", stream = "s1")
        val feed = feed(scope)
        feed.start()
        feed.setLive(true)
        feed.await { !it.loading }
        streams.send(StreamUpdate.Entry(entry("x.example"), "e9"))
        feed.await { it.items.size == 2 }
        feed.pause()
        assertEquals(LiveState.Connecting, feed.state.value.live)
        feed.resume()
        feed.await { it.live == LiveState.Connecting }
        streams.send(StreamUpdate.Connected)
        feed.await { it.live == LiveState.Connected }
        assertEquals(listOf<String?>("s1", "e9"), resumedFrom)
        feed.setLive(false)
        assertEquals(LiveState.Off, feed.state.value.live)
        feed.pause()
        assertEquals(LiveState.Off, feed.state.value.live)
        scope.cancel()
    }

    @Test
    fun theListIsCappedAndPagingStopsOnceTrimmed() = runBlocking {
        val scope = CoroutineScope(coroutineContext + Job())
        page("a.example", "b.example", cursor = "more")
        val feed = feed(scope, max = 3)
        feed.start()
        feed.setLive(true)
        feed.await { !it.loading }
        streams.send(StreamUpdate.Entry(entry("c.example"), "1"))
        streams.send(StreamUpdate.Entry(entry("d.example"), "2"))
        val state = feed.await { it.domains().first() == "d.example" }
        assertEquals(listOf("d.example", "c.example", "a.example"), state.domains())
        assertTrue(state.endReached)
        feed.loadMore()
        assertEquals(1, server.requestCount)
        scope.cancel()
    }

    @Test
    fun failuresAreReportedPerStep() = runBlocking {
        val scope = CoroutineScope(coroutineContext + Job())
        // 500 is not retried, so one answer is enough.
        server.enqueue(MockResponse.Builder().code(500).build())
        val feed = feed(scope)
        feed.start()
        assertEquals(AppError.Server(500), feed.await { !it.loading }.error)
        page("a.example", cursor = "more")
        feed.refresh()
        assertTrue(feed.state.value.refreshing)
        val loaded = feed.await { !it.refreshing }
        assertNull(loaded.error)
        server.enqueue(MockResponse.Builder().code(404).build())
        feed.loadMore()
        val failed = feed.await { it.moreError != null }
        assertEquals(AppError.NotFound, failed.moreError)
        assertFalse(failed.endReached)
        feed.close()
        scope.cancel()
    }

    @Test
    fun filtersMatchLiveEntriesLikeTheApi() {
        val blocked = entry("Ads.Example.com", "blocked", "D1")
        assertTrue(LogFilter().matches(blocked))
        assertTrue(LogFilter().isDefault)
        assertTrue(LogFilter(search = "example").matches(blocked))
        assertFalse(LogFilter(search = "other").matches(blocked))
        assertTrue(LogFilter(status = StatusFilter.Blocked).matches(blocked))
        assertFalse(LogFilter(status = StatusFilter.Error).matches(blocked))
        assertFalse(LogFilter(device = "D2").matches(blocked))
        assertFalse(LogFilter(device = "D1").matches(entry("x.example")))
        assertFalse(LogFilter(raw = true).isDefault)
    }
}
