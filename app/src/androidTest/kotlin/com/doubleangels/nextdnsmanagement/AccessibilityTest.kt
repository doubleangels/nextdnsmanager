package com.doubleangels.nextdnsmanagement

import androidx.annotation.StringRes
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.doubleangels.nextdnsmanagement.core.model.ApiKey
import com.doubleangels.nextdnsmanagement.core.session.AccountResult
import com.doubleangels.nextdnsmanagement.core.session.SessionState
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Accessibility Test Framework on every main screen (M21): labels, touch
 * target sizes, contrast and duplicate descriptions. Each check runs on the
 * whole window, and every click also runs the checks first.
 */
@RunWith(AndroidJUnit4::class)
class AccessibilityTest {

    @get:Rule
    val rule = createEmptyComposeRule()

    private val app: NextDnsApplication get() = ApplicationProvider.getApplicationContext()
    private var scenario: ActivityScenario<MainActivity>? = null

    private fun str(@StringRes id: Int): String = app.getString(id)

    @Before
    fun signedOut() = runBlocking {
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

    /** Substrings, since list tabs carry a count, as in "Denylist (5)". */
    private fun waitForText(text: String) =
        rule.waitUntil(TIMEOUT) { rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    private fun check() {
        rule.waitForIdle()
        rule.onRoot().tryPerformAccessibilityChecks()
    }

    private fun open(@StringRes label: Int, expect: String) {
        val node = rule.onNode(hasText(str(label)) and hasClickAction())
        // Settings is taller than the screen, so bring the row into view before tapping it.
        runCatching { node.performScrollTo() }
        node.performClick()
        waitForText(expect)
        check()
    }

    @Test
    fun onboarding() {
        rule.enableAccessibilityChecks()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitForText(str(R.string.onboarding_title))
        check()
    }

    @Test
    fun everyMainScreen() {
        runBlocking {
            val added = app.graph.session.addAccount(ApiKey.parse(FakeDirectory.OWNER).valueOrNull()!!)
            assertTrue("Added: $added", added is AccountResult.Done)
        }
        rule.enableAccessibilityChecks()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitForText(str(R.string.overview_queries_over_time))
        check()
        open(R.string.tab_logs, str(R.string.tab_logs))
        open(R.string.tab_protection, str(R.string.hub_filters))
        val hub = listOf(R.string.section_security, R.string.section_privacy, R.string.privacy_blocklists, R.string.section_parental, R.string.lists_denylist, R.string.lists_allowlist)
        for (section in hub) {
            val node = rule.onNode(hasText(str(section)) and hasClickAction())
            runCatching { node.performScrollTo() }
            node.performClick()
            rule.waitUntil(TIMEOUT) { rule.onAllNodes(hasText(str(R.string.hub_filters))).fetchSemanticsNodes().isEmpty() }
            check()
            scenario?.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            waitForText(str(R.string.hub_filters))
        }
        open(R.string.tab_settings, str(R.string.diagnostics))
        for (section in listOf(R.string.section_setup, R.string.section_profile_settings)) {
            val node = rule.onNode(hasText(str(section)) and hasClickAction())
            runCatching { node.performScrollTo() }
            node.performClick()
            rule.waitUntil(TIMEOUT) { rule.onAllNodes(hasText(str(R.string.diagnostics))).fetchSemanticsNodes().isEmpty() }
            check()
            scenario?.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            waitForText(str(R.string.diagnostics))
        }
        open(R.string.accounts_manage, str(R.string.accounts_add))
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
