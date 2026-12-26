package com.doubleangels.nextdnsmanagement

import com.doubleangels.nextdnsmanagement.notifications.Notifier
import android.content.Context
import android.os.SystemClock
import com.doubleangels.nextdnsmanagement.core.api.ApiProfileDirectory
import com.doubleangels.nextdnsmanagement.core.api.CatalogApi
import com.doubleangels.nextdnsmanagement.core.api.Catalogs
import com.doubleangels.nextdnsmanagement.core.net.ApiClient
import com.doubleangels.nextdnsmanagement.core.session.LockTimeout
import com.doubleangels.nextdnsmanagement.core.session.MonotonicClock
import com.doubleangels.nextdnsmanagement.core.session.ProfileDirectory
import com.doubleangels.nextdnsmanagement.core.session.Profiles
import com.doubleangels.nextdnsmanagement.core.session.Session
import com.doubleangels.nextdnsmanagement.core.session.SessionState
import com.doubleangels.nextdnsmanagement.core.vault.MemoryVault
import com.doubleangels.nextdnsmanagement.core.shortcut.ShortcutRoutes
import com.doubleangels.nextdnsmanagement.core.vault.Vault
import com.doubleangels.nextdnsmanagement.core.vault.VaultResult
import com.doubleangels.nextdnsmanagement.platform.auth.DeviceAuth
import com.doubleangels.nextdnsmanagement.platform.locale.AppLocales
import com.doubleangels.nextdnsmanagement.platform.net.Connectivity
import com.doubleangels.nextdnsmanagement.platform.net.PrivateDns
import com.doubleangels.nextdnsmanagement.platform.prefs.AppPreferences
import com.doubleangels.nextdnsmanagement.platform.vault.Vaults
import com.doubleangels.nextdnsmanagement.diagnostics.Telemetry
import com.doubleangels.nextdnsmanagement.design.favicon.Favicons
import com.doubleangels.nextdnsmanagement.shortcuts.AppShortcuts
import com.doubleangels.nextdnsmanagement.widget.ProfileWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl

/**
 * Manual dependency injection. One instance per process, owned by [NextDnsApplication].
 * Device tests pass their own [directory] and [apiClient], so no test ever calls NextDNS.
 */
class AppGraph(
    context: Context,
    directory: ProfileDirectory? = null,
    apiClient: ApiClient? = null,
    /** Device tests replace the screen lock check, since managed devices have none. */
    canAuthenticate: (() -> Boolean)? = null,
) {
    private val appContext: Context = context.applicationContext
    val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val preferences: AppPreferences = AppPreferences(context)

    /** The last Overview of each profile, shown while the next one loads. */
    val overviewStore: com.doubleangels.nextdnsmanagement.overview.OverviewStore by lazy { com.doubleangels.nextdnsmanagement.overview.OverviewStore(appContext) }

    /** Quick domain actions shared by Logs and the Overview. */
    val domainOps: com.doubleangels.nextdnsmanagement.domains.DomainOps by lazy { com.doubleangels.nextdnsmanagement.domains.DomainOps(this, appContext) }
    val deviceAuth: DeviceAuth = DeviceAuth(context)
    val connectivity: Connectivity = Connectivity(context)
    val privateDns: PrivateDns = PrivateDns(context)
    val locales: AppLocales = AppLocales(context)
    val api: ApiClient = apiClient ?: ApiClient(
        baseUrl = "https://api.nextdns.io/".toHttpUrl(),
        userAgent = "NextDNSManager/${BuildConfig.VERSION_NAME}",
    )

    /** Service icons from NextDNS's favicon service (D7), on a client without the API key. */
    val favicons: Favicons = Favicons(context, "NextDNSManager/${BuildConfig.VERSION_NAME}")

    /** Public catalogs and tracker details, cached for the life of the process. */
    val catalogs: Catalogs = Catalogs(CatalogApi(this.api))

    /** The one vault of the process. The widget reads its profile index while the app is closed. */
    val vault: Vault = Vaults.create(context)

    val shortcuts: AppShortcuts = AppShortcuts(context)

    /** Crash reports (opt-in) and the local diagnostics export. */
    val telemetry: Telemetry = Telemetry(context, preferences) { knownValues() }

    val notifier: Notifier = Notifier(context)

    /** Conflated: a burst of index writes redraws the widget and checks the shortcuts once. */
    private val indexUpdates = Channel<Unit>(Channel.CONFLATED)

    val session: Session = Session(
        vault = vault,
        directory = directory ?: ApiProfileDirectory(api),
        preferences = preferences,
        clock = MonotonicClock { SystemClock.elapsedRealtime() },
        canAuthenticate = canAuthenticate ?: deviceAuth::canAuthenticate,
        scope = scope,
        io = Dispatchers.IO,
        sessionOnlyVault = MemoryVault::create,
        onIndexChanged = ::indexChanged,
    ).also { it.lockTimeout = preferences.lockTimeout }

    init {
        scope.launch {
            for (request in indexUpdates) {
                ProfileWidget.updateAll(appContext, this@AppGraph)
                withContext(Dispatchers.IO) { cleanUpShortcuts() }
            }
        }
        // The statistics widget belongs to the selected profile: on a switch it clears and reloads.
        scope.launch {
            session.state
                .map { ((it as? SessionState.Active)?.profiles as? Profiles.Ready)?.selected?.id }
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    preferences.statsTotal = -1L
                    preferences.statsBlocked = -1L
                    com.doubleangels.nextdnsmanagement.widget.StatsWidget.updateAll(appContext, this@AppGraph)
                    if (it != null && com.doubleangels.nextdnsmanagement.widget.StatsWidget.installed(appContext)) {
                        com.doubleangels.nextdnsmanagement.alerts.Alerts.runOnce(appContext, tag = "stats")
                    }
                }
        }
        // The widget marks the profile Private DNS uses, so it follows changes while the app runs.
        scope.launch {
            privateDns.readings.map { it.serverName }.distinctUntilChanged().drop(1).collect { updateWidgets() }
        }
    }

    fun updateWidgets() {
        indexUpdates.trySend(Unit)
    }

    private fun indexChanged() = updateWidgets()

    /** In session-only mode the index is in memory, so the file says nothing about the shortcuts. */
    private fun cleanUpShortcuts() {
        if (session.sessionOnly) return
        val view = (vault.readIndex() as? VaultResult.Ok)?.value ?: return
        shortcuts.cleanup(view, publishRecentShortcuts(view.appLock))
    }

    fun publishRecentShortcuts(appLock: Boolean = session.appLockEnabled): Boolean =
        ShortcutRoutes.mayPublishRecent(appLock, preferences.widgetShowsNames)

    /** While app lock is on, the widget shows profile names only if the user allows it (section 7.2). */
    fun setWidgetShowsNames(show: Boolean) {
        preferences.widgetShowsNames = show
        updateWidgets()
    }

    /**
     * True while the app's own authentication prompt is up. Confirming with a PIN
     * opens a system activity, which stops ours, and that must not count as leaving
     * the app: it would lock the app in the middle of turning app lock off.
     */
    var authenticating: Boolean = false

    fun setLockTimeout(timeout: LockTimeout) {
        preferences.lockTimeout = timeout
        session.lockTimeout = timeout
    }

    /** Names and IDs the scrubber removes from crash reports, read from the session at the time. */
    private fun knownValues(): List<String> {
        val active = session.state.value as? SessionState.Active ?: return emptyList()
        val profiles = (active.profiles as? Profiles.Ready)?.list.orEmpty().flatMap { listOf(it.id.value, it.name) }
        return profiles + active.accounts.flatMap { listOf(it.id.value, it.label) }
    }

    suspend fun signOutAndWipe() {
        telemetry.wipe()
        overviewStore.clear()
        preferences.clearAlerts()
        androidx.work.WorkManager.getInstance(appContext).cancelAllWork()
        notifier.cancelAll()
        session.signOutAndWipe()
        setLockTimeout(LockTimeout.Immediately)
    }
}
