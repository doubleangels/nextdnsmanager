package com.doubleangels.nextdnsmanagement.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.model.Role
import com.doubleangels.nextdnsmanagement.core.session.AccountSummary
import com.doubleangels.nextdnsmanagement.core.session.LockTimeout
import com.doubleangels.nextdnsmanagement.core.session.ProfileSummary
import com.doubleangels.nextdnsmanagement.core.session.Profiles
import com.doubleangels.nextdnsmanagement.core.session.SessionState
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import com.doubleangels.nextdnsmanagement.core.vault.VaultFailure
import com.doubleangels.nextdnsmanagement.design.AppTheme
import com.doubleangels.nextdnsmanagement.design.color.ContrastLevel
import com.doubleangels.nextdnsmanagement.platform.locale.AppLocales

private object NoActions : ShellActions {
    override fun unlock() = Unit
    override fun signOutAndWipe() = Unit
    override suspend fun addAccount(input: String): OnboardingError? = null
    override fun selectProfile(id: ProfileId) = Unit
    override fun refreshProfiles() = Unit
    override fun setAppLock(enabled: Boolean) = Unit
    override fun setLockTimeout(timeout: LockTimeout) = Unit
    override fun setLanguage(tag: String?) = Unit
    override fun lockNow() = Unit
    override fun openUrl(url: String) = Unit
}

private val account = AccountSummary(AccountId.parse("0123456789abcdef").valueOrNull()!!, "Home", "wxyz")
private val profile = ProfileSummary(ProfileId.parse("abc123").valueOrNull()!!, "Family", Role.Owner)
private val active = SessionState.Active(
    account = account,
    accounts = listOf(account),
    damaged = emptyList(),
    profiles = Profiles.Ready(listOf(profile, profile.copy(name = "Work")), profile),
)
private val settings = AppSettingsState(
    appLock = true,
    canUseLock = true,
    timeout = LockTimeout.After1Minute,
    language = null,
    languages = AppLocales.SUPPORTED,
)

/** The preview renderer has no activity, so it has no back dispatcher for `NavDisplay`. */
private val previewBackDispatcher = object : NavigationEventDispatcherOwner {
    override val navigationEventDispatcher = NavigationEventDispatcher()
}

@Composable
private fun Themed(dark: Boolean = false, content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides previewBackDispatcher) {
        AppTheme(darkTheme = dark, dynamicColor = false, contrast = ContrastLevel.Standard, reducedMotion = false, content = content)
    }

/** Compact width: a bottom navigation bar. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp")
@Composable
fun PhoneOverview() = Themed { MainShell(active, online = true, settings = settings, actions = NoActions) }

@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp")
@Composable
fun PhoneOffline() = Themed(dark = true) { MainShell(active, online = false, settings = settings, actions = NoActions) }

@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp")
@Composable
fun PhoneAppSettings() = Themed {
    MainShell(active, online = true, settings = settings, actions = NoActions, initial = TopLevel.AppSettings)
}

/** Expanded width: a navigation rail. */
@PreviewTest
@Preview(device = Devices.PIXEL_TABLET)
@Composable
fun TabletOverview() = Themed { MainShell(active, online = true, settings = settings, actions = NoActions) }

/** A foldable, unfolded. Folding it changes the window size without recreating the activity. */
@PreviewTest
@Preview(device = Devices.PIXEL_FOLD)
@Composable
fun FoldableUnfolded() = Themed(dark = true) {
    MainShell(active, online = true, settings = settings, actions = NoActions, initial = TopLevel.Logs)
}

@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp")
@Composable
fun Locked() = Themed { AppRoot(SessionState.Locked(canUnlock = true), true, settings, NoActions) }

@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp")
@Composable
fun LockedWithoutScreenLock() = Themed(dark = true) { AppRoot(SessionState.Locked(canUnlock = false), true, settings, NoActions) }

@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp")
@Composable
fun Onboarding() = Themed { AppRoot(SessionState.NoAccounts, true, settings, NoActions) }

@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp")
@Composable
fun StorageInvalidated() = Themed { AppRoot(SessionState.StorageUnavailable(VaultFailure.KeyInvalidated), true, settings, NoActions) }
