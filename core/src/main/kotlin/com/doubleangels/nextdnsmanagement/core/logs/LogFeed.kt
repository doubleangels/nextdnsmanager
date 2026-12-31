package com.doubleangels.nextdnsmanagement.core.logs

import com.doubleangels.nextdnsmanagement.core.api.LogEntry
import com.doubleangels.nextdnsmanagement.core.api.LogQuery
import com.doubleangels.nextdnsmanagement.core.api.NextDnsApi
import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.net.ApiResult
import com.doubleangels.nextdnsmanagement.core.stream.StreamUpdate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The status filter. [wire] is the API's `status` value, null for every status. */
public enum class StatusFilter(public val wire: String?) {
    All(null),
    Blocked("blocked"),
    Allowed("allowed"),
    Default("default"),
    Relayed("relayed"),
    Error("error"),
}

/**
 * What the log list shows. [search] is a substring of the domain, [raw] asks
 * for every query, including the ones the dashboard folds together.
 */
public data class LogFilter(
    val search: String = "",
    val status: StatusFilter = StatusFilter.All,
    val device: String? = null,
    val raw: Boolean = false,
) {
    internal fun query(cursor: String?): LogQuery = LogQuery(
        search = search.trim().takeIf { it.isNotEmpty() },
        status = status.wire,
        device = device,
        raw = raw,
        limit = PAGE_SIZE,
        cursor = cursor,
    )

    /**
     * Whether a live entry belongs in the list. The stream takes no filters, so
     * they are applied here the way the API applies them to pages.
     */
    public fun matches(entry: LogEntry): Boolean {
        val needle = search.trim()
        if (needle.isNotEmpty() && !entry.domain.contains(needle, ignoreCase = true)) return false
        if (status.wire != null && entry.status != status.wire) return false
        if (device != null && entry.device?.id != device) return false
        return true
    }

    public val isDefault: Boolean get() = this == LogFilter()

    internal companion object {
        const val PAGE_SIZE = 100
    }
}

/** The live stream as the list header shows it. */
public sealed interface LiveState {
    public data object Off : LiveState
    public data object Connecting : LiveState
    public data object Connected : LiveState
    public data class Reconnecting(val attempt: Int, val delayMillis: Long, val cause: AppError) : LiveState
    public data class Stopped(val error: AppError) : LiveState
}

/** A log entry with a key that is stable for the life of the list, for list item keys. */
public data class LogItem(val key: Long, val entry: LogEntry)

public data class LogFeedState(
    val filter: LogFilter = LogFilter(),
    val items: List<LogItem> = emptyList(),
    /** True until the first page has arrived or failed. */
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val refreshing: Boolean = false,
    /** Set when the first page failed. The list keeps whatever it held. */
    val error: AppError? = null,
    /** Set when loading the next page failed. Scrolling to the end again retries. */
    val moreError: AppError? = null,
    val endReached: Boolean = false,
    val live: LiveState = LiveState.Off,
)

/**
 * The log list of one profile: pages from `GET /logs`, plus live entries from
 * the stream on top while [setLive] is on.
 *
 * Every refresh starts a new generation and results from an older one are
 * dropped, so a page that arrives late never mixes into a newer list (H2). The
 * stream resumes from the first page's stream ID, so nothing between the page
 * and the stream is missed or shown twice. The list holds at most
 * [maxItems] entries. Past that the oldest go, and paging stops, since the
 * cursor no longer lines up with the list.
 */
public class LogFeed(
    private val api: NextDnsApi,
    private val profile: ProfileId,
    private val scope: CoroutineScope,
    private val stream: (resumeFrom: String?) -> Flow<StreamUpdate>,
    private val maxItems: Int = MAX_ITEMS,
) {
    private val mutableState = MutableStateFlow(LogFeedState())
    public val state: StateFlow<LogFeedState> = mutableState.asStateFlow()

    private var generation = 0
    private var cursor: String? = null
    private var streamId: String? = null
    private var nextKey = 0L
    private var pageJob: Job? = null
    private var liveJob: Job? = null
    private var liveWanted = false

    /** Loads the first page. Call once after creating the feed. */
    public fun start(): Unit = reload(refreshing = false)

    public fun setFilter(filter: LogFilter) {
        if (filter == state.value.filter) return
        mutableState.update { LogFeedState(filter = filter, live = it.live) }
        reload(refreshing = false)
    }

    /** Pull to refresh: the list stays until the new first page replaces it. */
    public fun refresh(): Unit = reload(refreshing = true)

    public fun loadMore() {
        val current = state.value
        val next = cursor
        if (current.loading || current.loadingMore || current.endReached || next == null || pageJob?.isActive == true) return
        val gen = generation
        mutableState.update { it.copy(loadingMore = true, moreError = null) }
        pageJob = scope.launch {
            val result = api.logs(profile, current.filter.query(next))
            if (gen != generation) return@launch
            when (result) {
                is ApiResult.Success -> {
                    cursor = result.value.cursor
                    val added = result.value.entries.map(::item)
                    mutableState.update { s ->
                        s.copy(items = s.items + added, loadingMore = false, endReached = cursor == null)
                    }
                }
                is ApiResult.Failure -> mutableState.update { it.copy(loadingMore = false, moreError = result.error) }
            }
        }
    }

    /** Turns the live stream on or off. It is also switched off while the screen is not visible. */
    public fun setLive(on: Boolean) {
        liveWanted = on
        if (on) startLive() else stopLive(LiveState.Off)
    }

    /** Stops the stream without forgetting that it was wanted, for when the screen leaves. */
    public fun pause(): Unit = stopLive(if (liveWanted) LiveState.Connecting else LiveState.Off)

    /** Starts the stream again if it was on before [pause]. */
    public fun resume() {
        if (liveWanted) startLive()
    }

    public fun close() {
        generation++
        pageJob?.cancel()
        liveJob?.cancel()
    }

    private fun reload(refreshing: Boolean) {
        generation++
        val gen = generation
        pageJob?.cancel()
        liveJob?.cancel()
        liveJob = null
        cursor = null
        val filter = state.value.filter
        mutableState.update {
            it.copy(
                loading = !refreshing,
                refreshing = refreshing,
                error = null,
                moreError = null,
                loadingMore = false,
                live = if (liveWanted) LiveState.Connecting else LiveState.Off,
            )
        }
        pageJob = scope.launch {
            val result = api.logs(profile, filter.query(null))
            if (gen != generation) return@launch
            when (result) {
                is ApiResult.Success -> {
                    cursor = result.value.cursor
                    streamId = result.value.streamId
                    val items = result.value.entries.map(::item)
                    mutableState.update {
                        it.copy(items = items, loading = false, refreshing = false, endReached = cursor == null)
                    }
                }
                is ApiResult.Failure -> {
                    // Without a first page there is nothing to resume from: start live from now.
                    streamId = null
                    mutableState.update { it.copy(loading = false, refreshing = false, error = result.error) }
                }
            }
            if (liveWanted) startLive()
        }
    }

    private fun startLive() {
        if (liveJob?.isActive == true) return
        // The stream resumes from the first page, so it waits for it.
        if (state.value.loading || state.value.refreshing) return
        val gen = generation
        mutableState.update { it.copy(live = LiveState.Connecting) }
        liveJob = scope.launch {
            stream(streamId).collect { update ->
                if (gen != generation) return@collect
                when (update) {
                    StreamUpdate.Connected -> mutableState.update { it.copy(live = LiveState.Connected) }
                    is StreamUpdate.Entry -> {
                        update.id?.let { streamId = it }
                        if (state.value.filter.matches(update.entry)) prepend(item(update.entry))
                        mutableState.update { if (it.live != LiveState.Connected) it.copy(live = LiveState.Connected) else it }
                    }
                    is StreamUpdate.Reconnecting -> mutableState.update {
                        it.copy(live = LiveState.Reconnecting(update.attempt, update.delayMillis, update.cause))
                    }
                    is StreamUpdate.Stopped -> {
                        liveWanted = false
                        mutableState.update { it.copy(live = LiveState.Stopped(update.error)) }
                    }
                }
            }
        }
    }

    private fun stopLive(next: LiveState) {
        liveJob?.cancel()
        liveJob = null
        mutableState.update { it.copy(live = next) }
    }

    private fun prepend(item: LogItem) = mutableState.update { s ->
        val items = listOf(item) + s.items
        if (items.size <= maxItems) {
            s.copy(items = items)
        } else {
            cursor = null
            s.copy(items = items.take(maxItems), endReached = true)
        }
    }

    private fun item(entry: LogEntry) = LogItem(nextKey++, entry)

    public companion object {
        public const val MAX_ITEMS: Int = 2_000
    }
}
