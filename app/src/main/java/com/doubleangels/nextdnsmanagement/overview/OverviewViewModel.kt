package com.doubleangels.nextdnsmanagement.overview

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
)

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
        loader = OverviewLoader(api)
        load(keep = false)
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
            mutableState.update { it.copy(refreshing = false) }
        }
    }

    private fun clear() {
        job?.cancel()
        reasonJob?.cancel()
        key = null
        loader = null
        loadedAt = 0L
        mutableState.value = OverviewUiState()
    }

    override fun onCleared() = clear()

    private companion object {
        /** Coming back to the Overview after this long reloads it, so edits made elsewhere show up. */
        const val STALE_AFTER_MS = 60_000L
    }
}
