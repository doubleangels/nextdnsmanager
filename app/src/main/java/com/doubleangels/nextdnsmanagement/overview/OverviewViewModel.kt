package com.doubleangels.nextdnsmanagement.overview

import com.doubleangels.nextdnsmanagement.domains.DomainOps
import com.doubleangels.nextdnsmanagement.core.net.ApiResult
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import com.doubleangels.nextdnsmanagement.core.api.ListKind
import com.doubleangels.nextdnsmanagement.domains.DomainOutcome
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.doubleangels.nextdnsmanagement.AppGraph
import com.doubleangels.nextdnsmanagement.core.analytics.Overview
import com.doubleangels.nextdnsmanagement.core.analytics.OverviewFilter
import com.doubleangels.nextdnsmanagement.core.analytics.OverviewLoader
import com.doubleangels.nextdnsmanagement.core.analytics.Section
import com.doubleangels.nextdnsmanagement.core.analytics.TimeRange
import com.doubleangels.nextdnsmanagement.core.api.AnalyticsRow
import com.doubleangels.nextdnsmanagement.core.api.NextDnsApi
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.session.SessionState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The domains one blocking reason blocked, shown in a sheet over the Overview. */
data class ReasonDrillDown(val id: String, val name: String, val domains: Section<List<AnalyticsRow>> = Section.Loading)

data class OverviewUiState(
    val filter: OverviewFilter = OverviewFilter(),
    val overview: Overview = Overview.Loading,
    /** True while a pull to refresh runs. The old values stay on screen meanwhile. */
    val refreshing: Boolean = false,
    val reason: ReasonDrillDown? = null,
    /** Set while the numbers on screen are the saved ones from this time, until fresh ones load. */
    val cachedAt: Instant? = null,
    /** When the numbers on screen last finished loading. */
    val updatedAt: Instant? = null,
    val message: OverviewMessage? = null,
)

/** A snackbar for a quick domain action. */
data class OverviewMessage(val id: Long, val outcome: DomainOutcome)

/**
 * Holds the Overview of the selected profile. It lives as long as the activity,
 * so moving between destinations does not reload it. Data never crosses
 * profiles or accounts: a different profile starts from nothing, and leaving the
 * active state (lock, sign-out, rejected key) drops everything (section 7).
 */
class OverviewViewModel(private val graph: AppGraph) : ViewModel() {

    private data class Key(val account: AccountId, val profile: ProfileId)

    private val mutableState = MutableStateFlow(OverviewUiState())
    val state: StateFlow<OverviewUiState> = mutableState.asStateFlow()

    private var key: Key? = null
    private var loader: OverviewLoader? = null
    private var api: NextDnsApi? = null
    private var messages = 0L
    private var job: Job? = null
    private var reasonJob: Job? = null
    private var loadedAt = 0L

    init {
        viewModelScope.launch {
            graph.session.state.collect { if (it !is SessionState.Active) clear() }
        }
    }

    /** Shows [profile]. Called whenever the screen appears, so it only loads when needed. */
    fun show(profile: ProfileId) {
        val context = graph.session.current ?: return
        val next = Key(context.account, profile)
        if (next == key && loader != null) {
            if (SystemClock.elapsedRealtime() - loadedAt > STALE_AFTER_MS) load(keep = true)
            return
        }
        // The range and grouping carry over to the next profile. Devices belong to one profile, so that filter does not.
        val filter = state.value.filter.copy(device = null)
        clear()
        mutableState.value = OverviewUiState(filter = filter)
        key = next
        val api = NextDnsApi(graph.api, context.apiKey) { graph.session.reportKeyRejected(context.account) }
        this.api = api
        loader = OverviewLoader(api)
        // Saved numbers show at once for the default view, then the fresh ones replace them.
        val cached = if (filter == OverviewFilter()) graph.overviewStore.read(context.account, profile) else null
        if (cached != null) mutableState.update { it.copy(overview = cached.overview, cachedAt = cached.savedAt) }
        load(keep = cached != null)
    }

    fun refresh() {
        mutableState.update { it.copy(refreshing = true) }
        load(keep = true)
    }

    /** Reloads every section after a failure, keeping what loaded on screen meanwhile. */
    fun retry() = load(keep = true)

    fun setRange(range: TimeRange) = changeFilter { it.copy(range = range) }

    fun setDevice(device: String?) = changeFilter { it.copy(device = device) }

    fun setRoot(root: Boolean) = changeFilter { it.copy(root = root) }

    fun openReason(id: String, name: String) {
        val profile = key?.profile ?: return
        val loader = loader ?: return
        val filter = state.value.filter
        mutableState.update { it.copy(reason = ReasonDrillDown(id, name)) }
        reasonJob?.cancel()
        reasonJob = graph.session.current?.scope?.launch {
            val domains = loader.reasonDomains(profile, filter, id)
            mutableState.update { s -> if (s.reason?.id == id) s.copy(reason = s.reason.copy(domains = domains)) else s }
        }
    }

    fun closeReason() {
        reasonJob?.cancel()
        mutableState.update { it.copy(reason = null) }
    }

    private fun changeFilter(change: (OverviewFilter) -> OverviewFilter) {
        val filter = change(state.value.filter)
        if (filter == state.value.filter) return
        mutableState.update { it.copy(filter = filter, overview = Overview.Loading) }
        load(keep = false)
    }

    private fun load(keep: Boolean) {
        val profile = key?.profile ?: return
        val loader = loader ?: return
        // The account's scope ends when the account stops being active, which cancels this too.
        val scope = graph.session.current?.scope ?: return
        job?.cancel()
        val filter = state.value.filter
        val previous = state.value.overview.takeIf { keep }
        job = scope.launch {
            loader.load(profile, filter, previous).collect { overview ->
                mutableState.update { it.copy(overview = overview) }
            }
            loadedAt = SystemClock.elapsedRealtime()
            mutableState.update { it.copy(refreshing = false, cachedAt = null, updatedAt = Instant.now()) }
            saveCache(filter)
        }
    }

    /** Keeps the default view for next time. Not with app lock on: the lock is there to keep this data out of reach. */
    private fun saveCache(filter: OverviewFilter) {
        val key = key ?: return
        if (filter != OverviewFilter() || graph.session.appLockEnabled) return
        val overview = state.value.overview
        if (!overview.settled) return
        graph.scope.launch(Dispatchers.IO) { graph.overviewStore.write(key.account, key.profile, overview) }
    }

    fun addTo(kind: ListKind, domain: String) = domainAction { api, profile -> graph.domainOps.add(api, profile, kind, domain) }

    fun allowFor(domain: String, duration: java.time.Duration = DomainOps.TEMPORARY) = domainAction { api, profile -> graph.domainOps.allowFor(api, profile, domain, duration) }

    /** Takes an entry this screen just added off its list again. Only a failure is reported. */
    fun undo(added: DomainOutcome.Added) {
        val profile = key?.profile ?: return
        val api = api ?: return
        graph.session.current?.scope?.launch {
            val result = api.removeEntry(profile, added.kind, added.domain)
            if (result is ApiResult.Failure) post(DomainOutcome.Failed(result.error))
        }
    }

    fun toggleWatch(domain: String) = post(graph.domainOps.toggleWatch(domain))

    fun isWatched(domain: String): Boolean = graph.domainOps.watched(domain)

    fun messageShown(id: Long) = mutableState.update { if (it.message?.id == id) it.copy(message = null) else it }

    private fun domainAction(block: suspend (NextDnsApi, ProfileId) -> DomainOutcome) {
        val profile = key?.profile ?: return
        val api = api ?: return
        graph.session.current?.scope?.launch { post(block(api, profile)) }
    }

    private fun post(outcome: DomainOutcome) {
        messages++
        mutableState.update { it.copy(message = OverviewMessage(messages, outcome)) }
    }

    private fun clear() {
        job?.cancel()
        reasonJob?.cancel()
        key = null
        loader = null
        api = null
        loadedAt = 0L
        mutableState.value = OverviewUiState()
    }

    override fun onCleared() = clear()

    private companion object {
        /** Coming back to the Overview after this long reloads it, so edits made elsewhere show up. */
        const val STALE_AFTER_MS = 60_000L
    }
}
