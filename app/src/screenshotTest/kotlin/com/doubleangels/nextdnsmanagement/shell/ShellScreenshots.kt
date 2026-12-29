package com.doubleangels.nextdnsmanagement.shell

import com.doubleangels.nextdnsmanagement.design.ThemeSettings
import com.doubleangels.nextdnsmanagement.design.ThemeSeed
import com.doubleangels.nextdnsmanagement.lists.StoreLists
import com.doubleangels.nextdnsmanagement.shell.ProtectionHub
import com.doubleangels.nextdnsmanagement.logs.StoreLogs
import com.doubleangels.nextdnsmanagement.overview.StoreOverview
import com.doubleangels.nextdnsmanagement.profile.StoreParental
import com.doubleangels.nextdnsmanagement.profile.StorePrivacy
import com.doubleangels.nextdnsmanagement.profile.StoreSecurity
import com.doubleangels.nextdnsmanagement.profile.StoreSetup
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
    override fun setWidgetShowsNames(show: Boolean) = Unit
    override fun pinShortcut(screen: Screen) = Unit
    override fun screenShown(screen: Screen) = Unit
    override fun setCrashReports(enabled: Boolean) = Unit
    override fun shareDiagnostics() = Unit
    override fun unlock() = Unit
    override fun signOutAndWipe() = Unit
    override suspend fun addAccount(input: String): KeyError? = null
    override suspend fun replaceKey(account: AccountId, input: String, force: Boolean): KeyError? = null
    override suspend fun renameAccount(account: AccountId, label: String): Boolean = true
    override fun removeAccount(account: AccountId) = Unit
    override fun switchAccount(account: AccountId) = Unit
    override fun dismissUpgradeNotice() = Unit
    override fun selectProfile(id: ProfileId) = Unit
    override fun refreshProfiles() = Unit
    override fun setAppLock(enabled: Boolean) = Unit
    override fun setLockTimeout(timeout: LockTimeout) = Unit
    override fun setLanguage(tag: String?) = Unit
    override fun lockNow() = Unit
    override fun openUrl(url: String) = Unit
}

private val account = AccountSummary(AccountId.parse("0123456789abcdef").valueOrNull()!!, "Home", "wxyz")
private val second = AccountSummary(AccountId.parse("fedcba9876543210").valueOrNull()!!, "Parents", "k3y9")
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
    crashReportsAvailable = true,
)

/** The preview renderer has no activity, so it has no back dispatcher for `NavDisplay`. */
private val previewBackDispatcher = object : NavigationEventDispatcherOwner {
    override val navigationEventDispatcher = NavigationEventDispatcher()
}

@Composable
private fun Themed(dark: Boolean = false, pureBlack: Boolean = false, content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides previewBackDispatcher) {
        AppTheme(darkTheme = dark, dynamicColor = false, pureBlack = pureBlack, contrast = ContrastLevel.Standard, reducedMotion = false, content = content)
    }

/** Pure black for OLED: black canvas, cards a step lighter with a hairline edge. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp")
@Composable
fun PhonePureBlack() = Themed(dark = true, pureBlack = true) {
    CompositionLocalProvider(LocalDeviceUse provides { if (it == profile.id) DeviceUse.Working else null }) {
        MainShell(active, online = true, settings = settings, actions = NoActions, destination = storeDestination)
    }
}

/** App settings with dynamic colour off, so the palette picker shows. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=1500dp")
@Composable
fun PhoneAppSettingsPalette() = Themed {
    MainShell(
        active,
        online = true,
        settings = settings.copy(theme = ThemeSettings(dynamicColor = false, seed = ThemeSeed.ShieldEmerald)),
        actions = NoActions,
        initial = listOf(Screen.Top(TopLevel.Overview), Screen.Top(TopLevel.AppSettings)),
        destination = storeDestination,
    )
}

/** Compact width: a bottom navigation bar. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp")
@Composable
fun PhoneOverview() = Themed { MainShell(active, online = true, settings = settings, actions = NoActions, destination = storeDestination) }

@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp")
@Composable
fun PhoneOffline() = Themed(dark = true) { MainShell(active, online = false, settings = settings, actions = NoActions, destination = storeDestination) }

@PreviewTest
@Preview(device = "spec:width=411dp,height=1500dp")
@Composable
fun PhoneAppSettings() = Themed {
    MainShell(active, online = true, settings = settings, actions = NoActions, initial = listOf(Screen.Top(TopLevel.Overview), Screen.Top(TopLevel.AppSettings)), destination = storeDestination)
}

/** Expanded width: a navigation rail. */
@PreviewTest
@Preview(device = Devices.PIXEL_TABLET)
@Composable
fun TabletOverview() = Themed { MainShell(active, online = true, settings = settings, actions = NoActions, destination = storeDestination) }

/** A foldable, unfolded. Folding it changes the window size without recreating the activity. */
@PreviewTest
@Preview(device = Devices.PIXEL_FOLD)
@Composable
fun FoldableUnfolded() = Themed(dark = true) {
    MainShell(active, online = true, settings = settings, actions = NoActions, initial = listOf(Screen.Top(TopLevel.Overview), Screen.Top(TopLevel.Logs)), destination = storeDestination)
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

/** Two accounts: the account switcher shows. A viewer role shows the view-only banner. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp")
@Composable
fun ViewerWithTwoAccounts() = Themed {
    val viewer = profile.copy(name = "School", role = Role.Viewer)
    MainShell(
        active.copy(accounts = listOf(account, second), profiles = Profiles.Ready(listOf(viewer), viewer)),
        online = true,
        settings = settings,
        actions = NoActions,
        destination = storeDestination,
    )
}

@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp")
@Composable
fun ManageAccounts() = Themed {
    MainShell(
        active.copy(accounts = listOf(account, second), damaged = listOf(AccountId.parse("00000000deadbeef").valueOrNull()!!)),
        online = true,
        settings = settings,
        actions = NoActions,
        initial = listOf(Screen.Top(TopLevel.Overview), Screen.Top(TopLevel.AppSettings), Screen.ManageAccounts),
    )
}

@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp")
@Composable
fun Upgrade() = Themed { AppRoot(SessionState.NoAccounts, true, settings.copy(showUpgradeNotice = true), NoActions) }

@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp")
@Composable
fun OnboardingSessionOnly() = Themed(dark = true) { AppRoot(SessionState.NoAccounts, true, settings.copy(sessionOnly = true), NoActions) }

@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp")
@Composable
fun KeyRejected() = Themed {
    AppRoot(SessionState.KeyRejected(account, listOf(account, second), emptyList()), true, settings, NoActions)
}

/*
 * Store screenshots (M24). The real screens with sample data inside the shell, at sizes
 * Google Play accepts (no side more than twice the other). `scripts/store-screenshots.sh`
 * copies the references into fastlane/metadata/android/en-US/images.
 */
private val storeDestination: ProfileDestination = { screen, _, _, modifier ->
    when (screen) {
        is Screen.Top -> when (screen.top) {
            TopLevel.Overview -> StoreOverview(modifier)
            TopLevel.Logs -> StoreLogs(modifier)
            TopLevel.Lists -> ProtectionHub(onOpen = {}, modifier = modifier)
            else -> PlaceholderDestination(screen, account.id, profile, modifier)
        }
        is Screen.Section -> when (screen.section) {
            ProfileSection.Setup -> StoreSetup(modifier)
            ProfileSection.Security -> StoreSecurity(modifier)
            ProfileSection.Privacy -> StorePrivacy(modifier)
            ProfileSection.ParentalControl -> StoreParental(modifier)
            ProfileSection.Denylist -> StoreLists(modifier)
            else -> PlaceholderDestination(screen, account.id, profile, modifier)
        }
        else -> PlaceholderDestination(screen, account.id, profile, modifier)
    }
}

@Composable
private fun Store(dark: Boolean = false, vararg stack: Screen) = Themed(dark) {
    // The store shots show a phone that uses the selected profile.
    CompositionLocalProvider(LocalDeviceUse provides { if (it == profile.id) DeviceUse.Working else null }) {
        MainShell(active, online = true, settings = settings, actions = NoActions, initial = stack.toList(), destination = storeDestination)
    }
}

private const val STORE_PHONE = "spec:width=411dp,height=822dp,dpi=420"
private const val STORE_TABLET = "spec:width=1280dp,height=800dp,dpi=240"
private val OVERVIEW_SCREEN = Screen.Top(TopLevel.Overview)

@PreviewTest @Preview(device = STORE_PHONE) @Composable
fun Store1Overview() = Store(false, OVERVIEW_SCREEN)

@PreviewTest @Preview(device = STORE_PHONE) @Composable
fun Store2Logs() = Store(false, OVERVIEW_SCREEN, Screen.Top(TopLevel.Logs))

@PreviewTest @Preview(device = STORE_PHONE) @Composable
fun Store3Lists() = Store(true, OVERVIEW_SCREEN, Screen.Top(TopLevel.Lists), Screen.Section(ProfileSection.Denylist))

@PreviewTest @Preview(device = STORE_PHONE) @Composable
fun Store4Setup() = Store(false, OVERVIEW_SCREEN, Screen.Top(TopLevel.AppSettings), Screen.Section(ProfileSection.Setup))

@PreviewTest @Preview(device = STORE_PHONE) @Composable
fun Store5Security() = Store(false, OVERVIEW_SCREEN, Screen.Top(TopLevel.Lists), Screen.Section(ProfileSection.Security))

@PreviewTest @Preview(device = STORE_PHONE) @Composable
fun Store6Parental() = Store(true, OVERVIEW_SCREEN, Screen.Top(TopLevel.Lists), Screen.Section(ProfileSection.ParentalControl))

@PreviewTest @Preview(device = STORE_PHONE) @Composable
fun Store7Privacy() = Store(false, OVERVIEW_SCREEN, Screen.Top(TopLevel.Lists), Screen.Section(ProfileSection.Privacy))

@PreviewTest @Preview(device = STORE_PHONE) @Composable
fun Store8Accounts() = Themed {
    MainShell(
        active.copy(accounts = listOf(account, second)),
        online = true,
        settings = settings,
        actions = NoActions,
        initial = listOf(OVERVIEW_SCREEN, Screen.Top(TopLevel.AppSettings), Screen.ManageAccounts),
    )
}

@PreviewTest @Preview(device = STORE_TABLET) @Composable
fun StoreTablet1Overview() = Store(false, OVERVIEW_SCREEN)

@PreviewTest @Preview(device = STORE_TABLET) @Composable
fun StoreTablet2Setup() = Store(true, OVERVIEW_SCREEN, Screen.Top(TopLevel.Lists), Screen.Section(ProfileSection.Setup))

@PreviewTest @Preview(device = STORE_TABLET) @Composable
fun StoreTablet3Security() = Store(false, OVERVIEW_SCREEN, Screen.Top(TopLevel.Lists), Screen.Section(ProfileSection.Security))
