package com.doubleangels.nextdnsmanagement.domains

import android.content.Context
import com.doubleangels.nextdnsmanagement.AppGraph
import com.doubleangels.nextdnsmanagement.alerts.Alerts
import com.doubleangels.nextdnsmanagement.core.alerts.TemporaryAllow
import com.doubleangels.nextdnsmanagement.core.api.ListKind
import com.doubleangels.nextdnsmanagement.core.api.NextDnsApi
import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.net.ApiResult
import com.doubleangels.nextdnsmanagement.core.validation.DomainName
import com.doubleangels.nextdnsmanagement.core.validation.Validation
import java.time.Duration
import java.time.Instant

/** What a quick domain action did, for the snackbar. */
sealed interface DomainOutcome {
    data class Added(val domain: String, val kind: ListKind) : DomainOutcome
    data class AlreadyListed(val domain: String, val kind: ListKind) : DomainOutcome
    data class AllowedFor(val domain: String, val minutes: Long) : DomainOutcome
    data class Watching(val domain: String, val on: Boolean) : DomainOutcome
    data class Failed(val error: AppError) : DomainOutcome
}

/** Block, allow, allow for a while and watch, shared by Logs and the Overview. */
class DomainOps(private val graph: AppGraph, private val context: Context) {

    suspend fun add(api: NextDnsApi, profile: ProfileId, kind: ListKind, domain: String): DomainOutcome {
        val parsed = DomainName.parse(domain)
        if (parsed !is Validation.Valid) return DomainOutcome.Failed(AppError.Invalid((parsed as Validation.Invalid).error))
        return when (val result = api.addEntry(profile, kind, parsed.value)) {
            is ApiResult.Success -> DomainOutcome.Added(domain, kind)
            is ApiResult.Failure -> {
                val error = result.error
                if (error is AppError.Rejected && error.isDuplicate) DomainOutcome.AlreadyListed(domain, kind) else DomainOutcome.Failed(error)
            }
        }
    }

    /**
     * Allows [domain] for [duration], then the background check removes it. A domain that
     * was on the allowlist already stays there: only entries this added are taken away.
     */
    suspend fun allowFor(api: NextDnsApi, profile: ProfileId, domain: String, duration: Duration = TEMPORARY): DomainOutcome {
        val account = graph.session.current?.account ?: return DomainOutcome.Failed(AppError.KeyRejected)
        val parsed = DomainName.parse(domain)
        if (parsed !is Validation.Valid) return DomainOutcome.Failed(AppError.Invalid((parsed as Validation.Invalid).error))
        val added = add(api, profile, ListKind.Allowlist, domain)
        if (added !is DomainOutcome.Added) return added
        val allow = TemporaryAllow(account, profile, parsed.value.ascii, Instant.now().plus(duration))
        graph.preferences.temporaryAllows += allow.encode()
        Alerts.sync(context, graph)
        Alerts.runOnce(context, duration, tag = allow.domain)
        return DomainOutcome.AllowedFor(domain, duration.toMinutes())
    }

    fun watched(domain: String): Boolean = domain.lowercase().trimEnd('.') in graph.preferences.watchedDomains

    fun toggleWatch(domain: String): DomainOutcome {
        val clean = domain.lowercase().trimEnd('.')
        val on = clean !in graph.preferences.watchedDomains
        graph.preferences.watchedDomains = if (on) graph.preferences.watchedDomains + clean else graph.preferences.watchedDomains - clean
        // The first check sets the starting point, so turning a watch on does not report old queries.
        if (on && graph.preferences.lastWatchCheck == 0L) graph.preferences.lastWatchCheck = Instant.now().toEpochMilli()
        Alerts.sync(context, graph)
        return DomainOutcome.Watching(domain, on)
    }

    companion object {
        val TEMPORARY: Duration = Duration.ofMinutes(15)
    }
}
