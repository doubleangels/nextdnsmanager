package com.doubleangels.nextdnsmanagement.core.net

import com.doubleangels.nextdnsmanagement.core.error.ApiErrorCode
import com.doubleangels.nextdnsmanagement.core.error.ApiProblem
import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.core.error.HttpErrors
import com.doubleangels.nextdnsmanagement.core.model.ApiKey
import com.doubleangels.nextdnsmanagement.core.validation.PathSegment
import com.doubleangels.nextdnsmanagement.core.validation.Validation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.io.InterruptedIOException
import java.io.OutputStream
import java.net.UnknownHostException
import java.time.Clock
import java.time.Duration
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import kotlin.coroutines.resume
import kotlin.random.Random

/**
 * The NextDNS API client.
 *
 * - The key is attached only for [ApiHosts], by [ApiKeyInterceptor].
 * - Redirects are never followed, and there is no HTTP cache.
 * - Bodies over [maxBodyBytes] are rejected without being read in full.
 * - The `errors` array is read on every status, because NextDNS returns some
 *   errors with HTTP 200.
 * - Only GET, PUT and DELETE are retried, at most [maxRetries] times, on 429,
 *   502, 503, 504 and timeouts. `Retry-After` is honoured up to [maxRetryAfter].
 */
public class ApiClient(
    private val baseUrl: HttpUrl,
    private val hosts: ApiHosts = ApiHosts.NEXTDNS,
    userAgent: String = "NextDNSManager",
    base: OkHttpClient = OkHttpClient(),
    private val maxBodyBytes: Long = DEFAULT_MAX_BODY,
    private val maxRetries: Int = 2,
    private val maxRetryAfter: Duration = Duration.ofSeconds(30),
    readTimeout: Duration = Duration.ofSeconds(30),
    private val clock: Clock = Clock.systemUTC(),
    private val random: Random = Random.Default,
    private val sleep: suspend (Long) -> Unit = { delay(it) },
) {
    private val http: OkHttpClient = base.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .cache(null)
        .retryOnConnectionFailure(false)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(readTimeout)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .addInterceptor { chain -> chain.proceed(chain.request().newBuilder().header("User-Agent", userAgent).build()) }
        .addInterceptor(ApiKeyInterceptor(hosts))
        .build()

    /** The underlying client, for the log stream (M7), which shares the interceptors. */
    public val okHttp: OkHttpClient get() = http

    /** Runs [request]. A null [key] sends no key at all, for the public catalogs. */
    public suspend fun execute(key: ApiKey?, request: ApiRequest): ApiResult<ApiResponse> {
        val httpRequest = when (val built = build(key, request)) {
            is ApiResult.Success -> built.value
            is ApiResult.Failure -> return built
        }
        var attempt = 0
        while (true) {
            val outcome = call(httpRequest)
            val retryIn = if (request.method.idempotent && attempt < maxRetries) retryDelay(outcome, attempt) else null
            if (retryIn == null) return outcome.result
            sleep(retryIn)
            attempt++
        }
    }

    /**
     * Fetches a short plain-text page with no key, such as the linked IP update
     * URL (M14). Only HTTPS is allowed, nothing is retried, and the body is
     * capped at 1 KiB.
     */
    public suspend fun fetchText(url: HttpUrl): ApiResult<String> {
        if (hosts.requireHttps && !url.isHttps) return ApiResult.Failure(AppError.Malformed("Not HTTPS"))
        val request = Request.Builder().url(url).get().build()
        return try {
            blocking(http, request) { response ->
                // Not an API answer: a refusal here says nothing about the key.
                if (response.code == 429) return@blocking ApiResult.Failure(AppError.RateLimited(null))
                if (response.code !in 200..299) return@blocking ApiResult.Failure(AppError.Server(response.code))
                val body = response.body
                val source = body.source()
                if (body.contentLength() > TEXT_LIMIT || source.request(TEXT_LIMIT + 1)) {
                    return@blocking ApiResult.Failure(AppError.Malformed("Response over $TEXT_LIMIT bytes"))
                }
                ApiResult.Success(source.buffer.readUtf8().trim())
            }
        } catch (e: IOException) {
            failure(e).result.let { it as ApiResult.Failure }
        }
    }

    /**
     * Saves a file the API hands out as a redirect to a signed URL, such as the
     * log download (M0.2 finding 8). This is the only redirect the app follows.
     *
     * - The first request carries the key and must answer 3xx.
     * - The signed URL is fetched only if it is on an API host, over https when
     *   the hosts require it, and without the key. It is a secret, so it never
     *   appears in an error.
     * - The body is streamed to [sink] in chunks, never held in memory, and stops
     *   with an error past [maxBytes]. Nothing is retried.
     *
     * Returns the number of bytes written.
     */
    public suspend fun download(key: ApiKey, request: ApiRequest, sink: OutputStream, maxBytes: Long = MAX_DOWNLOAD): ApiResult<Long> {
        val first = when (val built = build(key, request)) {
            is ApiResult.Success -> built.value
            is ApiResult.Failure -> return built
        }
        val target = try {
            blocking(http, first) { response ->
                if (response.code !in 300..399) {
                    // Not a redirect: an error to report, or a shape this client does not expect.
                    val outcome = read(response)
                    return@blocking (outcome.result as? ApiResult.Failure) ?: ApiResult.Failure(AppError.Malformed("Expected a redirect"))
                }
                val url = response.header("Location")?.let { response.request.url.resolve(it) }
                if (url == null || !hosts.accepts(url.scheme, url.host)) {
                    ApiResult.Failure(AppError.Malformed("The download left the API"))
                } else {
                    ApiResult.Success(url)
                }
            }
        } catch (e: IOException) {
            return failure(e).result.let { it as ApiResult.Failure }
        }
        val url = when (target) {
            is ApiResult.Success -> target.value
            is ApiResult.Failure -> return target
        }
        // No key tag, so the interceptor sends no key. No call timeout: a large file may take a while.
        val second = Request.Builder().url(url).get().build()
        return try {
            blocking(http.newBuilder().callTimeout(0, TimeUnit.MILLISECONDS).build(), second) { response ->
                HttpErrors.fromStatus(response.code, emptyList(), null)?.let { return@blocking ApiResult.Failure(it) }
                val source = response.body.source()
                val buffer = ByteArray(CHUNK)
                var total = 0L
                while (true) {
                    currentCoroutineContextActive()
                    val read = source.read(buffer)
                    if (read == -1) break
                    total += read
                    if (total > maxBytes) return@blocking ApiResult.Failure(AppError.Malformed("Download over $maxBytes bytes"))
                    sink.write(buffer, 0, read)
                }
                sink.flush()
                ApiResult.Success(total)
            }
        } catch (e: IOException) {
            failure(e).result.let { it as ApiResult.Failure }
        }
    }

    /**
     * Runs [request] on the IO dispatcher and hands the open response to [use].
     * Cancelling the coroutine cancels the call, since a blocking read ignores
     * coroutine cancellation.
     */
    private suspend fun <T> blocking(client: OkHttpClient, request: Request, use: suspend (Response) -> T): T =
        withContext(Dispatchers.IO) {
            val call = client.newCall(request)
            val handle = coroutineContext.job.invokeOnCompletion { call.cancel() }
            try {
                call.execute().use { use(it) }
            } finally {
                handle.dispose()
            }
        }

    private suspend fun currentCoroutineContextActive() = currentCoroutineContext().ensureActive()

    internal fun build(key: ApiKey?, request: ApiRequest): ApiResult<Request> {
        val url = baseUrl.newBuilder()
        for ((i, segment) in request.path.withIndex()) {
            when (val encoded = PathSegment.encode(segment)) {
                is Validation.Valid -> {
                    val last = i == request.path.lastIndex
                    url.addEncodedPathSegment(if (last && request.series) encoded.value + SERIES else encoded.value)
                }
                is Validation.Invalid -> return ApiResult.Failure(AppError.Invalid(encoded.error))
            }
        }
        for ((name, value) in request.query) url.addQueryParameter(name, value)
        val body = request.body?.toString()?.toRequestBody(JSON)
            ?: if (request.method == HttpMethod.GET || request.method == HttpMethod.DELETE) null else EMPTY.toRequestBody(JSON)
        val builder = Request.Builder()
            .url(url.build())
            .method(request.method.name, body)
            .header("Accept", "application/json")
        if (key != null) builder.tag(ApiKeyTag::class, ApiKeyTag(key))
        val built = builder.build()
        return ApiResult.Success(built)
    }

    private class Outcome(val result: ApiResult<ApiResponse>, val retryable: Boolean, val retryAfterMillis: Long?)

    private suspend fun call(request: Request): Outcome = suspendCancellableCoroutine { cont ->
        val call = http.newCall(request)
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) cont.resume(failure(e))
            }

            override fun onResponse(call: Call, response: Response) {
                val outcome = try {
                    response.use { read(it) }
                } catch (e: IOException) {
                    failure(e)
                }
                if (cont.isActive) cont.resume(outcome)
            }
        })
    }

    private fun failure(e: IOException): Outcome {
        val error = when (e) {
            is SSLException -> AppError.Tls
            is UnknownHostException -> AppError.Offline
            is InterruptedIOException -> AppError.Timeout
            else -> AppError.Offline
        }
        // A timeout or a dropped connection may succeed on retry. DNS and TLS failures will not.
        val retryable = error == AppError.Timeout || (error == AppError.Offline && e !is UnknownHostException)
        return Outcome(ApiResult.Failure(error), retryable, null)
    }

    private fun read(response: Response): Outcome {
        val status = response.code
        val text = readBounded(response) ?: return Outcome(
            ApiResult.Failure(AppError.Malformed("Response body over $maxBodyBytes bytes")), false, null,
        )
        val json: JsonElement? = if (text.isBlank()) null else try {
            Json.parseToJsonElement(text)
        } catch (_: SerializationException) {
            null
        }
        val problems = problemsIn(json)
        val retryAfter = retryAfterMillis(response.header("Retry-After"))
        val error = HttpErrors.fromStatus(status, problems, retryAfter?.let { (it + 999) / 1000 })
        if (error != null) {
            val retryable = status == 429 || status == 502 || status == 503 || status == 504
            return Outcome(ApiResult.Failure(error), retryable, retryAfter)
        }
        if (text.isNotBlank() && json == null) {
            return Outcome(ApiResult.Failure(AppError.Malformed("Response is not JSON")), false, null)
        }
        return Outcome(ApiResult.Success(ApiResponse(status, json)), false, null)
    }

    /** Reads the body as UTF-8, or returns null if it is longer than [maxBodyBytes]. */
    private fun readBounded(response: Response): String? {
        val body = response.body
        val declared = body.contentLength()
        if (declared > maxBodyBytes) return null
        val source = body.source()
        if (source.request(maxBodyBytes + 1)) return null
        return source.buffer.readUtf8()
    }

    private fun problemsIn(json: JsonElement?): List<ApiProblem> {
        val errors = (json as? JsonObject)?.get("errors") as? JsonArray ?: return emptyList()
        return errors.mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            val code = (obj["code"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: "unknown"
            val source = obj["source"] as? JsonObject
            ApiProblem(
                code = ApiErrorCode.fromWire(code),
                pointer = (source?.get("pointer") as? JsonPrimitive)?.content,
                parameter = (source?.get("parameter") as? JsonPrimitive)?.content,
                limit = (obj["limit"] as? JsonPrimitive)?.takeUnless { it.isString }?.content?.toIntOrNull(),
            )
        }
    }

    /** `Retry-After` as seconds or an HTTP date, in milliseconds from now. */
    internal fun retryAfterMillis(header: String?): Long? {
        val value = header?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        value.toLongOrNull()?.let { return if (it < 0) null else it * 1000 }
        return try {
            val date = ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME)
            Duration.between(clock.instant(), date.toInstant()).toMillis().coerceAtLeast(0)
        } catch (_: java.time.format.DateTimeParseException) {
            null
        }
    }

    /** Milliseconds to wait before the next attempt, or null to stop. */
    private fun retryDelay(outcome: Outcome, attempt: Int): Long? {
        if (!outcome.retryable) return null
        val serverWait = outcome.retryAfterMillis
        if (serverWait != null) {
            if (serverWait > maxRetryAfter.toMillis()) return null // The UI says when to try again.
            return serverWait + random.nextLong(0, 250)
        }
        val backoff = 1000L shl attempt // 1 s, then 2 s
        return backoff + random.nextLong(0, backoff / 2)
    }

    public companion object {
        public const val DEFAULT_MAX_BODY: Long = 4L * 1024 * 1024
        private const val TEXT_LIMIT: Long = 1024

        /** Two years of logs for a busy profile stay well under this. */
        public const val MAX_DOWNLOAD: Long = 2L * 1024 * 1024 * 1024
        private const val CHUNK = 64 * 1024
        private const val SERIES = ";series"
        private val JSON = "application/json; charset=utf-8".toMediaType()
        private const val EMPTY = "{}"
    }
}
