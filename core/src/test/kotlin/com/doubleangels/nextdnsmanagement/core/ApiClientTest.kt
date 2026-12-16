package com.doubleangels.nextdnsmanagement.core

import com.doubleangels.nextdnsmanagement.core.error.ApiErrorCode
import com.doubleangels.nextdnsmanagement.core.error.ApiProblem
import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.core.model.ApiKey
import com.doubleangels.nextdnsmanagement.core.net.ApiClient
import com.doubleangels.nextdnsmanagement.core.net.ApiHosts
import com.doubleangels.nextdnsmanagement.core.net.ApiRequest
import com.doubleangels.nextdnsmanagement.core.net.ApiResponse
import com.doubleangels.nextdnsmanagement.core.net.ApiResult
import com.doubleangels.nextdnsmanagement.core.net.HttpMethod
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.SocketEffect
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit
import kotlin.random.Random

class ApiClientTest {

    private lateinit var server: MockWebServer
    private val key = ApiKey.parse("0123456789abcdef0123456789abcdef").valueOrNull()!!
    private val sleeps = mutableListOf<Long>()
    private val now = Instant.parse("2026-12-15T12:00:00Z")

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun client(maxBody: Long = ApiClient.DEFAULT_MAX_BODY) = ApiClient(
        baseUrl = server.url("/"),
        hosts = ApiHosts(setOf(server.hostName), requireHttps = false),
        maxBodyBytes = maxBody,
        clock = Clock.fixed(now, ZoneOffset.UTC),
        random = Random(1),
        sleep = { sleeps += it },
    )

    private fun respond(code: Int, body: String = "", headers: Map<String, String> = emptyMap()) {
        val b = MockResponse.Builder().code(code).body(body)
        headers.forEach { (k, v) -> b.addHeader(k, v) }
        server.enqueue(b.build())
    }

    private fun get(vararg path: String) = ApiRequest(HttpMethod.GET, path.toList())

    private fun run(request: ApiRequest, c: ApiClient = client()) = runBlocking { c.execute(key, request) }

    @Test
    fun successWithBodyAndKeyHeader() {
        respond(200, """{"data":[{"id":"abc123","name":"Home"}]}""")
        val result = run(get("profiles"))
        val body = (result as ApiResult.Success).value.body!!
        assertEquals("[{\"id\":\"abc123\",\"name\":\"Home\"}]", body.jsonObject["data"].toString())
        val recorded = server.takeRequest()
        assertEquals(key.reveal(), recorded.headers["X-Api-Key"])
        assertEquals("/profiles", recorded.url.encodedPath)
    }

    @Test
    fun noContent() {
        respond(204)
        assertEquals(ApiResult.Success(ApiResponse(204, null)), run(ApiRequest(HttpMethod.DELETE, listOf("profiles", "abc123"))))
    }

    @Test
    fun keyNeverSentToOtherHosts() {
        val other = ApiClient(
            baseUrl = server.url("/"),
            hosts = ApiHosts(setOf("api.nextdns.io"), requireHttps = false),
            sleep = {},
        )
        respond(200, "{}")
        run(get("profiles"), other)
        assertNull(server.takeRequest().headers["X-Api-Key"])
    }

    @Test
    fun keyNotSentOverPlainHttpWhenHttpsRequired() {
        val strict = ApiClient(
            baseUrl = server.url("/"),
            hosts = ApiHosts(setOf(server.hostName), requireHttps = true),
            sleep = {},
        )
        respond(200, "{}")
        run(get("profiles"), strict)
        assertNull(server.takeRequest().headers["X-Api-Key"])
    }

    @Test
    fun redirectsAreNotFollowed() {
        respond(302, "", mapOf("Location" to "https://evil.example/steal"))
        val result = run(get("profiles"))
        assertEquals(ApiResult.Failure(AppError.Server(302)), result)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun errorsInA200Body() {
        respond(200, """{"errors":[{"code":"duplicate"}]}""")
        val result = run(ApiRequest(HttpMethod.POST, listOf("profiles", "abc123", "denylist"), body = buildJsonObject { put("id", "example.com") }))
        val error = (result as ApiResult.Failure).error as AppError.Rejected
        assertTrue(error.isDuplicate)
    }

    @Test
    fun badRequestWithPointer() {
        respond(400, """{"errors":[{"code":"enum","source":{"pointer":"/retention"},"detail":"x"}]}""")
        val result = run(ApiRequest(HttpMethod.PATCH, listOf("profiles", "abc123", "settings", "logs"), body = buildJsonObject { put("retention", 1) }))
        assertEquals(ApiResult.Failure(AppError.Rejected(listOf(ApiProblem(ApiErrorCode.NotAllowedValue, pointer = "/retention")))), result)
        assertEquals("{\"retention\":1}", server.takeRequest().body!!.utf8())
    }

    @Test
    fun queryParameterProblem() {
        respond(400, """{"errors":[{"code":"minimum","source":{"parameter":"limit"}}]}""")
        val result = run(ApiRequest(HttpMethod.GET, listOf("profiles", "abc123", "logs"), query = listOf("limit" to "2")))
        assertEquals(ApiResult.Failure(AppError.Rejected(listOf(ApiProblem(ApiErrorCode.BelowMinimum, parameter = "limit")))), result)
        assertEquals("limit=2", server.takeRequest().url.encodedQuery)
    }

    @Test
    fun listLimitAndBodySizeProblems() {
        // Bodies as the API sent them on 2026-12-16.
        respond(400, """{"errors":[{"code":"listLimitExceeded","list":"denylist","limit":5000}]}""")
        val full = (run(get("profiles")) as ApiResult.Failure).error as AppError.Rejected
        assertTrue(full.isListFull)
        assertEquals(ApiProblem(ApiErrorCode.ListLimitExceeded, limit = 5000), full.problems.single())
        respond(413, """{"errors":[{"code":"contentTooLarge","limitBytes":1048576}]}""")
        val large = (run(get("profiles")) as ApiResult.Failure).error as AppError.Rejected
        assertEquals(ApiErrorCode.ContentTooLarge, large.problems.single().code)
        assertFalse(large.isListFull)
    }

    @Test
    fun unauthorizedAndForbidden() {
        respond(401, """{"errors":[{"code":"unauthorized"}]}""")
        assertEquals(ApiResult.Failure(AppError.KeyRejected), run(get("profiles")))
        respond(403, "Forbidden") // Not JSON, as the API sends it
        assertEquals(ApiResult.Failure(AppError.KeyRejected), run(get("profiles")))
        assertEquals("401 and 403 are not retried", 2, server.requestCount)
    }

    @Test
    fun rateLimitHonoursRetryAfterThenSucceeds() {
        respond(429, """{"errors":[{"code":"rateLimit"}]}""", mapOf("Retry-After" to "3"))
        respond(200, "{}")
        assertTrue(run(get("profiles")) is ApiResult.Success)
        assertEquals(1, sleeps.size)
        assertTrue("waited ${sleeps[0]} ms", sleeps[0] in 3000L..3250L)
    }

    @Test
    fun rateLimitWithHttpDate() {
        respond(429, "", mapOf("Retry-After" to "Tue, 15 Dec 2026 12:00:05 GMT"))
        respond(200, "{}")
        assertTrue(run(get("profiles")) is ApiResult.Success)
        assertTrue("waited ${sleeps[0]} ms", sleeps[0] in 5000L..5250L)
    }

    @Test
    fun rateLimitTooLongIsReportedNotWaited() {
        respond(429, """{"errors":[{"code":"rateLimit"}]}""", mapOf("Retry-After" to "600"))
        assertEquals(ApiResult.Failure(AppError.RateLimited(600)), run(get("profiles")))
        assertTrue(sleeps.isEmpty())
    }

    @Test
    fun rateLimitWithoutRetryAfterBacksOffTwiceThenFails() {
        repeat(3) { respond(429, """{"errors":[{"code":"rateLimit"}]}""") }
        assertEquals(ApiResult.Failure(AppError.RateLimited(null)), run(get("profiles")))
        assertEquals(3, server.requestCount)
        assertEquals(2, sleeps.size)
        assertTrue(sleeps[0] in 1000L until 1500L)
        assertTrue(sleeps[1] in 2000L until 3000L)
    }

    @Test
    fun postIsNeverRetried() {
        respond(503)
        respond(200, "{}")
        val result = run(ApiRequest(HttpMethod.POST, listOf("profiles", "abc123", "rewrites"), body = buildJsonObject { put("name", "a.example") }))
        assertEquals(ApiResult.Failure(AppError.Server(503)), result)
        assertEquals(1, server.requestCount)
        respond(429)
        run(ApiRequest(HttpMethod.PATCH, listOf("profiles", "abc123"), body = buildJsonObject { put("name", "x") }))
        assertEquals("PATCH is not retried either", 2, server.requestCount)
    }

    @Test
    fun serverErrorsOnGetAreRetried() {
        respond(502)
        respond(503)
        respond(200, "{}")
        assertTrue(run(get("profiles")) is ApiResult.Success)
        assertEquals(3, server.requestCount)
    }

    @Test
    fun internalServerErrorIsNotRetried() {
        respond(500)
        assertEquals(ApiResult.Failure(AppError.Server(500)), run(get("profiles")))
        assertEquals(1, server.requestCount)
    }

    @Test
    fun oversizeBodyIsRejected() {
        respond(200, "{\"data\":\"" + "x".repeat(2000) + "\"}")
        assertEquals(ApiResult.Failure(AppError.Malformed("Response body over 1000 bytes")), run(get("profiles"), client(maxBody = 1000)))
        // Without Content-Length, the limit still holds.
        server.enqueue(MockResponse.Builder().code(200).chunkedBody("{\"data\":\"" + "y".repeat(5000) + "\"}", 100).build())
        assertEquals(ApiResult.Failure(AppError.Malformed("Response body over 1000 bytes")), run(get("profiles"), client(maxBody = 1000)))
    }

    @Test
    fun malformedJson() {
        respond(200, "{\"data\": [")
        assertEquals(ApiResult.Failure(AppError.Malformed("Response is not JSON")), run(get("profiles")))
        respond(200, "<html>captive portal</html>")
        assertEquals(ApiResult.Failure(AppError.Malformed("Response is not JSON")), run(get("profiles")))
    }

    @Test
    fun pathSegmentsAreEncodedAndTraversalRejected() {
        respond(204)
        run(ApiRequest(HttpMethod.DELETE, listOf("profiles", "abc123", "denylist", "a/../b?c#d")))
        assertEquals("/profiles/abc123/denylist/a%2F..%2Fb%3Fc%23d", server.takeRequest().url.encodedPath)
        val result = run(ApiRequest(HttpMethod.DELETE, listOf("profiles", "abc123", "denylist", "..")))
        assertEquals(ApiResult.Failure(AppError.Invalid(ValidationError.PathTraversal)), result)
        assertEquals("rejected before any request", 1, server.requestCount)
    }

    @Test
    fun seriesSuffixIsRawAndOnlyFromTheFlag() {
        respond(200, "{}")
        respond(200, "{}")
        run(ApiRequest(HttpMethod.GET, listOf("profiles", "abc123", "analytics", "status"), series = true))
        assertEquals("/profiles/abc123/analytics/status;series", server.takeRequest().url.encodedPath)
        run(get("profiles", "abc123", "analytics", "status;series"))
        assertEquals("/profiles/abc123/analytics/status%3Bseries", server.takeRequest().url.encodedPath)
    }

    @Test
    fun droppedConnectionOnGetIsRetried() {
        server.enqueue(MockResponse.Builder().onRequestStart(SocketEffect.CloseSocket()).build())
        respond(200, "{}")
        assertTrue(run(get("profiles")) is ApiResult.Success)
    }

    @Test
    fun timeoutIsReportedAndRetriedForGet() {
        val impatient = ApiClient(
            baseUrl = server.url("/"),
            hosts = ApiHosts(setOf(server.hostName), requireHttps = false),
            readTimeout = Duration.ofMillis(200),
            random = Random(1),
            sleep = { sleeps += it },
        )
        repeat(3) { server.enqueue(MockResponse.Builder().code(200).body("{}").headersDelay(2, TimeUnit.SECONDS).build()) }
        assertEquals(ApiResult.Failure(AppError.Timeout), run(get("profiles"), impatient))
        assertEquals(3, server.requestCount)
        assertEquals(2, sleeps.size)
    }

    @Test
    fun cancellationCancelsTheCall() = runBlocking {
        server.enqueue(MockResponse.Builder().code(200).body("{}").headersDelay(10, TimeUnit.SECONDS).build())
        val job = async(start = CoroutineStart.UNDISPATCHED) { client().execute(key, get("profiles")) }
        server.takeRequest(5, TimeUnit.SECONDS)
        val started = System.nanoTime()
        job.cancel()
        runCatching { job.await() }
        assertTrue(job.isCancelled)
        assertTrue("cancel did not wait for the response", System.nanoTime() - started < TimeUnit.SECONDS.toNanos(2))
    }

    @Test
    fun unknownErrorCodesAreKept() {
        respond(200, """{"errors":[{"code":"somethingNew"},{"detail":"no code"}]}""")
        val error = (run(get("profiles")) as ApiResult.Failure).error as AppError.Rejected
        assertEquals(listOf(ApiErrorCode.Unknown("somethingNew"), ApiErrorCode.Unknown("unknown")), error.problems.map { it.code })
    }

    @Test
    fun userAgentAndAcceptHeaders() {
        respond(200, "{}")
        run(get("profiles"))
        val r = server.takeRequest()
        assertEquals("NextDNSManager", r.headers["User-Agent"])
        assertEquals("application/json", r.headers["Accept"])
    }
}
