package com.doubleangels.nextdnsmanagement

import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.printToString
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.ApiKey
import com.doubleangels.nextdnsmanagement.core.session.AccountResult
import com.doubleangels.nextdnsmanagement.core.session.Profiles
import com.doubleangels.nextdnsmanagement.core.session.SessionState
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import com.doubleangels.nextdnsmanagement.core.vault.VaultResult
import com.doubleangels.nextdnsmanagement.shortcuts.AppShortcuts
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Launcher shortcut links on a device (#604): the intent a pinned shortcut sends,
 * tampered intents, and app lock in front of a shortcut.
 */
@RunWith(AndroidJUnit4::class)
class ShortcutTest {

    @get:Rule
    val rule = createEmptyComposeRule()

    private val app: NextDnsApplication get() = ApplicationProvider.getApplicationContext()
    private val graph: AppGraph get() = app.graph
    private var scenario: ActivityScenario<MainActivity>? = null

    private fun str(@StringRes id: Int): String = app.getString(id)

    @Before
    fun signedOut() = runBlocking {
        graph.session.state.first { it !is SessionState.Initializing }
        graph.signOutAndWipe()
        graph.preferences.showUpgradeNotice = false
        // No permission dialog over the screen under test.
        graph.preferences.notificationsAsked = true
    }

    @After
    fun close() {
        scenario?.close()
        runBlocking { graph.signOutAndWipe() }
        TestAuth.screenLock = false
    }

    private fun add(key: String): AccountId = runBlocking {
        val result = graph.session.addAccount(ApiKey.parse(key).valueOrNull()!!)
        assertTrue("Added: $result", result is AccountResult.Done)
        (result as AccountResult.Done).account.id
    }

    /** Owner (Home, Kids) and second (Work) accounts, with the second active. */
    private fun twoAccounts(): Pair<AccountId, AccountId> {
        val owner = add(FakeDirectory.OWNER)
        val second = add(FakeDirectory.SECOND)
        waitForState("Work to load") { it is SessionState.Active && (it.profiles as? Profiles.Ready)?.selected?.name == "Work" }
        return owner to second
    }

    private fun waitForState(what: String, condition: (SessionState) -> Boolean) {
        val deadline = System.currentTimeMillis() + TIMEOUT
        while (!condition(graph.session.state.value)) {
            if (System.currentTimeMillis() > deadline) throw AssertionError("Waited for $what. Session: ${graph.session.state.value}")
            Thread.sleep(50)
        }
    }

    private fun waitForText(text: String) {
        try {
            rule.waitUntil(TIMEOUT) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        } catch (e: ComposeTimeoutException) {
            val roots = rule.onAllNodes(isRoot())
            val trees = (0 until roots.fetchSemanticsNodes().size).joinToString("\n") { roots[it].printToString() }
            throw AssertionError("Waited for \"$text\". Session: ${graph.session.state.value}\n$trees", e)
        }
    }

    /** The Setup title, with the hub's other sections gone. Setup's own content needs the API, which is offline here. */
    private fun waitForSetup() {
        waitForText(str(R.string.section_setup))
        rule.waitUntil(TIMEOUT) { rule.onAllNodesWithText(str(R.string.section_security)).fetchSemanticsNodes().isEmpty() }
    }

    private fun shortcut(account: String?, profile: String?, destination: String?): Intent =
        Intent(app, MainActivity::class.java)
            .setAction(AppShortcuts.ACTION_OPEN)
            .putExtra(AppShortcuts.EXTRA_ACCOUNT, account)
            .putExtra(AppShortcuts.EXTRA_PROFILE, profile)
            .putExtra(AppShortcuts.EXTRA_DESTINATION, destination)

    private fun selected(): Pair<AccountId, String?> {
        val state = graph.session.state.value as SessionState.Active
        return state.account.id to (state.profiles as? Profiles.Ready)?.selected?.id?.value
    }

    @Test
    fun aPinnedShortcutOpensItsScreenOfItsProfile() {
        val (owner, _) = twoAccounts()
        scenario = ActivityScenario.launch(shortcut(owner.value, "kids01", "Setup"))
        waitForState("Kids of the owner account") { selected() == owner to "kids01" }
        waitForSetup()
    }

    @Test
    fun tamperedShortcutsOpenOverviewAndChangeNothing() {
        val (owner, second) = twoAccounts()
        val tampered = listOf(
            shortcut("forgedaccount000", "home01", "Setup"),
            shortcut(owner.value, "nope99", "Setup"),
            shortcut(owner.value, "home01", "AppSettings"),
            shortcut(owner.value, "home01", "Setup/../Logs"),
            shortcut(owner.value, "home 01", "Setup"),
            shortcut(null, null, null),
        )
        for (intent in tampered) {
            scenario?.close()
            scenario = ActivityScenario.launch(intent)
            waitForText(str(R.string.overview_queries_over_time))
            Thread.sleep(300)
            val (account, profile) = selected()
            // A known account switches only with a known profile. Anything else leaves the second account open.
            assertTrue("After ${intent.extras}", account == second || account == owner)
            if (account == owner) assertEquals("home01", profile)
        }
    }

    @Test
    fun appLockComesBeforeAShortcut() {
        TestAuth.screenLock = true
        val (owner, second) = twoAccounts()
        runBlocking { assertTrue(graph.session.setAppLock(true) is VaultResult.Ok) }
        graph.session.lockNow()
        scenario = ActivityScenario.launch(shortcut(owner.value, "kids01", "Setup"))
        waitForText(str(R.string.lock_locked))
        Thread.sleep(500)
        assertTrue(graph.session.state.value is SessionState.Locked)
        graph.session.unlock()
        waitForState("Kids after unlock") { it is SessionState.Active && selected() == owner to "kids01" }
        waitForSetup()
        assertTrue("The second account stays stored", (graph.session.state.value as SessionState.Active).accounts.any { it.id == second })
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
