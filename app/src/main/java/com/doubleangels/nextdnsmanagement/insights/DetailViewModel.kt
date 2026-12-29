package com.doubleangels.nextdnsmanagement.insights

import androidx.lifecycle.ViewModel
import com.doubleangels.nextdnsmanagement.AppGraph
import com.doubleangels.nextdnsmanagement.core.analytics.Section
import com.doubleangels.nextdnsmanagement.core.api.AnalyticsMetric
import com.doubleangels.nextdnsmanagement.core.api.AnalyticsQuery
import com.doubleangels.nextdnsmanagement.core.api.AnalyticsRow
import com.doubleangels.nextdnsmanagement.core.api.ListKind
import com.doubleangels.nextdnsmanagement.core.api.LogEntry
import com.doubleangels.nextdnsmanagement.core.api.LogQuery
import com.doubleangels.nextdnsmanagement.core.api.NextDnsApi
import com.doubleangels.nextdnsmanagement.core.api.Tracker
import com.doubleangels.nextdnsmanagement.core.insights.Insight
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.net.ApiResult
import com.doubleangels.nextdnsmanagement.domains.DomainOps
import com.doubleangels.nextdnsmanagement.domains.DomainOutcome
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant

/** The list entry that covers a domain: the domain itself or one of its parents. */
data class Listing(val kind: ListKind, val entry: String, val active: Boolean)

/** A domain outcome for the snackbar. [id] makes two equal outcomes distinct. */
data class DetailMessage(val id: Long, val outcome: DomainOutcome)

data class DomainDetailState(
    val insight: Section<Insight> = Section.Loading,
    val recent: List<LogEntry> = emptyList(),
    val listings: Section<List<Listing>> = Section.Loading,
    val tracker: Section<Tracker>? = null,
    val message: DetailMessage? = null,
)

data class DeviceDetailState(
    val status: Section<List<AnalyticsRow>> = Section.Loading,
    val domains: Section<List<AnalyticsRow>> = Section.Loading,
    val blocked: Section<List<AnalyticsRow>> = Section.Loading,
    val protocols: Section<List<AnalyticsRow>> = Section.Loading,
    val insight: Section<Insight> = Section.Loading,
    val recent: List<LogEntry> = emptyList(),
    val model: String? = null,
    val message: DetailMessage? = null,
)

/**
 * Loads one detail screen: a domain or a device of the selected profile. The work runs in
 * the account's scope, so it stops when the account leaves, like every other screen.
 */
class DetailViewModel(private val graph: AppGraph, private val profile: ProfileId) : ViewModel() {

    private val domainState = MutableStateFlow(DomainDetailState())
    val domain: StateFlow<DomainDetailState> = domainState.asStateFlow()

    private val deviceState = MutableStateFlow(DeviceDetailState())
    val device: StateFlow<DeviceDetailState> = deviceState.asStateFlow()

    private var messageIds = 0L
    private var loadedDomain: String? = null

    private fun api(): NextDnsApi? {
        val context = graph.session.current ?: return null
        return NextDnsApi(graph.api, context.apiKey, onKeyRejected = { graph.session.reportKeyRejected(context.account) })
    }

    private fun launch(block: suspend () -> Unit) {
        graph.session.current?.scope?.launch { block() }
    }

    /** The domain's last week of queries, its subdomains included, and the list entries that cover it. */
    fun loadDomain(domain: String, force: Boolean = false) {
        if (!force && loadedDomain == domain && domainState.value.insight !is Section.Failed) return
        loadedDomain = domain
        val api = api() ?: return
        domainState.update { it.copy(insight = Section.Loading, listings = Section.Loading) }
        launch {
            coroutineScope {
                val logs = async { api.logs(profile, LogQuery(from = "-7d", search = domain, limit = SAMPLE)) }
                val deny = async { api.list(profile, ListKind.Denylist) }
                val allow = async { api.list(profile, ListKind.Allowlist) }
                when (val result = logs.await()) {
                    is ApiResult.Success -> {
                        // The search matches anywhere in a name, so keep the domain and its subdomains only.
                        val entries = result.value.entries.filter { it.domain == domain || it.domain.endsWith(".$domain") }
                        val insight = Insight.of(entries, Instant.now(), SAMPLE, exclude = domain)
                        domainState.update { it.copy(insight = Section.Ready(insight), recent = entries.take(RECENT)) }
                        entries.firstNotNullOfOrNull { it.tracker }?.let(::loadTracker)
                    }
                    is ApiResult.Failure -> domainState.update { it.copy(insight = Section.Failed(result.error)) }
                }
                val listings = listOf(ListKind.Denylist to deny.await(), ListKind.Allowlist to allow.await())
                val failure = listings.firstNotNullOfOrNull { (it.second as? ApiResult.Failure)?.error }
                domainState.update { state ->
                    state.copy(
                        listings = if (failure != null) Section.Failed(failure) else Section.Ready(
                            listings.flatMap { (kind, result) ->
                                (result as ApiResult.Success).value
                                    .filter { covers(it.domain, domain) }
                                    .map { Listing(kind, it.domain, it.active) }
                            },
                        ),
                    )
                }
            }
        }
    }

    private fun loadTracker(id: String) {
        domainState.update { it.copy(tracker = Section.Loading) }
        launch {
            val section = when (val result = graph.catalogs.tracker(id)) {
                is ApiResult.Success -> Section.Ready(result.value)
                is ApiResult.Failure -> Section.Failed(result.error)
            }
            domainState.update { it.copy(tracker = section) }
        }
    }

    /** A device's last week from analytics, and its latest queries from the logs. */
    fun loadDevice(id: String, force: Boolean = false) {
        if (!force && deviceState.value.status is Section.Ready) return
        val api = api() ?: return
        deviceState.value = DeviceDetailState(message = deviceState.value.message)
        val query = AnalyticsQuery(from = "-7d", device = id)
        launch {
            coroutineScope {
                val status = async { api.analytics(profile, AnalyticsMetric.Status, query) }
                val domains = async { api.analytics(profile, AnalyticsMetric.Domains, query.copy(limit = TOP)) }
                val blocked = async { api.analytics(profile, AnalyticsMetric.Domains, query.copy(status = "blocked", limit = TOP)) }
                val protocols = async { api.analytics(profile, AnalyticsMetric.Protocols, query) }
                val logs = async { api.logs(profile, LogQuery(from = "-1d", device = id, limit = SAMPLE)) }
                fun section(result: ApiResult<com.doubleangels.nextdnsmanagement.core.api.AnalyticsPage>) = when (result) {
                    is ApiResult.Success -> Section.Ready(result.value.rows)
                    is ApiResult.Failure -> Section.Failed(result.error)
                }
                deviceState.update { it.copy(status = section(status.await()), domains = section(domains.await()), blocked = section(blocked.await()), protocols = section(protocols.await())) }
                when (val result = logs.await()) {
                    is ApiResult.Success -> {
                        val entries = result.value.entries
                        deviceState.update {
                            it.copy(
                                insight = Section.Ready(Insight.of(entries, Instant.now(), SAMPLE)),
                                recent = entries.take(RECENT),
                                model = entries.firstNotNullOfOrNull { e -> e.device?.model },
                            )
                        }
                    }
                    is ApiResult.Failure -> deviceState.update { it.copy(insight = Section.Failed(result.error)) }
                }
            }
        }
    }

    fun addTo(kind: ListKind, domain: String) = act { api -> graph.domainOps.add(api, profile, kind, domain) }

    fun allowFor(domain: String, duration: Duration = DomainOps.TEMPORARY) = act { api -> graph.domainOps.allowFor(api, profile, domain, duration) }

    fun toggleWatch(domain: String) = post(graph.domainOps.toggleWatch(domain))

    /** Takes [entry] off its list, from the domain's "On your lists" card. */
    fun removeListing(listing: Listing) {
        val api = api() ?: return
        launch {
            when (val result = api.removeEntry(profile, listing.kind, listing.entry)) {
                is ApiResult.Success -> loadedDomain?.let { loadDomain(it, force = true) }
                is ApiResult.Failure -> post(DomainOutcome.Failed(result.error))
            }
        }
    }

    private fun act(block: suspend (NextDnsApi) -> DomainOutcome) {
        val api = api() ?: return
        launch {
            val outcome = block(api)
            post(outcome)
            // The lists changed, so "On your lists" follows.
            if (outcome is DomainOutcome.Added || outcome is DomainOutcome.AllowedFor) loadedDomain?.let { loadDomain(it, force = true) }
        }
    }

    private fun post(outcome: DomainOutcome) {
        val message = DetailMessage(++messageIds, outcome)
        domainState.update { it.copy(message = message) }
        deviceState.update { it.copy(message = message) }
    }

    fun messageShown(id: Long) {
        domainState.update { if (it.message?.id == id) it.copy(message = null) else it }
        deviceState.update { if (it.message?.id == id) it.copy(message = null) else it }
    }

    companion object {
        const val SAMPLE = 1000
        const val RECENT = 20
        const val TOP = 8

        /** True when a list entry for [entry] applies to [domain]: the same name or a parent of it. */
        fun covers(entry: String, domain: String): Boolean {
            val e = entry.lowercase().removePrefix("*.").trimEnd('.')
            val d = domain.lowercase().trimEnd('.')
            return d == e || d.endsWith(".$e")
        }
    }
}
