package com.doubleangels.nextdnsmanagement.logs

import com.doubleangels.nextdnsmanagement.domains.DomainOps
import com.doubleangels.nextdnsmanagement.core.logs.SavedFilters
import com.doubleangels.nextdnsmanagement.core.logs.SavedFilter
import com.doubleangels.nextdnsmanagement.domains.DomainOutcome
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.doubleangels.nextdnsmanagement.AppGraph
import com.doubleangels.nextdnsmanagement.core.analytics.Section
import com.doubleangels.nextdnsmanagement.core.api.AnalyticsMetric
import com.doubleangels.nextdnsmanagement.core.api.AnalyticsQuery
import com.doubleangels.nextdnsmanagement.core.api.AnalyticsRow
import com.doubleangels.nextdnsmanagement.core.api.ListKind
import com.doubleangels.nextdnsmanagement.core.api.NextDnsApi
import com.doubleangels.nextdnsmanagement.core.api.Tracker
import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.core.logs.LogFeed
import com.doubleangels.nextdnsmanagement.core.logs.LogFeedState
import com.doubleangels.nextdnsmanagement.core.logs.LogFilter
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.net.ApiResult
import com.doubleangels.nextdnsmanagement.core.session.SessionState
import com.doubleangels.nextdnsmanagement.core.stream.LogStream
import com.doubleangels.nextdnsmanagement.core.validation.DomainName
import com.doubleangels.nextdnsmanagement.core.validation.Validation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.OutputStream

/** A one-time message for the snackbar. [id] makes two equal messages distinct. */
sealed interface LogsMessage {
    val id: Long

    data class Added(override val id: Long, val domain: String, val kind: ListKind) : LogsMessage
    data class AlreadyListed(override val id: Long, val domain: String, val kind: ListKind) : LogsMessage
    data class Cleared(override val id: Long) : LogsMessage
    data class Saved(override val id: Long) : LogsMessage
    data class Domain(override val id: Long, val outcome: DomainOutcome) : LogsMessage
    data class Failed(override val id: Long, val error: AppError) : LogsMessage
}

data class LogsUiState(
    val feed: LogFeedState = LogFeedState(),
    /** The search text as typed. The feed gets it after a short pause. */
    val search: String = "",
    /** Devices seen in the last 30 days, for the device filter. */
    val devices: List<AnalyticsRow> = emptyList(),
    val absoluteTime: Boolean = false,
    val trackers: Map<String, Section<Tracker>> = emptyMap(),
    val downloading: Boolean = false,
    val message: LogsMessage? = null,
    /** Named filters, kept on this device across profiles. */
    val savedFilters: List<SavedFilter> = emptyList(),
    /** The latest searches, newest first. */
    val recentSearches: List<String> = emptyList(),
)

/**
 * Holds the logs of the selected profile for as long as the activity lives.
 * Like the Overview, it starts from nothing on another profile or account and
 * drops everything when the session leaves `Active` (section 7.4).
 */
class LogsViewModel(private val graph: AppGraph) : ViewModel() {

    private data class Key(val account: AccountId, val profile: ProfileId)

    private val mutableState = MutableStateFlow(
        LogsUiState(
            absoluteTime = graph.preferences.logsAbsoluteTime,
            savedFilters = SavedFilters.decode(graph.preferences.savedLogFilters),
            recentSearches = graph.preferences.recentLogSearches,
        ),
    )
    val state: StateFlow<LogsUiState> = mutableState.asStateFlow()

    private var key: Key? = null
    private var api: NextDnsApi? = null
    private var feed: LogFeed? = null
    private var feedJob: Job? = null
    private var searchJob: Job? = null
    private var messageIds = 0L

    init {
        viewModelScope.launch {
            graph.session.state.collect { if (it !is SessionState.Active) clear() }
        }
    }

    /** Shows [profile]. Called each time the screen starts, which also resumes the live stream. */
    fun show(profile: ProfileId) {
        val context = graph.session.current ?: return
        val next = Key(context.account, profile)
        if (next == key && feed != null) {
            feed?.resume()
            return
        }
        clear()
        key = next
        val onRejected = { graph.session.reportKeyRejected(context.account) }
        val api = NextDnsApi(graph.api, context.apiKey, onKeyRejected = onRejected).also { this.api = it }
        // The account's scope ends when the account stops being active, which stops the feed and stream too.
        val feed = LogFeed(api, profile, context.scope, stream = { from ->
            LogStream(graph.api, context.apiKey, profile, onRejected).updates(from)
        }).also { this.feed = it }
        feedJob = context.scope.launch { feed.state.collect { s -> mutableState.update { it.copy(feed = s) } } }
        feed.start()
        context.scope.launch {
            val query = AnalyticsQuery(from = "-30d")
            val devices = (api.analytics(profile, AnalyticsMetric.Devices, query) as? ApiResult.Success)?.value?.rows.orEmpty()
            if (key == next) mutableState.update { it.copy(devices = devices) }
        }
    }

    /** The screen left: the stream stops, and starts again on [show]. */
    fun hide() {
        feed?.pause()
    }

    fun setSearch(text: String) {
        mutableState.update { it.copy(search = text) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(SEARCH_DELAY_MS)
            setFilter { it.copy(search = text) }
            // A search that stays for a moment is worth offering again.
            delay(RECENT_DELAY_MS)
            remember(text)
        }
    }

    private fun remember(text: String) {
        val clean = text.trim()
        if (clean.length < 3) return
        val recent = (listOf(clean) + state.value.recentSearches.filterNot { it.equals(clean, ignoreCase = true) }).take(RECENT_MAX)
        graph.preferences.recentLogSearches = recent
        mutableState.update { it.copy(recentSearches = recent) }
    }

    fun clearRecentSearches() {
        graph.preferences.recentLogSearches = emptyList()
        mutableState.update { it.copy(recentSearches = emptyList()) }
    }

    fun setFilter(change: (LogFilter) -> LogFilter) {
        val feed = feed ?: return
        feed.setFilter(change(feed.state.value.filter))
    }

    /** Applies a saved filter, search text included. */
    fun applySaved(saved: SavedFilter) {
        searchJob?.cancel()
        mutableState.update { it.copy(search = saved.filter.search) }
        setFilter { saved.filter }
    }

    /** Saves the filter on screen as [name], replacing one with the same name. */
    fun saveFilter(name: String) {
        val trimmed = name.trim().take(40)
        if (trimmed.isEmpty()) return
        val current = (feed?.state?.value?.filter ?: return).copy(search = state.value.search)
        storeFilters(SavedFilters.upsert(state.value.savedFilters, SavedFilter(trimmed, current)))
    }

    fun deleteFilter(name: String) = storeFilters(state.value.savedFilters.filterNot { it.name == name })

    private fun storeFilters(filters: List<SavedFilter>) {
        graph.preferences.savedLogFilters = SavedFilters.encode(filters)
        mutableState.update { it.copy(savedFilters = filters) }
    }

    fun refresh() = feed?.refresh()

    fun loadMore() = feed?.loadMore()

    fun setLive(on: Boolean) = feed?.setLive(on)

    fun setAbsoluteTime(absolute: Boolean) {
        graph.preferences.logsAbsoluteTime = absolute
        mutableState.update { it.copy(absoluteTime = absolute) }
    }

    fun loadTracker(id: String) {
        val current = state.value.trackers[id]
        if (current != null && current !is Section.Failed) return
        mutableState.update { it.copy(trackers = it.trackers + (id to Section.Loading)) }
        val scope = graph.session.current?.scope ?: return
        scope.launch {
            val section = when (val result = graph.catalogs.tracker(id)) {
                is ApiResult.Success -> Section.Ready(result.value)
                is ApiResult.Failure -> Section.Failed(result.error)
            }
            mutableState.update { it.copy(trackers = it.trackers + (id to section)) }
        }
    }

    /** Adds [domain] to the allowlist or denylist of the profile. */
    fun addTo(kind: ListKind, domain: String) = domainAction { api, profile -> graph.domainOps.add(api, profile, kind, domain) }

    /** Allows [domain] for a while. The background check takes it off again. */
    fun allowFor(domain: String, duration: java.time.Duration = DomainOps.TEMPORARY) = domainAction { api, profile -> graph.domainOps.allowFor(api, profile, domain, duration) }

    /** Takes back a Block or Allow from the snackbar. */
    fun undo(domain: String, kind: ListKind) {
        val profile = key?.profile ?: return
        val api = api ?: return
        graph.session.current?.scope?.launch {
            val result = api.removeEntry(profile, kind, domain)
            if (result is ApiResult.Failure) post { LogsMessage.Failed(it, result.error) }
        }
    }

    fun toggleWatch(domain: String) {
        val outcome = graph.domainOps.toggleWatch(domain)
        post { LogsMessage.Domain(it, outcome) }
    }

    private fun domainAction(block: suspend (NextDnsApi, ProfileId) -> DomainOutcome) {
        val profile = key?.profile ?: return
        val api = api ?: return
        graph.session.current?.scope?.launch {
            when (val outcome = block(api, profile)) {
                is DomainOutcome.Added -> post { LogsMessage.Added(it, outcome.domain, outcome.kind) }
                is DomainOutcome.AlreadyListed -> post { LogsMessage.AlreadyListed(it, outcome.domain, outcome.kind) }
                is DomainOutcome.Failed -> post { LogsMessage.Failed(it, outcome.error) }
                else -> post { LogsMessage.Domain(it, outcome) }
            }
        }
    }

    /** Deletes every log of the profile. The caller has already confirmed, with authentication when app lock is on. */
    fun clearLogs() {
        val profile = key?.profile ?: return
        val api = api ?: return
        graph.session.current?.scope?.launch {
            when (val result = api.clearLogs(profile)) {
                is ApiResult.Success -> {
                    post { LogsMessage.Cleared(it) }
                    feed?.refresh()
                }
                is ApiResult.Failure -> post { LogsMessage.Failed(it, result.error) }
            }
        }
    }

    /**
     * Writes the CSV to the document the user picked in "Save as" (#712). If the
     * download fails, [discard] removes the half-written document.
     */
    fun download(open: () -> OutputStream?, discard: () -> Unit) {
        val profile = key?.profile ?: return
        val api = api ?: return
        if (state.value.downloading) return
        mutableState.update { it.copy(downloading = true) }
        graph.session.current?.scope?.launch {
            // Opening, writing and closing the document are disk work, so none of it runs on the main thread.
            val result = try {
                withContext(Dispatchers.IO) {
                    val stream = open()
                    if (stream == null) ApiResult.Failure(AppError.NotFound) else stream.use { api.downloadLogs(profile, it) }
                }
            } catch (_: java.io.IOException) {
                ApiResult.Failure(AppError.StorageUnavailable)
            } catch (_: SecurityException) {
                ApiResult.Failure(AppError.StorageUnavailable)
            } finally {
                mutableState.update { it.copy(downloading = false) }
            }
            when (result) {
                is ApiResult.Success -> post { LogsMessage.Saved(it) }
                is ApiResult.Failure -> {
                    withContext(Dispatchers.IO) { runCatching(discard) }
                    post { LogsMessage.Failed(it, result.error) }
                }
            }
        }
    }

    fun messageShown(id: Long) = mutableState.update { if (it.message?.id == id) it.copy(message = null) else it }

    private fun post(make: (Long) -> LogsMessage) = mutableState.update { it.copy(message = make(++messageIds)) }

    private fun clear() {
        feed?.close()
        feedJob?.cancel()
        searchJob?.cancel()
        feed = null
        api = null
        key = null
        mutableState.value = LogsUiState(
            absoluteTime = graph.preferences.logsAbsoluteTime,
            savedFilters = SavedFilters.decode(graph.preferences.savedLogFilters),
            recentSearches = graph.preferences.recentLogSearches,
        )
    }

    override fun onCleared() = clear()

    private companion object {
        const val SEARCH_DELAY_MS = 400L
        const val RECENT_DELAY_MS = 1_600L
        const val RECENT_MAX = 6
    }
}
