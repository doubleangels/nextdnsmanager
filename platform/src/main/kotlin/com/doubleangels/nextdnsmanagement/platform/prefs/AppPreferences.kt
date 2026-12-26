package com.doubleangels.nextdnsmanagement.platform.prefs

import android.content.Context
import android.content.SharedPreferences
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.session.LockTimeout
import com.doubleangels.nextdnsmanagement.core.session.SessionPreferences
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull

/**
 * Non-secret choices in a plain preferences file. Nothing here identifies the user:
 * account IDs are random and profile IDs mean nothing without the key, which lives
 * only in the vault. Values that fail to parse read as unset.
 */
public class AppPreferences(private val prefs: SharedPreferences) : SessionPreferences {

    public constructor(context: Context) : this(context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE))

    override fun activeAccount(): AccountId? =
        prefs.getString(ACTIVE_ACCOUNT, null)?.let { AccountId.parse(it).valueOrNull() }

    override fun setActiveAccount(id: AccountId?) {
        prefs.edit().apply { if (id == null) remove(ACTIVE_ACCOUNT) else putString(ACTIVE_ACCOUNT, id.value) }.apply()
    }

    override fun selectedProfile(account: AccountId): ProfileId? =
        prefs.getString(PROFILE_PREFIX + account.value, null)?.let { ProfileId.parse(it).valueOrNull() }

    override fun setSelectedProfile(account: AccountId, profile: ProfileId?) {
        val key = PROFILE_PREFIX + account.value
        prefs.edit().apply { if (profile == null) remove(key) else putString(key, profile.value) }.apply()
    }

    public var lockTimeout: LockTimeout
        get() = prefs.getString(LOCK_TIMEOUT, null)
            ?.let { name -> LockTimeout.entries.firstOrNull { it.name == name } }
            ?: LockTimeout.Immediately
        set(value) = prefs.edit().putString(LOCK_TIMEOUT, value.name).apply()

    /** True once the data of the legacy app has been removed (decision D2). */
    public var legacyDataRemoved: Boolean
        get() = prefs.getBoolean(LEGACY_REMOVED, false)
        set(value) = prefs.edit().putBoolean(LEGACY_REMOVED, value).apply()

    /** True until an upgrading user has read the one-time explainer (section 10.1). */
    public var showUpgradeNotice: Boolean
        get() = prefs.getBoolean(UPGRADE_NOTICE, false)
        set(value) = prefs.edit().putBoolean(UPGRADE_NOTICE, value).apply()

    /** The version code whose release notes were last shown, or 0 before the first check. */
    public var whatsNewSeen: Int
        get() = prefs.getInt(WHATS_NEW_SEEN, 0)
        set(value) = prefs.edit().putInt(WHATS_NEW_SEEN, value).apply()

    /** Logs show the time of day instead of "2 min ago". */
    public var logsAbsoluteTime: Boolean
        get() = prefs.getBoolean(LOGS_ABSOLUTE_TIME, false)
        set(value) = prefs.edit().putBoolean(LOGS_ABSOLUTE_TIME, value).apply()

    /** While app lock is on, the widget shows profile names only if this is set (section 7.2). */
    public var widgetShowsNames: Boolean
        get() = prefs.getBoolean(WIDGET_NAMES, false)
        set(value) = prefs.edit().putBoolean(WIDGET_NAMES, value).apply()

    /** The notification permission was asked for once already, so the app does not ask again by itself. */
    public var notificationsAsked: Boolean
        get() = prefs.getBoolean(NOTIFICATIONS_ASKED, false)
        set(value) = prefs.edit().putBoolean(NOTIFICATIONS_ASKED, value).apply()

    /** Crash reports are sent only after the user turns this on (section 7.1). */
    public var crashReports: Boolean
        get() = prefs.getBoolean(CRASH_REPORTS, false)
        set(value) = prefs.edit().putBoolean(CRASH_REPORTS, value).apply()

    /** Removes everything except the legacy marker, which stays true after a wipe. */
    override fun clear() {
        val legacy = legacyDataRemoved
        prefs.edit().clear().putBoolean(LEGACY_REMOVED, legacy).apply()
    }

    public companion object {
        public const val FILE_NAME: String = "app"
        private const val LOGS_ABSOLUTE_TIME = "logsAbsoluteTime"
        private const val ACTIVE_ACCOUNT = "activeAccount"
        private const val PROFILE_PREFIX = "profile."
        private const val LOCK_TIMEOUT = "lockTimeout"
        private const val LEGACY_REMOVED = "legacyRemoved"
        private const val UPGRADE_NOTICE = "upgradeNotice"
        private const val WHATS_NEW_SEEN = "whatsNewSeen"
        private const val WIDGET_NAMES = "widgetShowsNames"
        private const val CRASH_REPORTS = "crashReports"
        private const val NOTIFICATIONS_ASKED = "notificationsAsked"
    }
}
