package com.doubleangels.nextdnsmanagement.shell

import androidx.compose.runtime.staticCompositionLocalOf
import com.doubleangels.nextdnsmanagement.design.ThemeSettings
import com.doubleangels.nextdnsmanagement.core.alerts.SummaryFrequency
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.SpaceDashboard
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.FamilyRestroom
import androidx.compose.material.icons.outlined.SpaceDashboard
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.automirrored.outlined.PlaylistAddCheck
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.session.LockTimeout
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull

/** The top-level destinations. The outlined icon is shown, the filled one when selected. */
enum class TopLevel(@param:StringRes val label: Int, val icon: ImageVector, val selectedIcon: ImageVector) {
    /** The Dashboard. The name stays, since launcher shortcuts store it. */
    Overview(R.string.tab_dashboard, Icons.Outlined.SpaceDashboard, Icons.Filled.SpaceDashboard),
    Logs(R.string.tab_logs, Icons.AutoMirrored.Outlined.ReceiptLong, Icons.AutoMirrored.Filled.ReceiptLong),
    /** Protection: security, privacy, parental control and the two lists. */
    Lists(R.string.tab_protection, Icons.Outlined.Shield, Icons.Filled.Shield),
    /** Settings: the profile's setup and settings, then the app's own preferences. */
    AppSettings(R.string.tab_settings, Icons.Outlined.Tune, Icons.Filled.Tune),
}

/** The parts of a profile under the Profile destination (section 9.2). */
enum class ProfileSection(@param:StringRes val label: Int, @param:StringRes val description: Int, val icon: ImageVector) {
    Setup(R.string.section_setup, R.string.section_setup_body, Icons.Outlined.Dns),
    Security(R.string.section_security, R.string.section_security_body, Icons.Outlined.Security),
    Privacy(R.string.section_privacy, R.string.section_privacy_body, Icons.Outlined.VisibilityOff),
    ParentalControl(R.string.section_parental, R.string.section_parental_body, Icons.Outlined.FamilyRestroom),
    Settings(R.string.section_profile_settings, R.string.section_settings_body, Icons.Outlined.ManageAccounts),
    Blocklists(R.string.privacy_blocklists, R.string.section_blocklists_body, Icons.AutoMirrored.Outlined.PlaylistAddCheck),
    Denylist(R.string.lists_denylist, R.string.section_denylist_body, Icons.Outlined.Block),
    Allowlist(R.string.lists_allowlist, R.string.section_allowlist_body, Icons.Outlined.CheckCircle),
    ;

    /** The tab the section sits under: setup and profile settings under Settings, the rest under Protection. */
    val top: TopLevel get() = if (this == Setup || this == Settings) TopLevel.AppSettings else TopLevel.Lists
}

/** A screen on the back stack. [top] is the navigation item it belongs to. */
sealed interface Screen {
    val top: TopLevel

    data class Top(override val top: TopLevel) : Screen
    data object ManageAccounts : Screen { override val top: TopLevel = TopLevel.AppSettings }
    data object AddAccount : Screen { override val top: TopLevel = TopLevel.AppSettings }
    data class ReplaceKey(val account: AccountId) : Screen { override val top: TopLevel = TopLevel.AppSettings }
    data class Section(val section: ProfileSection) : Screen { override val top: TopLevel get() = section.top }

    /** One domain's traffic, rules and actions, opened from a query, a list entry or a chart row. */
    data class Domain(val domain: String) : Screen { override val top: TopLevel = TopLevel.Logs }

    /** One device's traffic, opened from the Dashboard or a query. */
    data class Device(val id: String, val name: String?) : Screen { override val top: TopLevel = TopLevel.Overview }

    /** The licenses of the fonts, map data and libraries the app ships. */
    data object Licenses : Screen { override val top: TopLevel = TopLevel.AppSettings }

    /** True for screens that show the selected profile, with the account and profile switchers. */
    val showsProfile: Boolean get() = (this is Top && top != TopLevel.AppSettings) || this is Section || this is Domain || this is Device

    /** The name a launcher shortcut stores (#604). Only profile screens have one. */
    val destination: String? get() = when (this) {
        is Top -> top.name.takeIf { showsProfile }
        is Section -> section.name
        else -> null
    }

    @get:StringRes
    val label: Int? get() = when (this) {
        is Top -> top.label
        is Section -> section.label
        else -> null
    }

    companion object {
        /** The profile screen a shortcut names, or null for anything else. The name is untrusted. */
        fun fromDestination(name: String): Screen? =
            topLevel(name)?.let(::Top)?.takeIf { it.showsProfile }
                ?: ProfileSection.entries.firstOrNull { it.name == name }?.let(::Section)

        /** Profile was its own destination before 6.0 merged it into Filtering. */
        private fun topLevel(name: String): TopLevel? =
            if (name == "Profile") TopLevel.Lists else TopLevel.entries.firstOrNull { it.name == name }

        /** A string form for the saved instance state. Account IDs are random and reveal nothing. */
        fun encode(screen: Screen): String = when (screen) {
            is Top -> "top:${screen.top.name}"
            ManageAccounts -> "manage"
            AddAccount -> "add"
            is ReplaceKey -> "replace:${screen.account.value}"
            is Section -> "section:${screen.section.name}"
            is Domain -> "domain:${screen.domain}"
            is Device -> "device:" + java.net.URLEncoder.encode(screen.id, "UTF-8") + "|" + java.net.URLEncoder.encode(screen.name.orEmpty(), "UTF-8")
            Licenses -> "licenses"
        }

        fun decode(text: String): Screen? = when {
            text.startsWith("top:") -> topLevel(text.removePrefix("top:"))?.let(::Top)
            text == "manage" -> ManageAccounts
            text == "add" -> AddAccount
            text.startsWith("section:") -> ProfileSection.entries.firstOrNull { it.name == text.removePrefix("section:") }?.let(::Section)
            text.startsWith("replace:") -> AccountId.parse(text.removePrefix("replace:")).valueOrNull()?.let(::ReplaceKey)
            text.startsWith("domain:") -> text.removePrefix("domain:").takeIf { it.isNotEmpty() && it.length <= 253 }?.let(::Domain)
            text.startsWith("device:") -> text.removePrefix("device:").split('|', limit = 2).let { parts ->
                val id = java.net.URLDecoder.decode(parts[0], "UTF-8")
                val name = parts.getOrNull(1)?.let { java.net.URLDecoder.decode(it, "UTF-8") }?.takeIf { it.isNotEmpty() }
                id.takeIf { it.isNotEmpty() }?.let { Device(it, name) }
            }
            text == "licenses" -> Licenses
            else -> null
        }
    }
}

/** App-level state the session does not hold: device settings and one-time notices. */
@Immutable
data class AppSettingsState(
    val appLock: Boolean,
    /** False when the device has no screen lock, so app lock cannot be turned on. */
    val canUseLock: Boolean,
    val timeout: LockTimeout,
    /** A tag from `AppLocales.SUPPORTED`, or null for the system language. */
    val language: String?,
    val languages: List<String>,
    /** Keys are kept in memory only (section 7.4). */
    val sessionOnly: Boolean = false,
    /** The one-time explainer for users of the legacy app (section 10.1). */
    val showUpgradeNotice: Boolean = false,
    /** While app lock is on, the widget shows profile names only when this is true (section 7.2). */
    val widgetShowsNames: Boolean = false,
    /** The launcher accepts pinned shortcuts. */
    val canPinShortcuts: Boolean = false,
    /** False for builds without a crash reporting project. */
    val crashReportsAvailable: Boolean = false,
    val crashReports: Boolean = false,
    /** The app may post local notifications. */
    val notifications: Boolean = false,
    val alerts: AlertSettings = AlertSettings(),
    val theme: ThemeSettings = ThemeSettings(),
    val behavior: BehaviorSettings = BehaviorSettings(),
)

/** How the app behaves: the tab it opens on and whether log rows swipe to Allow or Block. */
@Immutable
data class BehaviorSettings(
    val launchTab: TopLevel = TopLevel.Overview,
    /** Swipe a log row right to allow its domain, left to block it. Off by default. */
    val swipeTriage: Boolean = false,
)

/** The behavior settings, for screens that read them without the whole settings state. */
val LocalBehavior = staticCompositionLocalOf { BehaviorSettings() }

/** The background alerts. They read the API only while app lock is off, since the key stays sealed until unlock. */
data class AlertSettings(
    val summary: SummaryFrequency = SummaryFrequency.Off,
    val privateDns: Boolean = false,
    val watched: List<String> = emptyList(),
)

enum class KeyError { Format, Rejected, Network, Storage, AlreadyAdded, NoSharedProfiles }

/** What the shell asks of the activity. Screens stay free of Android services, so they can be previewed. */
interface ShellActions {
    fun unlock()
    fun signOutAndWipe()
    suspend fun addAccount(input: String): KeyError?
    suspend fun replaceKey(account: AccountId, input: String, force: Boolean): KeyError?
    suspend fun renameAccount(account: AccountId, label: String): Boolean
    fun removeAccount(account: AccountId)
    fun switchAccount(account: AccountId)
    fun dismissUpgradeNotice()
    fun selectProfile(id: ProfileId)
    fun refreshProfiles()
    fun setAppLock(enabled: Boolean)
    fun setLockTimeout(timeout: LockTimeout)
    fun setLanguage(tag: String?)
    fun lockNow()
    fun openUrl(url: String)
    fun setWidgetShowsNames(show: Boolean)

    /** Asks the launcher to pin [screen] of the selected profile. */
    fun pinShortcut(screen: Screen)

    /** Called when [screen] shows, for the launcher's recent shortcuts. */
    fun screenShown(screen: Screen)

    fun setCrashReports(enabled: Boolean)

    fun setAppearance(theme: ThemeSettings) {}

    fun setBehavior(behavior: BehaviorSettings) {}

    /** Builds the scrubbed diagnostics text and opens the share sheet. */
    fun shareDiagnostics()

    /** Asks for the notification permission, or opens the system settings once it was refused for good. */
    fun requestNotifications() {}

    fun setSummary(frequency: SummaryFrequency) {}
    fun setPrivateDnsAlert(enabled: Boolean) {}
    fun unwatch(domain: String) {}
}

@StringRes
fun LockTimeout.label(): Int = when (this) {
    LockTimeout.Immediately -> R.string.lock_timeout_immediately
    LockTimeout.After30Seconds -> R.string.lock_timeout_30s
    LockTimeout.After1Minute -> R.string.lock_timeout_1m
    LockTimeout.After5Minutes -> R.string.lock_timeout_5m
    LockTimeout.After15Minutes -> R.string.lock_timeout_15m
}
