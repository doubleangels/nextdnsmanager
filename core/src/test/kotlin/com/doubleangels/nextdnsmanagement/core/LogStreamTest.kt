package com.doubleangels.nextdnsmanagement.core

import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.core.model.ApiKey
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.net.ApiClient
import com.doubleangels.nextdnsmanagement.core.net.ApiHosts
import com.doubleangels.nextdnsmanagement.core.stream.LogStream
import com.doubleangels.nextdnsmanagement.core.stream.StreamUpdate
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Duration
import java.util.concurrent.TimeUnit
import kotlin.random.Random

class LogStreamTest {

    private lateinit var server: MockWebServer
    private val key = ApiKey.parse("0123456789abcdef0123456789abcdef").valueOrNull()!!
    private val profile = ProfileId.parse("abc123").valueOrNull()!!
    private val waits = mutableListOf<Long>()
    private var rejections = 0

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun stream(idle: Duration = Duration.ofSeconds(5)) = LogStream(
        api = ApiClient(baseUrl = server.url("/"), hosts = ApiHosts(setOf(server.hostName), requireHttps = false)),
        key = key,
        profile = profile,
        onKeyRejected = { rejections++ },
        idleTimeout = idle,
        random = Random(1),
        sleep = { waits += it },
    )

    private fun event(id: String, domain: String) =
        "id: $id\ndata: {\"timestamp\":\"2026-12-15T21:00:09.648Z\",\"domain\":\"$domain\",\"status\":\"default\",\"reasons\":[]}\n\n"

    /**
     * A stream response. With [keepOpen] the body goes on with a comment that
     * is held back for a minute, so the stream stays open like the real one.
     */
    private fun sse(body: String, keepOpen: Boolean = false) {
        val b = MockResponse.Builder().code(200).addHeader("Content-Type", "text/event-stream")
        if (keepOpen) {
            val bytes = body.toByteArray().size.toLong()
            b.body(body + ": ${"x".repeat(64)}\n").throttleBody(bytes, 60, TimeUnit.SECONDS)
        } else {
            b.body(body)
        }
        server.enqueue(b.build())
    }

    private fun status(code: Int, vararg headers: Pair<String, String>) {
        val b = MockResponse.Builder().code(code)
        headers.forEach { (k, v) -> b.addHeader(k, v) }
        server.enqueue(b.build())
    }

    private fun <T> Flow<T>.first(n: Int): List<T> = runBlocking { withTimeout(10_000) { take(n).toList() } }

    private fun StreamUpdate.domain(): String? = (this as? StreamUpdate.Entry)?.entry?.domain

    @Test
    fun deliversEventsAndResumesAfterTheServerCloses() {
        sse(event("e1", "a.example") + event("e2", "b.example"))
        sse(event("e2", "b.example") + event("e3", "c.example"), keepOpen = true)
        val updates = stream().updates().first(6)

        assertEquals(StreamUpdate.Connected, updates[0])
        assertEquals(listOf("a.example", "b.example"), updates.subList(1, 3).map { it.domain() })
        assertEquals("e2", (updates[2] as StreamUpdate.Entry).id)
        val reconnect = updates[3] as StreamUpdate.Reconnecting
        assertEquals(1, reconnect.attempt)
        assertEquals(StreamUpdate.Connected, updates[4])
        assertEquals("A replayed e2 is dropped", "c.example", updates[5].domain())

        val first = server.takeRequest()
        assertEquals("/profiles/abc123/logs/stream", first.url.encodedPath)
        assertNull(first.url.queryParameter("id"))
        assertEquals("text/event-stream", first.headers["Accept"])
        assertEquals(key.reveal(), first.headers["X-Api-Key"])
        assertEquals("e2", server.takeRequest().url.queryParameter("id"))
    }

    @Test
    fun startsFromAGivenId() {
        sse(event("e9", "a.example"), keepOpen = true)
        stream().updates(resumeFrom = "e8").first(2)
        assertEquals("e8", server.takeRequest().url.queryParameter("id"))
    }

    @Test
    fun rejectedKeyStopsAndIsReported() {
        status(401)
        val updates = runBlocking { withTimeout(10_000) { stream().updates().toList() } }
        assertEquals(listOf(StreamUpdate.Stopped(AppError.KeyRejected)), updates)
        assertEquals(1, rejections)
    }

    @Test
    fun deletedProfileStops() {
        status(404)
        assertEquals(listOf(StreamUpdate.Stopped(AppError.NotFound)), runBlocking { stream().updates().toList() })
        assertEquals(0, rejections)
    }

    @Test
    fun serverErrorsBackOffExponentially() {
        status(503)
        status(502)
        status(500)
        sse(event("e1", "a.example"), keepOpen = true)
        val updates = stream().updates().first(5)
        val reconnects = updates.filterIsInstance<StreamUpdate.Reconnecting>()
        assertEquals(listOf(1, 2, 3), reconnects.map { it.attempt })
        assertEquals(AppError.Server(503), reconnects[0].cause)
        assertTrue("1 s plus jitter", waits[0] in 1000..1500)
        assertTrue("2 s plus jitter", waits[1] in 2000..3000)
        assertTrue("4 s plus jitter", waits[2] in 4000..6000)
        assertEquals("a.example", updates[4].domain())
    }

    @Test
    fun rateLimitHonoursRetryAfter() {
        status(429, "Retry-After" to "7")
        sse(event("e1", "a.example"), keepOpen = true)
        val updates = stream().updates().first(3)
        assertEquals(AppError.RateLimited(7), (updates[0] as StreamUpdate.Reconnecting).cause)
        assertEquals(listOf(7000L), waits)
    }

    @Test
    fun serverRetryFieldSetsTheBase() {
        sse("retry: 3000\n\n")
        sse(event("e1", "a.example"), keepOpen = true)
        val updates = stream().updates().first(4)
        assertTrue(updates[1] is StreamUpdate.Reconnecting)
        assertTrue(waits.single() in 3000..4500)
    }

    @Test
    fun wrongContentTypeIsRetried() {
        server.enqueue(MockResponse.Builder().code(200).addHeader("Content-Type", "application/json").body("{}").build())
        sse(event("e1", "a.example"), keepOpen = true)
        val updates = stream().updates().first(3)
        assertTrue((updates[0] as StreamUpdate.Reconnecting).cause is AppError.Malformed)
        assertEquals("a.example", updates[2].domain())
    }

    @Test
    fun malformedAndForeignEventsAreSkipped() {
        sse("data: not json\n\nevent: ping\ndata: {}\n\ndata: {\"domain\":\"no-time.example\"}\n\n" + event("e1", "a.example"), keepOpen = true)
        val updates = stream().updates().first(2)
        assertEquals("a.example", updates[1].domain())
    }

    @Test
    fun aQuietStreamIsReplacedWithoutReportingAFailure() {
        sse(event("e1", "a.example"), keepOpen = true)
        sse(event("e2", "b.example"), keepOpen = true)
        val updates = stream(idle = Duration.ofMillis(300)).updates().first(4)
        assertEquals(listOf(StreamUpdate.Connected, null, StreamUpdate.Connected, null), updates.map { if (it is StreamUpdate.Entry) null else it })
        assertTrue(waits.isEmpty())
        server.takeRequest()
        assertEquals("e1", server.takeRequest().url.queryParameter("id"))
    }

    @Test
    fun cancellingTheCollectorClosesTheConnection() = runBlocking {
        sse(event("e1", "a.example"), keepOpen = true)
        val seen = mutableListOf<StreamUpdate>()
        val job = launch { stream(idle = Duration.ofMinutes(5)).updates().collect { seen += it } }
        withTimeout(10_000) { while (seen.size < 2) kotlinx.coroutines.delay(20) }
        val started = System.nanoTime()
        job.cancel()
        withTimeout(5_000) { job.join() }
        assertTrue("closed promptly", System.nanoTime() - started < TimeUnit.SECONDS.toNanos(3))
        assertEquals(1, server.requestCount)
    }

    @Test
    fun unreachableServerIsRetried() {
        val port = server.port
        server.close()
        val updates = LogStream(
            api = ApiClient(baseUrl = okhttp3.HttpUrl.Builder().scheme("http").host("127.0.0.1").port(port).build(), hosts = ApiHosts(setOf("127.0.0.1"), requireHttps = false)),
            key = key,
            profile = profile,
            sleep = { waits += it },
            random = Random(1),
        ).updates().first(2)
        assertEquals(AppError.Offline, (updates[0] as StreamUpdate.Reconnecting).cause)
        assertEquals(2, (updates[1] as StreamUpdate.Reconnecting).attempt)
    }
}
