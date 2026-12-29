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

    /** Whether the Overview's Top Domains card last showed blocked domains, so it reopens there. */
    public var overviewTopBlocked: Boolean
        get() = prefs.getBoolean(OVERVIEW_TOP_BLOCKED, false)
        set(value) = prefs.edit().putBoolean(OVERVIEW_TOP_BLOCKED, value).apply()

    /** Summary notification: Off, Daily or Weekly (`SummaryFrequency` names). */
    public var summaryFrequency: String?
        get() = prefs.getString(SUMMARY_FREQUENCY, null)
        set(value) = prefs.edit().putString(SUMMARY_FREQUENCY, value).apply()

    /** When the last summary was posted, in epoch milliseconds, or 0. */
    public var lastSummaryAt: Long
        get() = prefs.getLong(LAST_SUMMARY_AT, 0L)
        set(value) = prefs.edit().putLong(LAST_SUMMARY_AT, value).apply()

    /** Domains that post a notification when queried. */
    public var watchedDomains: Set<String>
        get() = prefs.getStringSet(WATCHED_DOMAINS, null).orEmpty().toSortedSet()
        set(value) = prefs.edit().putStringSet(WATCHED_DOMAINS, value.toSet()).apply()

    /** The newest log time already checked for watched domains, in epoch milliseconds, or 0. */
    public var lastWatchCheck: Long
        get() = prefs.getLong(LAST_WATCH_CHECK, 0L)
        set(value) = prefs.edit().putLong(LAST_WATCH_CHECK, value).apply()

    /** Notify when Private DNS stops using the selected profile. */
    public var privateDnsAlert: Boolean
        get() = prefs.getBoolean(PRIVATE_DNS_ALERT, false)
        set(value) = prefs.edit().putBoolean(PRIVATE_DNS_ALERT, value).apply()

    /** Whether Private DNS used the selected profile at the last check, so an alert fires once per change. */
    public var privateDnsWasOn: Boolean
        get() = prefs.getBoolean(PRIVATE_DNS_WAS_ON, false)
        set(value) = prefs.edit().putBoolean(PRIVATE_DNS_WAS_ON, value).apply()

    /** Domains allowed for a while, as `TemporaryAllow.encode` lines. */
    public var temporaryAllows: Set<String>
        get() = prefs.getStringSet(TEMPORARY_ALLOWS, null).orEmpty().toSet()
        set(value) = prefs.edit().putStringSet(TEMPORARY_ALLOWS, value.toSet()).apply()

    /** Named log filters, as `SavedFilters.encode` JSON. */
    public var savedLogFilters: String?
        get() = prefs.getString(SAVED_LOG_FILTERS, null)
        set(value) = prefs.edit().putString(SAVED_LOG_FILTERS, value).apply()

    /** The latest log searches, newest first, for the Logs bookmark menu. Kept on this device only. */
    public var recentLogSearches: List<String>
        get() = prefs.getString(RECENT_LOG_SEARCHES, null)?.split('\n')?.filter { it.isNotBlank() }.orEmpty()
        set(value) = prefs.edit().putString(RECENT_LOG_SEARCHES, value.joinToString("\n")).apply()

    /** Today's counts for the statistics widget: total, blocked and when they were read. -1 until first read. */
    public var statsTotal: Long
        get() = prefs.getLong(STATS_TOTAL, -1L)
        set(value) = prefs.edit().putLong(STATS_TOTAL, value).apply()

    public var statsBlocked: Long
        get() = prefs.getLong(STATS_BLOCKED, -1L)
        set(value) = prefs.edit().putLong(STATS_BLOCKED, value).apply()

    public var statsUpdatedAt: Long
        get() = prefs.getLong(STATS_UPDATED_AT, 0L)
        set(value) = prefs.edit().putLong(STATS_UPDATED_AT, value).apply()

    /** Forgets the alerts, saved filters and widget numbers, for sign out and wipe. */
    public fun clearAlerts() {
        prefs.edit().apply {
            listOf(
                SUMMARY_FREQUENCY, LAST_SUMMARY_AT, WATCHED_DOMAINS, LAST_WATCH_CHECK, PRIVATE_DNS_ALERT, PRIVATE_DNS_WAS_ON,
                TEMPORARY_ALLOWS, SAVED_LOG_FILTERS, STATS_TOTAL, STATS_BLOCKED, STATS_UPDATED_AT,
            ).forEach(::remove)
        }.apply()
    }

    /** Light, dark or system (`ThemeMode` names). Null follows the system. */
    public var themeMode: String?
        get() = prefs.getString(THEME_MODE, null)
        set(value) = prefs.edit().putString(THEME_MODE, value).apply()

    /** Colours come from the wallpaper (Material You) unless this is off. */
    public var dynamicColor: Boolean
        get() = prefs.getBoolean(DYNAMIC_COLOR, true)
        set(value) = prefs.edit().putBoolean(DYNAMIC_COLOR, value).apply()

    /** The fixed palette used while dynamic colour is off, by name. */
    public var themeSeed: String?
        get() = prefs.getString(THEME_SEED, null)
        set(value) = prefs.edit().putString(THEME_SEED, value).apply()

    /** The tab the app opens on, by name. */
    public var launchTab: String?
        get() = prefs.getString(LAUNCH_TAB, null)
        set(value) = prefs.edit().putString(LAUNCH_TAB, value).apply()

    /** Log rows swipe right to allow and left to block. */
    public var swipeTriage: Boolean
        get() = prefs.getBoolean(SWIPE_TRIAGE, false)
        set(value) = prefs.edit().putBoolean(SWIPE_TRIAGE, value).apply()

    /** Dark theme uses a pure black canvas, for OLED screens. */
    public var pureBlack: Boolean
        get() = prefs.getBoolean(PURE_BLACK, false)
        set(value) = prefs.edit().putBoolean(PURE_BLACK, value).apply()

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
        private const val THEME_MODE = "themeMode"
        private const val DYNAMIC_COLOR = "dynamicColor"
        private const val PURE_BLACK = "pureBlack"
        private const val THEME_SEED = "themeSeed"
        private const val LAUNCH_TAB = "launchTab"
        private const val SWIPE_TRIAGE = "swipeTriage"
        private const val NOTIFICATIONS_ASKED = "notificationsAsked"
        private const val OVERVIEW_TOP_BLOCKED = "overviewTopBlocked"
        private const val SUMMARY_FREQUENCY = "summaryFrequency"
        private const val LAST_SUMMARY_AT = "lastSummaryAt"
        private const val WATCHED_DOMAINS = "watchedDomains"
        private const val LAST_WATCH_CHECK = "lastWatchCheck"
        private const val PRIVATE_DNS_ALERT = "privateDnsAlert"
        private const val PRIVATE_DNS_WAS_ON = "privateDnsWasOn"
        private const val TEMPORARY_ALLOWS = "temporaryAllows"
        private const val SAVED_LOG_FILTERS = "savedLogFilters"
        private const val RECENT_LOG_SEARCHES = "recentLogSearches"
        private const val STATS_TOTAL = "statsTotal"
        private const val STATS_BLOCKED = "statsBlocked"
        private const val STATS_UPDATED_AT = "statsUpdatedAt"
    }
}
