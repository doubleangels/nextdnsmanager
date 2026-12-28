package com.doubleangels.nextdnsmanagement

import com.doubleangels.nextdnsmanagement.shell.ProfileSection
import com.doubleangels.nextdnsmanagement.shell.TopLevel
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.model.Role
import com.doubleangels.nextdnsmanagement.core.session.AccountSummary
import com.doubleangels.nextdnsmanagement.core.session.LockTimeout
import com.doubleangels.nextdnsmanagement.core.session.ProfileSummary
import com.doubleangels.nextdnsmanagement.core.session.Profiles
import com.doubleangels.nextdnsmanagement.core.session.SessionState
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import com.doubleangels.nextdnsmanagement.design.AppTheme
import com.doubleangels.nextdnsmanagement.platform.locale.AppLocales
import com.doubleangels.nextdnsmanagement.shell.AppSettingsState
import com.doubleangels.nextdnsmanagement.shell.KeyError
import com.doubleangels.nextdnsmanagement.shell.MainShell
import com.doubleangels.nextdnsmanagement.shell.Screen
import com.doubleangels.nextdnsmanagement.shell.ShellActions
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Folding and unfolding (#682): the window goes from a phone to an unfolded
 * inner screen and back, and the open screen and its back stack stay.
 */
@RunWith(AndroidJUnit4::class)
class FoldTest {

    @get:Rule
    val rule = createComposeRule()

    private val profile = ProfileSummary(ProfileId.parse("abc123").valueOrNull()!!, "Family", Role.Owner)
    private val account = AccountSummary(AccountId.parse("0123456789abcdef").valueOrNull()!!, "Home", "wxyz")
    private val state = SessionState.Active(account, listOf(account), emptyList(), Profiles.Ready(listOf(profile), profile))
    private val settings = AppSettingsState(
        appLock = false,
        canUseLock = false,
        timeout = LockTimeout.Immediately,
        language = null,
        languages = AppLocales.SUPPORTED,
    )
    private val shown = mutableListOf<Screen>()

    private val actions = object : ShellActions {
        override fun setWidgetShowsNames(show: Boolean) = Unit
        override fun pinShortcut(screen: Screen) = Unit
        override fun screenShown(screen: Screen) {
            shown += screen
        }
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

    @Test
    fun foldingAndUnfoldingKeepsTheOpenScreen() {
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val folded = DpSize(411.dp, 891.dp)
        val unfolded = DpSize(841.dp, 900.dp)
        var size by mutableStateOf(folded)
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size)) {
                // Security, opened from the Protection hub.
                AppTheme {
                    MainShell(
                        state,
                        online = true,
                        settings = settings,
                        actions = actions,
                        initial = listOf(Screen.Top(TopLevel.Overview), Screen.Top(TopLevel.Lists), Screen.Section(ProfileSection.Security)),
                    )
                }
            }
        }
        rule.waitForIdle()
        val security = shown.last()

        for (next in listOf(unfolded, folded, unfolded)) {
            size = next
            rule.waitForIdle()
            assertEquals("Still on Security at $next", security, shown.last())
            // Folded, the section fills the screen. Unfolded, the hub sits beside it.
            // Previews draw each destination as a placeholder, so two of them means two panes.
            val panes = rule.onAllNodesWithText(context.getString(R.string.placeholder_title)).fetchSemanticsNodes().size
            assertEquals("Panes at $next", if (next == unfolded) 2 else 1, panes)
        }
    }
}
