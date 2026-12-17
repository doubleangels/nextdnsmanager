package com.doubleangels.nextdnsmanagement

import android.content.Context
import android.os.SystemClock
import com.doubleangels.nextdnsmanagement.core.api.ApiProfileDirectory
import com.doubleangels.nextdnsmanagement.core.api.CatalogApi
import com.doubleangels.nextdnsmanagement.core.api.Catalogs
import com.doubleangels.nextdnsmanagement.core.net.ApiClient
import com.doubleangels.nextdnsmanagement.core.session.LockTimeout
import com.doubleangels.nextdnsmanagement.core.session.MonotonicClock
import com.doubleangels.nextdnsmanagement.core.session.ProfileDirectory
import com.doubleangels.nextdnsmanagement.core.session.Session
import com.doubleangels.nextdnsmanagement.core.vault.MemoryVault
import com.doubleangels.nextdnsmanagement.platform.auth.DeviceAuth
import com.doubleangels.nextdnsmanagement.platform.locale.AppLocales
import com.doubleangels.nextdnsmanagement.platform.net.Connectivity
import com.doubleangels.nextdnsmanagement.platform.net.PrivateDns
import com.doubleangels.nextdnsmanagement.platform.prefs.AppPreferences
import com.doubleangels.nextdnsmanagement.platform.vault.Vaults
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.HttpUrl.Companion.toHttpUrl

/**
 * Manual dependency injection. One instance per process, owned by [NextDnsApplication].
 * Device tests pass their own [directory] and [apiClient], so no test ever calls NextDNS.
 */
class AppGraph(context: Context, directory: ProfileDirectory? = null, apiClient: ApiClient? = null) {
    val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val preferences: AppPreferences = AppPreferences(context)
    val deviceAuth: DeviceAuth = DeviceAuth(context)
    val connectivity: Connectivity = Connectivity(context)
    val privateDns: PrivateDns = PrivateDns(context)
    val locales: AppLocales = AppLocales(context)
    val api: ApiClient = apiClient ?: ApiClient(
        baseUrl = "https://api.nextdns.io/".toHttpUrl(),
        userAgent = "NextDNSManager/${BuildConfig.VERSION_NAME}",
    )

    /** Public catalogs and tracker details, cached for the life of the process. */
    val catalogs: Catalogs = Catalogs(CatalogApi(this.api))

    val session: Session = Session(
        vault = Vaults.create(context),
        directory = directory ?: ApiProfileDirectory(api),
        preferences = preferences,
        clock = MonotonicClock { SystemClock.elapsedRealtime() },
        canAuthenticate = deviceAuth::canAuthenticate,
        scope = scope,
        io = Dispatchers.IO,
        sessionOnlyVault = MemoryVault::create,
    ).also { it.lockTimeout = preferences.lockTimeout }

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

    suspend fun signOutAndWipe() {
        session.signOutAndWipe()
        setLockTimeout(LockTimeout.Immediately)
    }
}
