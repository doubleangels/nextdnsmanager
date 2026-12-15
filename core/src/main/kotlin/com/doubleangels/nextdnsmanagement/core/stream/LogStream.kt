package com.doubleangels.nextdnsmanagement.core.stream

import com.doubleangels.nextdnsmanagement.core.api.LogEntry
import com.doubleangels.nextdnsmanagement.core.api.Wire
import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.core.error.HttpErrors
import com.doubleangels.nextdnsmanagement.core.model.ApiKey
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.net.ApiClient
import com.doubleangels.nextdnsmanagement.core.net.ApiRequest
import com.doubleangels.nextdnsmanagement.core.net.ApiResponse
import com.doubleangels.nextdnsmanagement.core.net.ApiResult
import com.doubleangels.nextdnsmanagement.core.net.HttpMethod
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.io.InterruptedIOException
import java.net.UnknownHostException
import java.time.Duration
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import kotlin.random.Random

public sealed interface StreamUpdate {
    /** The server accepted the stream. Sent on every (re)connect. */
    public data object Connected : StreamUpdate

    public data class Entry(val entry: LogEntry, val id: String?) : StreamUpdate

    /** The connection was lost and a new attempt starts after [delayMillis]. */
    public data class Reconnecting(val attempt: Int, val delayMillis: Long, val cause: AppError) : StreamUpdate

    /** The stream ended for good: the key was refused or the profile is gone. The flow completes after this. */
    public data class Stopped(val error: AppError) : StreamUpdate
}

/**
 * The live log stream of one profile (`GET /logs/stream`, server-sent events).
 *
 * - Resumes with `?id=<last event id>` after any reconnect, so only later
 *   events are replayed (M0.2 finding 7). IDs already delivered are dropped,
 *   in case a server replays one anyway.
 * - The server sends no headers until the first query, so there is no call
 *   timeout. A connection silent for [idleTimeout] is replaced quietly, which
 *   also catches connections that died without a FIN.
 * - Reconnects back off exponentially with jitter, from the server's `retry`
 *   value or 1 second, up to [maxBackoff]. 401, 403 and 404 stop the stream.
 * - The stream runs only while the flow is collected. Collect it with
 *   `WhileSubscribed` so it stops in the background; cancelling the collector
 *   cancels the HTTP call at once.
 */
public class LogStream(
    private val api: ApiClient,
    private val key: ApiKey,
    private val profile: ProfileId,
    private val onKeyRejected: () -> Unit = {},
    private val idleTimeout: Duration = Duration.ofMinutes(5),
    private val maxBackoff: Duration = Duration.ofSeconds(60),
    private val maxLineBytes: Int = SseParser.DEFAULT_MAX_LINE,
    private val random: Random = Random.Default,
    private val sleep: suspend (Long) -> Unit = { delay(it) },
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val http: OkHttpClient = api.okHttp.newBuilder()
        .readTimeout(idleTimeout.toMillis(), TimeUnit.MILLISECONDS)
        .callTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    public fun updates(resumeFrom: String? = null): Flow<StreamUpdate> = channelFlow {
        val parser = SseParser(maxLineBytes)
        val seen = RecentIds(DEDUP_WINDOW)
        var resumeId = resumeFrom
        var failures = 0
        while (true) {
            val request = when (val built = request(resumeId)) {
                is ApiResult.Success -> built.value
                is ApiResult.Failure -> {
                    send(StreamUpdate.Stopped(built.error))
                    return@channelFlow
                }
            }
            val call = http.newCall(request)
            parser.resetConnection()
            val end = streamCall(call, parser) { update ->
                if (update is StreamUpdate.Entry) {
                    if (update.id != null && !seen.add(update.id)) return@streamCall
                    // Only a delivered event proves the stream healthy. A server that accepts and
                    // closes at once must still back off.
                    failures = 0
                }
                send(update)
            }
            resumeId = parser.lastEventId ?: resumeId
            when (end) {
                is End.Stop -> {
                    if (end.error == AppError.KeyRejected) onKeyRejected()
                    send(StreamUpdate.Stopped(end.error))
                    return@channelFlow
                }
                is End.Retry -> {
                    failures++
                    val wait = end.serverWaitMillis ?: backoff(failures, parser.retryMillis)
                    send(StreamUpdate.Reconnecting(failures, wait, end.error))
                    sleep(wait)
                }
                End.Idle -> failures = 0 // A quiet profile, not a failure: reconnect at once.
            }
        }
    }

    private sealed interface End {
        data class Stop(val error: AppError) : End
        data class Retry(val error: AppError, val serverWaitMillis: Long? = null) : End
        data object Idle : End
    }

    private fun request(resumeId: String?): ApiResult<Request> = api.build(
        key,
        ApiRequest(HttpMethod.GET, listOf("profiles", profile.value, "logs", "stream"), listOfNotNull(resumeId?.let { "id" to it })),
    ).let { built ->
        when (built) {
            is ApiResult.Failure -> built
            is ApiResult.Success -> ApiResult.Success(built.value.newBuilder().header("Accept", "text/event-stream").build())
        }
    }

    /**
     * Runs one call to its end, forwarding events as they are parsed. Blocking
     * reads happen on [io]. A sibling coroutine cancels the call when the
     * collector goes away, since a socket read ignores coroutine cancellation.
     */
    private suspend fun streamCall(call: Call, parser: SseParser, emit: suspend (StreamUpdate) -> Unit): End = coroutineScope {
        val watcher = launch {
            try {
                awaitCancellation()
            } finally {
                call.cancel()
            }
        }
        try {
            val response = try {
                withContext(io) { call.execute() }
            } catch (e: IOException) {
                return@coroutineScope failure(e, connected = false)
            }
            response.use { r ->
                statusEnd(r) ?: run {
                    emit(StreamUpdate.Connected)
                    readUntilEnd(r, parser, emit)
                }
            }
        } finally {
            watcher.cancel()
        }
    }

    private suspend fun readUntilEnd(response: Response, parser: SseParser, emit: suspend (StreamUpdate) -> Unit): End {
        val source = response.body.source()
        val buffer = ByteArray(READ_CHUNK)
        while (true) {
            val read = try {
                withContext(io) { source.read(buffer) }
            } catch (e: IOException) {
                return failure(e, connected = true)
            }
            // The server closed the stream: reconnect with the last ID.
            if (read < 0) return End.Retry(AppError.Offline)
            for (event in parser.feed(buffer, 0, read)) {
                entry(event)?.let { emit(it) }
            }
        }
    }

    private fun statusEnd(response: Response): End? {
        val status = response.code
        if (status == 200) {
            val type = response.header("Content-Type").orEmpty()
            return if (type.startsWith("text/event-stream")) null else End.Retry(AppError.Malformed("stream is $type"))
        }
        val retryAfter = response.header("Retry-After")?.trim()?.toLongOrNull()?.takeIf { it >= 0 }
        val error = HttpErrors.fromStatus(status, emptyList(), retryAfter) ?: AppError.Server(status)
        return when (error) {
            AppError.KeyRejected, AppError.NotFound -> End.Stop(error)
            is AppError.RateLimited -> End.Retry(error, retryAfter?.let { it * 1000 })
            else -> End.Retry(error)
        }
    }

    private fun failure(e: IOException, connected: Boolean): End = when (e) {
        is SSLException -> End.Retry(AppError.Tls)
        is UnknownHostException -> End.Retry(AppError.Offline)
        // On an open stream a timeout means nothing happened for idleTimeout. Before that it is a real failure.
        is InterruptedIOException -> if (connected) End.Idle else End.Retry(AppError.Timeout)
        else -> End.Retry(AppError.Offline)
    }

    private fun entry(event: SseEvent): StreamUpdate.Entry? {
        if (event.type != "message") return null
        val element = try {
            Json.parseToJsonElement(event.data)
        } catch (_: SerializationException) {
            return null
        }
        return when (val parsed = Wire.parse(ApiResult.Success(ApiResponse(200, element))) { Wire.logEntry(element) }) {
            is ApiResult.Success -> StreamUpdate.Entry(parsed.value, event.id)
            is ApiResult.Failure -> null
        }
    }

    /** 1 s, 2 s, 4 s and so on (or from the server's `retry`), capped, plus up to 50% jitter. */
    private fun backoff(failures: Int, serverBase: Long?): Long {
        val base = (serverBase ?: 1000L).coerceIn(250L, maxBackoff.toMillis())
        val exp = base shl (failures - 1).coerceIn(0, 16)
        val capped = exp.coerceAtMost(maxBackoff.toMillis())
        return capped + random.nextLong(0, capped / 2 + 1)
    }

    /** The last [capacity] event IDs, to drop replays. */
    private class RecentIds(private val capacity: Int) {
        private val order = ArrayDeque<String>()
        private val set = HashSet<String>()
        fun add(id: String): Boolean {
            if (!set.add(id)) return false
            order.addLast(id)
            if (order.size > capacity) set.remove(order.removeFirst())
            return true
        }
    }

    private companion object {
        const val DEDUP_WINDOW = 1000
        const val READ_CHUNK = 8 * 1024
    }
}
