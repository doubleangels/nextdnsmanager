package com.doubleangels.nextdnsmanagement.shell

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.session.LockTimeout

/** The top-level destinations. The outlined icon is shown, the filled one when selected. */
enum class TopLevel(@param:StringRes val label: Int, val icon: ImageVector, val selectedIcon: ImageVector) {
    Overview(R.string.tab_overview, Icons.Outlined.Insights, Icons.Filled.Insights),
    Logs(R.string.tab_logs, Icons.AutoMirrored.Outlined.ListAlt, Icons.AutoMirrored.Filled.ListAlt),
    Lists(R.string.tab_lists, Icons.Outlined.Shield, Icons.Filled.Shield),
    Profile(R.string.tab_profile, Icons.Outlined.Tune, Icons.Filled.Tune),
    AppSettings(R.string.nav_app_settings, Icons.Outlined.Settings, Icons.Filled.Settings),
}

@Immutable
data class AppSettingsState(
    val appLock: Boolean,
    /** False when the device has no screen lock, so app lock cannot be turned on. */
    val canUseLock: Boolean,
    val timeout: LockTimeout,
    /** A tag from `AppLocales.SUPPORTED`, or null for the system language. */
    val language: String?,
    val languages: List<String>,
)

enum class OnboardingError { Format, Rejected, Network, Storage }

/** What the shell asks of the activity. Screens stay free of Android services, so they can be previewed. */
interface ShellActions {
    fun unlock()
    fun signOutAndWipe()
    suspend fun addAccount(input: String): OnboardingError?
    fun selectProfile(id: ProfileId)
    fun refreshProfiles()
    fun setAppLock(enabled: Boolean)
    fun setLockTimeout(timeout: LockTimeout)
    fun setLanguage(tag: String?)
    fun lockNow()
    fun openUrl(url: String)
}

@StringRes
fun LockTimeout.label(): Int = when (this) {
    LockTimeout.Immediately -> R.string.lock_timeout_immediately
    LockTimeout.After30Seconds -> R.string.lock_timeout_30s
    LockTimeout.After1Minute -> R.string.lock_timeout_1m
    LockTimeout.After5Minutes -> R.string.lock_timeout_5m
    LockTimeout.After15Minutes -> R.string.lock_timeout_15m
}
