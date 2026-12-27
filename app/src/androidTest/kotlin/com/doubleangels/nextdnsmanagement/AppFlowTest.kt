package com.doubleangels.nextdnsmanagement

import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.hasScrollToKeyAction
import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.doubleangels.nextdnsmanagement.accounts.KEY_FIELD_TAG
import com.doubleangels.nextdnsmanagement.core.session.SessionState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The whole app on a device: real activity, real Keystore vault, real session,
 * with [FakeDirectory] in place of the API. Each test starts signed out.
 */
@RunWith(AndroidJUnit4::class)
class AppFlowTest {

    @get:Rule
    val rule = createEmptyComposeRule()

    private val app: NextDnsApplication get() = ApplicationProvider.getApplicationContext()
    private var scenario: ActivityScenario<MainActivity>? = null

    private fun str(@StringRes id: Int, vararg args: Any): String = app.getString(id, *args)

    @Before
    fun signedOut() = runBlocking {
        FakeDirectory.revoked.clear()
        app.graph.session.state.first { it !is SessionState.Initializing }
        app.graph.signOutAndWipe()
        app.graph.preferences.showUpgradeNotice = false
        // No permission dialog over the screen under test.
        app.graph.preferences.notificationsAsked = true
    }

    @After
    fun close() {
        scenario?.close()
    }

    private fun launch() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun waitForText(text: String, substring: Boolean = false) = waitOrDump("text \"$text\" to show") {
        rule.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitForNoText(text: String) = waitOrDump("text \"$text\" to go") {
        rule.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty()
    }

    /** On a timeout, fails with the session state and every window's semantics tree, since CI has no screenshots. */
    private fun waitOrDump(what: String, condition: () -> Boolean) {
        try {
            rule.waitUntil(TIMEOUT, condition)
        } catch (e: ComposeTimeoutException) {
            val roots = rule.onAllNodes(isRoot())
            val trees = (0 until roots.fetchSemanticsNodes().size).joinToString("\n") { roots[it].printToString() }
            throw AssertionError("Waited for $what. Session: ${app.graph.session.state.value}\n$trees", e)
        }
    }

    /** Scrolls the node into view first: the large top bar leaves less of each screen visible. */
    private fun click(text: String) {
        val node = rule.onNode(hasText(text) and hasClickAction())
        runCatching { node.performScrollTo() }
        node.performClick()
    }

    private fun enterKey(key: String, submit: String) {
        rule.onNodeWithTag(KEY_FIELD_TAG).performTextClearance()
        rule.onNodeWithTag(KEY_FIELD_TAG).performTextInput(key)
        click(submit)
    }

    private fun signIn(key: String = FakeDirectory.OWNER) {
        waitForText(str(R.string.onboarding_title))
        enterKey(key, str(R.string.onboarding_continue))
        waitForText(str(R.string.overview_queries_over_time))
    }

    private fun openManageAccounts() {
        click(str(R.string.nav_app_settings))
        click(str(R.string.accounts_manage))
        waitForText(str(R.string.accounts_add))
    }

    @Test
    fun aSharedLinkWaitsForSignInThenOffersItsDomains() {
        val share = Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)
            .setAction(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "Look https://ads.cdn.example.com/banner.js")
        scenario = ActivityScenario.launch(share)
        signIn()
        waitForText(str(R.string.share_title))
        waitForText("cdn.example.com")
        click("example.com")
        // The fake API is offline, so adding fails and says why.
        click(str(R.string.share_block))
        waitForNoText(str(R.string.share_block))
        waitForText(str(R.string.error_offline))
        click(str(R.string.done))
        waitForNoText(str(R.string.share_title))
    }

    @Test
    fun upgradingUsersSeeTheExplainerOnce() {
        app.graph.preferences.showUpgradeNotice = true
        launch()
        waitForText(str(R.string.upgrade_title))
        click(str(R.string.upgrade_continue))
        waitForText(str(R.string.onboarding_title))
        scenario?.recreate()
        waitForText(str(R.string.onboarding_title))
    }

    @Test
    fun signInValidatesTheKeyBeforeStoringIt() {
        launch()
        waitForText(str(R.string.onboarding_title))
        enterKey("short", str(R.string.onboarding_continue))
        waitForText(str(R.string.onboarding_key_format))
        enterKey(FakeDirectory.REJECTED, str(R.string.onboarding_continue))
        waitForText(str(R.string.onboarding_invalid_key))
        enterKey(FakeDirectory.OWNER, str(R.string.onboarding_continue))
        waitForText(str(R.string.overview_queries_over_time))
        waitForText("Home")
    }

    @Test
    fun navigatesBackToOverviewAndKeepsTheDestinationAcrossRecreation() {
        launch()
        signIn()
        click(str(R.string.tab_logs))
        rule.onNode(hasText(str(R.string.tab_logs)) and hasClickAction()).assertIsSelected()
        scenario?.recreate()
        waitForText(str(R.string.logs_search))
        rule.onNode(hasText(str(R.string.tab_logs)) and hasClickAction()).assertIsSelected()
        scenario?.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        rule.onNode(hasText(str(R.string.tab_overview)) and hasClickAction()).assertIsSelected()
    }

    @Test
    fun overviewSectionsFailOnTheirOwnAndOfferARetry() {
        launch()
        signIn()
        // The test API is unreachable, so every section fails as offline. One banner above the
        // headline then holds the error and a single Retry All, and the sections stay quiet.
        scrollOverviewTo("headline")
        waitForText(str(R.string.error_offline))
        assertTrue(rule.onAllNodesWithText(str(R.string.retry_all)).fetchSemanticsNodes().isNotEmpty())
        assertTrue(rule.onAllNodesWithText(str(R.string.retry)).fetchSemanticsNodes().isEmpty())
        // Filters stay usable while sections fail.
        scrollOverviewTo("filters")
        rule.onNodeWithContentDescription(str(R.string.overview_filters)).performClick()
        click(str(R.string.overview_group_root))
        // The chip for the active filter shows too, so match the switch in the sheet.
        rule.onNode(hasText(str(R.string.overview_group_root), substring = true) and isToggleable()).assertIsOn()
        scenario?.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        // The grouping now shows as a chip that clears it.
        rule.onNodeWithContentDescription(str(R.string.overview_group_off)).assertExists()
        click(str(R.string.range_day))
        rule.onNode(hasText(str(R.string.range_day)) and hasClickAction()).assertIsSelected()
        scrollOverviewTo("headline")
        waitForText(str(R.string.error_offline))
    }

    /** Scrolls the Overview grid to the item with [key]. Lazy items off screen are not composed. */
    private fun scrollOverviewTo(key: String) {
        rule.onNode(hasScrollToKeyAction()).performScrollToKey(key)
        rule.waitForIdle()
    }

    @Test
    fun logsShowTheFailureAndKeepTheirFiltersAndMenu() {
        launch()
        signIn()
        click(str(R.string.tab_logs))
        // The test API is unreachable, so the first page fails as offline with a retry.
        waitForText(str(R.string.error_offline))
        assertTrue(rule.onAllNodesWithText(str(R.string.retry)).fetchSemanticsNodes().isNotEmpty())
        click(str(R.string.logs_status_named, str(R.string.logs_filter_all)))
        click(str(R.string.status_blocked))
        waitForText(str(R.string.logs_status_named, str(R.string.status_blocked)))
        click(str(R.string.retry))
        waitForText(str(R.string.error_offline))
        rule.onNodeWithContentDescription(str(R.string.logs_more_options)).performClick()
        waitForText(str(R.string.logs_download))
        waitForText(str(R.string.logs_time_absolute))
    }

    @Test
    fun listsFailOfflineAndTheProfileHubOpensSections() {
        launch()
        signIn()
        click(str(R.string.tab_filtering))
        // Both lists fail as offline, so adding is not possible yet.
        waitForText(str(R.string.error_offline))
        // The profile's settings are the last tab of Filtering.
        click(str(R.string.tab_profile))
        click(str(R.string.section_security))
        rule.onNode(hasText(str(R.string.tab_filtering)) and hasClickAction()).assertIsSelected()
        scenario?.recreate()
        waitForText(str(R.string.section_security))
        scenario?.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        waitForText(str(R.string.section_privacy_body))
        // Setup fails offline like the others, with a retry.
        click(str(R.string.section_setup))
        waitForText(str(R.string.error_offline))
        waitForText(str(R.string.retry))
        scenario?.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        click(str(R.string.section_settings))
        waitForText(str(R.string.error_offline))
    }

    @Test
    fun addsSwitchesRenamesAndRemovesAccounts() {
        launch()
        signIn()
        openManageAccounts()
        click(str(R.string.accounts_add))
        enterKey(FakeDirectory.SECOND, str(R.string.accounts_add))
        // The new account is active, named after its first profile, and the switcher appears.
        waitForText("Work")
        rule.onNodeWithContentDescription(str(R.string.accounts_switch)).performClick()
        click("Home")
        // The first account is active again, with its own profiles.
        waitForNoText("Work")
        waitForText("Home")
        openManageAccounts()

        rule.onNodeWithContentDescription(str(R.string.accounts_more, "Home")).performClick()
        click(str(R.string.accounts_rename))
        rule.onNode(hasSetTextAction()).performTextClearance()
        rule.onNode(hasSetTextAction()).performTextInput("Family")
        click(str(R.string.save))
        waitForText("Family")

        rule.onNodeWithContentDescription(str(R.string.accounts_more, "Work")).performClick()
        click(str(R.string.accounts_remove))
        click(str(R.string.remove))
        waitForNoText("Work")
        // One account left: no account switcher in the top bar.
        click(str(R.string.tab_overview))
        rule.waitForIdle()
        assertTrue(rule.onAllNodesWithContentDescription(str(R.string.accounts_switch)).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun viewersSeeTheProfileAsViewOnly() {
        launch()
        signIn(FakeDirectory.VIEWER)
        waitForText(str(R.string.view_only))
    }

    @Test
    fun aRejectedKeyIsReplacedInPlace() {
        launch()
        signIn()
        FakeDirectory.revoked += FakeDirectory.OWNER
        // Returning to the app refreshes profiles, which is when NextDNS refuses the key.
        app.graph.session.onForeground()
        waitForText(str(R.string.key_rejected, "Home"))
        enterKey(FakeDirectory.OWNER_ROTATED, str(R.string.accounts_replace_key))
        waitForText(str(R.string.overview_queries_over_time))
        waitForNoText(str(R.string.key_rejected, "Home"))
    }

    @Test
    fun signOutAndWipeReturnsToSignIn() {
        launch()
        signIn()
        click(str(R.string.nav_app_settings))
        click(str(R.string.sign_out_wipe))
        // The dialog's confirm button is the last clickable "Sign out and wipe".
        rule.onAllNodes(hasText(str(R.string.sign_out_wipe)) and hasClickAction()).let { nodes ->
            nodes[nodes.fetchSemanticsNodes().size - 1].performClick()
        }
        waitForText(str(R.string.onboarding_title))
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
