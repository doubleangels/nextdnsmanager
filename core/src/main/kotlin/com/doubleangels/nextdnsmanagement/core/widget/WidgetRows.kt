package com.doubleangels.nextdnsmanagement.core.widget

import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.Endpoints
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.setup.HostnameMatch
import com.doubleangels.nextdnsmanagement.core.setup.PrivateDnsStatus
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import com.doubleangels.nextdnsmanagement.core.vault.IndexView

/**
 * One row of the profile widget (#626). [name] is null while app lock hides
 * names, and the widget then shows "Profile [number]" (section 7.2).
 */
public data class WidgetRow(
    val account: AccountId,
    val profile: ProfileId,
    val number: Int,
    val name: String?,
    /** The DNS-over-TLS hostname a tap copies. */
    val hostname: String,
    /** True when Private DNS on this device points at this profile. */
    val inUse: Boolean,
)

public object WidgetRows {

    /**
     * The rows for [account], or for the first account in the index when it is
     * null or has no rows. [privateDnsHostname] is what Private DNS is set to.
     */
    public fun build(
        view: IndexView,
        account: AccountId?,
        privateDnsHostname: String?,
        showNamesWhenLocked: Boolean,
    ): List<WidgetRow> {
        val chosen = account?.takeIf { id -> view.index.any { it.account == id } } ?: view.index.firstOrNull()?.account ?: return emptyList()
        val hideNames = view.appLock && !showNamesWhenLocked
        return view.index.filter { it.account == chosen }.mapIndexedNotNull { i, entry ->
            val hostname = Endpoints.dotHostname(entry.profile).valueOrNull() ?: return@mapIndexedNotNull null
            WidgetRow(
                account = chosen,
                profile = entry.profile,
                number = i + 1,
                name = if (hideNames) null else entry.name,
                hostname = hostname,
                inUse = privateDnsHostname != null && PrivateDnsStatus.match(privateDnsHostname, entry.profile) == HostnameMatch.ThisProfile,
            )
        }
    }

    /**
     * Checks a tap from the widget against the index. The intent carrying it is
     * untrusted, so only a profile the index lists for that account gets a hostname.
     */
    public fun hostnameFor(view: IndexView, account: String?, profile: String?): String? {
        val entry = view.index.firstOrNull { it.account.value == account && it.profile.value == profile } ?: return null
        return Endpoints.dotHostname(entry.profile).valueOrNull()
    }
}
