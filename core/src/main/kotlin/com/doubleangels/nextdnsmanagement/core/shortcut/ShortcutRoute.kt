package com.doubleangels.nextdnsmanagement.core.shortcut

import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import com.doubleangels.nextdnsmanagement.core.vault.IndexView

/**
 * A screen of a profile, as a launcher shortcut opens it (#604). [destination]
 * is the app's own screen name. The app checks it against the screens it has.
 */
public data class ShortcutRoute(val account: AccountId, val profile: ProfileId, val destination: String) {
    /** The shortcut ID. Account and profile IDs never contain `/`. */
    val id: String get() = "${account.value}/${profile.value}/$destination"
}

/** What to do with the shortcuts the launcher holds after the profile index changed. */
public data class ShortcutCleanup(
    /** Shortcuts whose account or profile is gone. */
    val disable: List<String>,
    /** Shortcuts whose profile was renamed, with the new name. */
    val renamed: Map<String, String>,
)

public object ShortcutRoutes {
    private val DESTINATION = Regex("[A-Za-z]{1,32}")

    /**
     * Parses a route from an intent. Every part is untrusted, so each is
     * validated and anything malformed gives null.
     */
    public fun parse(account: String?, profile: String?, destination: String?): ShortcutRoute? {
        if (destination == null || !DESTINATION.matches(destination)) return null
        val a = account?.let { AccountId.parse(it).valueOrNull() } ?: return null
        val p = profile?.let { ProfileId.parse(it).valueOrNull() } ?: return null
        return ShortcutRoute(a, p, destination)
    }

    public fun fromId(id: String): ShortcutRoute? {
        val parts = id.split('/')
        return if (parts.size == 3) parse(parts[0], parts[1], parts[2]) else null
    }

    /**
     * Compares the launcher's shortcuts, as ID and current label profile name,
     * with the index. IDs that are not routes are left alone.
     */
    public fun cleanup(shortcuts: Map<String, String?>, view: IndexView): ShortcutCleanup {
        val disable = mutableListOf<String>()
        val renamed = mutableMapOf<String, String>()
        for ((id, name) in shortcuts) {
            val route = fromId(id) ?: continue
            val entry = view.index.firstOrNull { it.account == route.account && it.profile == route.profile }
            when {
                entry == null -> disable += id
                entry.name != name -> renamed[id] = entry.name
            }
        }
        return ShortcutCleanup(disable, renamed)
    }

    /**
     * Recent screens are published as dynamic shortcuts only while their names
     * may show outside the app: always without app lock, and with it only if the
     * user allows names on the widget (section 7.2).
     */
    public fun mayPublishRecent(appLock: Boolean, showNamesWhenLocked: Boolean): Boolean = !appLock || showNamesWhenLocked
}
