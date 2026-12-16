package com.doubleangels.nextdnsmanagement.core

import com.doubleangels.nextdnsmanagement.core.api.NextDnsApi
import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.core.model.ApiKey
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.net.ApiClient
import com.doubleangels.nextdnsmanagement.core.net.ApiHosts
import com.doubleangels.nextdnsmanagement.core.net.ApiRequest
import com.doubleangels.nextdnsmanagement.core.net.ApiResult
import com.doubleangels.nextdnsmanagement.core.net.HttpMethod
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayOutputStream

class LogDownloadTest {

    private lateinit var server: MockWebServer
    private lateinit var client: ApiClient
    private var rejections = 0
    private val key = ApiKey.parse("0123456789abcdef0123456789abcdef").valueOrNull()!!
    private val p = ProfileId.parse("abc123").valueOrNull()!!
    private val csv = "timestamp,domain,status\n2026-12-15T20:44:42Z,example.org,default\n"

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        client = ApiClient(server.url("/"), ApiHosts(setOf(server.hostName), requireHttps = false), sleep = {})
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun api() = NextDnsApi(client, key) { rejections++ }

    private fun redirect(location: String) =
        server.enqueue(MockResponse.Builder().code(302).addHeader("Location", location).build())

    @Test
    fun followsTheSignedUrlWithoutTheKeyAndStreamsTheFile() = runBlocking {
        redirect("/signed/token123/file")
        server.enqueue(MockResponse.Builder().code(200).addHeader("Content-Type", "text/csv").body(csv).build())
        val out = ByteArrayOutputStream()
        val result = api().downloadLogs(p, out)
        assertEquals(ApiResult.Success(csv.length.toLong()), result)
        assertEquals(csv, out.toString(Charsets.UTF_8))
        val first = server.takeRequest()
        assertEquals("/profiles/abc123/logs/download", first.url.encodedPath)
        assertEquals(key.reveal(), first.headers[ApiHosts.HEADER])
        val second = server.takeRequest()
        assertEquals("/signed/token123/file", second.url.encodedPath)
        assertNull("the signed URL never gets the key", second.headers[ApiHosts.HEADER])
    }

    @Test
    fun aRedirectAwayFromTheApiIsRefusedAndNeverRequested() = runBlocking {
        redirect("https://elsewhere.example/steal")
        val out = ByteArrayOutputStream()
        val result = api().downloadLogs(p, out)
        assertTrue(result is ApiResult.Failure && result.error is AppError.Malformed)
        assertEquals(1, server.requestCount)
        assertEquals(0, out.size())
    }

    @Test
    fun aMissingLocationOrAnUnexpectedAnswerIsMalformed() = runBlocking {
        server.enqueue(MockResponse.Builder().code(302).build())
        assertTrue((api().downloadLogs(p, ByteArrayOutputStream()) as ApiResult.Failure).error is AppError.Malformed)
        server.enqueue(MockResponse.Builder().code(200).body("{}").build())
        assertTrue((api().downloadLogs(p, ByteArrayOutputStream()) as ApiResult.Failure).error is AppError.Malformed)
    }

    @Test
    fun errorsOnEitherStepAreTyped() = runBlocking {
        server.enqueue(MockResponse.Builder().code(401).build())
        assertEquals(ApiResult.Failure(AppError.KeyRejected), api().downloadLogs(p, ByteArrayOutputStream()))
        assertEquals(1, rejections)
        redirect("/signed/expired")
        server.enqueue(MockResponse.Builder().code(404).build())
        assertEquals(ApiResult.Failure(AppError.NotFound), api().downloadLogs(p, ByteArrayOutputStream()))
    }

    @Test
    fun aFileOverTheLimitStops() = runBlocking {
        redirect("/signed/big")
        server.enqueue(MockResponse.Builder().code(200).body("x".repeat(200_000)).build())
        val result = client.download(key, ApiRequest(HttpMethod.GET, listOf("big")), ByteArrayOutputStream(), maxBytes = 100_000)
        assertTrue(result is ApiResult.Failure && result.error is AppError.Malformed)
    }

    @Test
    fun aBadPathFailsBeforeAnyRequest() = runBlocking {
        val result = client.download(key, ApiRequest(HttpMethod.GET, listOf("..")), ByteArrayOutputStream())
        assertTrue(result is ApiResult.Failure && result.error is AppError.Invalid)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun aDroppedConnectionIsOffline() = runBlocking {
        server.close()
        assertEquals(ApiResult.Failure(AppError.Offline), api().downloadLogs(p, ByteArrayOutputStream()))
    }
}
