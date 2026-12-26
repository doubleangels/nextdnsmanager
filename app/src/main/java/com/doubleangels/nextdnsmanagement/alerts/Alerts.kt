package com.doubleangels.nextdnsmanagement.alerts

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.doubleangels.nextdnsmanagement.AppGraph
import com.doubleangels.nextdnsmanagement.NextDnsApplication
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.core.alerts.StatusTotals
import com.doubleangels.nextdnsmanagement.core.alerts.SummaryFrequency
import com.doubleangels.nextdnsmanagement.core.alerts.TemporaryAllow
import com.doubleangels.nextdnsmanagement.core.alerts.Watch
import com.doubleangels.nextdnsmanagement.core.api.AnalyticsMetric
import com.doubleangels.nextdnsmanagement.core.api.AnalyticsQuery
import com.doubleangels.nextdnsmanagement.core.api.ListKind
import com.doubleangels.nextdnsmanagement.core.api.LogQuery
import com.doubleangels.nextdnsmanagement.core.api.NextDnsApi
import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.net.ApiResult
import com.doubleangels.nextdnsmanagement.core.session.Profiles
import com.doubleangels.nextdnsmanagement.core.session.SessionState
import com.doubleangels.nextdnsmanagement.core.setup.HostnameMatch
import com.doubleangels.nextdnsmanagement.core.setup.PrivateDnsStatus
import com.doubleangels.nextdnsmanagement.widget.StatsWidget
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.text.NumberFormat
import java.time.Duration
import java.time.Instant
import java.util.concurrent.TimeUnit

/**
 * Background checks, every 15 minutes while any of them is on: temporary allows
 * that ran out, watched domains, the Private DNS alert, the summary and the
 * statistics widget. Everything runs on this device. With app lock on, the key
 * stays sealed until the user unlocks, so the checks that need the API wait.
 */
class Alerts(private val graph: AppGraph, private val context: Context) {
    private val prefs get() = graph.preferences

    /** True when any check has work to do, so the periodic job should run. */
    fun anyOn(): Boolean =
        prefs.temporaryAllows.isNotEmpty() ||
            prefs.watchedDomains.isNotEmpty() ||
            prefs.privateDnsAlert ||
            SummaryFrequency.fromName(prefs.summaryFrequency) != SummaryFrequency.Off ||
            StatsWidget.installed(context)

    suspend fun run(now: Instant = Instant.now()) {
        checkPrivateDns()
        // Wait for the vault to load. A cold process started by WorkManager reads it now.
        val state = withTimeoutOrNull(STATE_TIMEOUT_MS) { graph.session.state.first { it !is SessionState.Initializing } } ?: return
        val active = state as? SessionState.Active ?: return
        val context = graph.session.current ?: return
        val profile = (active.profiles as? Profiles.Ready)?.selected?.id ?: prefs.selectedProfile(context.account) ?: return
        val api = NextDnsApi(graph.api, context.apiKey) { graph.session.reportKeyRejected(context.account) }
        expireAllows(api, context.account.value, now)
        checkWatched(api, profile, now)
        summarize(api, profile, now)
        refreshStats(api, profile, now)
    }

    /** Removes the allowlist entries whose time ran out. Ones for another account wait for it. */
    private suspend fun expireAllows(api: NextDnsApi, account: String, now: Instant) {
        val allows = prefs.temporaryAllows.mapNotNull { line -> TemporaryAllow.parse(line)?.let { line to it } }
        val done = mutableSetOf<String>()
        for ((line, allow) in allows) {
            if (!allow.expired(now) || allow.account.value != account) continue
            when (val result = api.removeEntry(allow.profile, ListKind.Allowlist, allow.domain)) {
                is ApiResult.Success -> {
                    done += line
                    graph.notifier.show(ALLOW_ID + allow.domain.hashCode(), context.getString(R.string.alert_allow_ended_title), context.getString(R.string.alert_allow_ended, allow.domain))
                }
                // Already gone: someone removed it by hand.
                is ApiResult.Failure -> if (result.error is AppError.NotFound) done += line
            }
        }
        // Unreadable lines are dropped too.
        val unreadable = prefs.temporaryAllows.filter { TemporaryAllow.parse(it) == null }
        if (done.isNotEmpty() || unreadable.isNotEmpty()) prefs.temporaryAllows = prefs.temporaryAllows - done - unreadable.toSet()
    }

    private suspend fun checkWatched(api: NextDnsApi, profile: ProfileId, now: Instant) {
        val watched = prefs.watchedDomains
        if (watched.isEmpty()) return
        // The first check only sets the starting point, so old queries do not alert.
        val since = prefs.lastWatchCheck.takeIf { it > 0 }?.let(Instant::ofEpochMilli) ?: run {
            prefs.lastWatchCheck = now.toEpochMilli()
            return
        }
        val from = maxOf(since, now.minus(Duration.ofDays(1)))
        val entries = watched.flatMap { domain ->
            when (val page = api.logs(profile, LogQuery(from = from.toString(), search = domain, limit = 100))) {
                is ApiResult.Success -> page.value.entries
                is ApiResult.Failure -> return
            }
        }
        val format = NumberFormat.getIntegerInstance()
        Watch.hits(entries, watched, since).forEach { hit ->
            val text = if (hit.devices.isEmpty()) {
                context.resources.getQuantityString(R.plurals.alert_watch_body, hit.count, format.format(hit.count))
            } else {
                context.resources.getQuantityString(R.plurals.alert_watch_body_devices, hit.count, format.format(hit.count), hit.devices.joinToString(", "))
            }
            graph.notifier.show(WATCH_ID + hit.domain.hashCode(), context.getString(R.string.alert_watch_title, hit.domain), text)
        }
        prefs.lastWatchCheck = (entries.maxOfOrNull { it.timestamp } ?: now).coerceAtLeast(since).toEpochMilli()
    }

    private suspend fun summarize(api: NextDnsApi, profile: ProfileId, now: Instant) {
        val frequency = SummaryFrequency.fromName(prefs.summaryFrequency)
        val last = prefs.lastSummaryAt.takeIf { it > 0 }?.let(Instant::ofEpochMilli)
        if (last == null && frequency != SummaryFrequency.Off) {
            // Start counting from when it was turned on.
            prefs.lastSummaryAt = now.toEpochMilli()
            return
        }
        if (!frequency.due(last, now)) return
        val rows = when (val r = api.analytics(profile, AnalyticsMetric.Status, AnalyticsQuery(from = frequency.apiFrom))) {
            is ApiResult.Success -> r.value.rows
            is ApiResult.Failure -> return
        }
        val totals = StatusTotals.of(rows)
        val format = NumberFormat.getIntegerInstance()
        val percent = NumberFormat.getPercentInstance().apply { maximumFractionDigits = 1 }
        val title = context.getString(if (frequency == SummaryFrequency.Daily) R.string.alert_summary_daily else R.string.alert_summary_weekly)
        val text = context.getString(
            R.string.alert_summary_body,
            format.format(totals.total),
            format.format(totals.blocked),
            totals.blockedShare?.let(percent::format) ?: "–",
        )
        graph.notifier.show(SUMMARY_ID, title, text)
        prefs.lastSummaryAt = now.toEpochMilli()
    }

    private suspend fun refreshStats(api: NextDnsApi, profile: ProfileId, now: Instant) {
        if (!StatsWidget.installed(context)) return
        val rows = when (val r = api.analytics(profile, AnalyticsMetric.Status, AnalyticsQuery(from = "-24h"))) {
            is ApiResult.Success -> r.value.rows
            is ApiResult.Failure -> return
        }
        val totals = StatusTotals.of(rows)
        prefs.statsTotal = totals.total
        prefs.statsBlocked = totals.blocked
        prefs.statsUpdatedAt = now.toEpochMilli()
        StatsWidget.updateAll(context, graph)
    }

    /** Reads Private DNS without the key, so it works with app lock on too. Alerts once per change. */
    private fun checkPrivateDns() {
        if (!prefs.privateDnsAlert) return
        val account = prefs.activeAccount() ?: return
        val profile = prefs.selectedProfile(account) ?: return
        val r = graph.privateDns.current()
        val status = PrivateDnsStatus.classify(r.connected, r.serverName, r.active, r.validated, profile)
        if (status == PrivateDnsStatus.NoNetwork) return
        val on = status is PrivateDnsStatus.Hostname && status.match == HostnameMatch.ThisProfile && status.working
        if (prefs.privateDnsWasOn && !on) {
            val reason = when {
                status is PrivateDnsStatus.Hostname && status.match == HostnameMatch.OtherProfile -> R.string.alert_dns_other
                status is PrivateDnsStatus.Hostname && status.match == HostnameMatch.ThisProfile -> R.string.alert_dns_failing
                status is PrivateDnsStatus.Hostname -> R.string.alert_dns_elsewhere
                else -> R.string.alert_dns_off
            }
            graph.notifier.show(DNS_ID, context.getString(R.string.alert_dns_title), context.getString(reason))
        }
        prefs.privateDnsWasOn = on
    }

    companion object {
        private const val STATE_TIMEOUT_MS = 10_000L
        private const val SUMMARY_ID = 100
        private const val DNS_ID = 101
        private const val WATCH_ID = 1_000
        private const val ALLOW_ID = 2_000
        private const val PERIODIC = "alerts"
        private const val EXPIRY = "allow-expiry"

        /** Starts or stops the periodic check to match the settings. Safe to call often. */
        fun sync(context: Context, graph: AppGraph) {
            val work = WorkManager.getInstance(context)
            if (Alerts(graph, context).anyOn()) {
                val request = PeriodicWorkRequestBuilder<AlertsWorker>(15, TimeUnit.MINUTES).build()
                work.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
            } else {
                work.cancelUniqueWork(PERIODIC)
            }
        }

        /** Runs the checks once, now or after [delay], on any network. Used when a temporary allow ends. */
        fun runOnce(context: Context, delay: Duration = Duration.ZERO, tag: String = "now") {
            val request = OneTimeWorkRequestBuilder<AlertsWorker>()
                .setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork("$EXPIRY-$tag", ExistingWorkPolicy.REPLACE, request)
        }
    }
}

class AlertsWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as NextDnsApplication
        runCatching { Alerts(app.graph, applicationContext).run() }
        return Result.success()
    }
}
