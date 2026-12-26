package com.doubleangels.nextdnsmanagement

import android.content.Intent
import android.widget.FrameLayout
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.doubleangels.nextdnsmanagement.core.model.ApiKey
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.session.AccountResult
import com.doubleangels.nextdnsmanagement.core.session.Profiles
import com.doubleangels.nextdnsmanagement.core.session.SessionState
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import com.doubleangels.nextdnsmanagement.widget.ProfileWidget
import com.doubleangels.nextdnsmanagement.widget.WidgetContent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The profile widget's data and links on a device, with the real Keystore vault
 * and session and [FakeDirectory] in place of the API (#626).
 */
@RunWith(AndroidJUnit4::class)
class WidgetTest {

    private val app: NextDnsApplication get() = ApplicationProvider.getApplicationContext()
    private val graph: AppGraph get() = app.graph
    private var scenario: ActivityScenario<MainActivity>? = null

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
    }

    private fun key(text: String): ApiKey = ApiKey.parse(text).valueOrNull()!!

    private fun add(text: String): AccountId = runBlocking {
        val result = graph.session.addAccount(key(text))
        assertTrue("Added: $result", result is AccountResult.Done)
        (result as AccountResult.Done).account.id
    }

    /** Waits for the widget to read [names], since the index is written after the profile list loads. */
    private fun waitForRows(vararg names: String): WidgetContent.Rows = runBlocking {
        val deadline = System.currentTimeMillis() + TIMEOUT
        var content = ProfileWidget.read(graph)
        while (!(content is WidgetContent.Rows && content.rows.map { it.name } == names.toList())) {
            if (System.currentTimeMillis() > deadline) throw AssertionError("Waited for ${names.toList()}, read $content")
            kotlinx.coroutines.delay(50)
            content = ProfileWidget.read(graph)
        }
        content
    }

    private fun waitForState(what: String, condition: (SessionState) -> Boolean) = runBlocking {
        try {
            withTimeout(TIMEOUT) { graph.session.state.first(condition) }
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            throw AssertionError("Waited for $what. Session: ${graph.session.state.value}", e)
        }
    }

    @Test
    fun theWidgetFollowsSignInSwitchingAndAccountRemoval() {
        assertEquals("Signed out", WidgetContent.Empty, ProfileWidget.read(graph))

        val owner = add(FakeDirectory.OWNER)
        val rows = waitForRows("Home", "Kids").rows
        assertEquals(listOf("home01.dns.nextdns.io", "kids01.dns.nextdns.io"), rows.map { it.hostname })
        assertTrue("Every row belongs to the active account", rows.all { it.account == owner })

        val second = add(FakeDirectory.SECOND)
        waitForRows("Work")
        assertTrue(graph.session.switchAccount(owner))
        waitForRows("Home", "Kids")

        runBlocking { graph.session.removeAccount(owner) }
        waitForRows("Work").rows.forEach { assertEquals(second, it.account) }

        runBlocking { graph.signOutAndWipe() }
        assertEquals("Signing out empties the widget", WidgetContent.Empty, ProfileWidget.read(graph))
    }

    /** Section 7.2: the receivers are exported, so a forged update with IDs that are not ours changes nothing. */
    @Test
    fun aForgedUpdateWithForeignIdsIsIgnored() {
        add(FakeDirectory.OWNER)
        val manager = android.appwidget.AppWidgetManager.getInstance(app)
        val forged = intArrayOf(424242, 424243)
        assertEquals(0, com.doubleangels.nextdnsmanagement.widget.ownWidgetIds(app, manager, ProfileWidget::class.java, forged).size)
        for (provider in listOf(ProfileWidget::class.java, com.doubleangels.nextdnsmanagement.widget.PrivateDnsWidget::class.java)) {
            app.sendBroadcast(
                Intent(android.appwidget.AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                    .setClass(app, provider)
                    .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_IDS, forged),
            )
        }
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        Thread.sleep(500)
        // Still running, and the session is untouched.
        assertTrue(graph.session.state.value is SessionState.Active)
    }

    @Test
    fun everyLayoutInflates() {
        add(FakeDirectory.OWNER)
        val contents = listOf(waitForRows("Home", "Kids"), WidgetContent.Empty, WidgetContent.Unavailable)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            for (content in contents) {
                val view = ProfileWidget.views(app, content).apply(app, FrameLayout(app))
                assertNotNull("$content inflates", view)
            }
        }
    }

    @Test
    fun aWidgetLinkSelectsItsProfileAfterTheSessionOpens() {
        val owner = add(FakeDirectory.OWNER)
        waitForRows("Home", "Kids")
        add(FakeDirectory.SECOND)
        waitForRows("Work")

        scenario = ActivityScenario.launch(open(owner.value, "kids01"))
        waitForState("the widget's profile") { state ->
            state is SessionState.Active && state.account.id == owner && (state.profiles as? Profiles.Ready)?.selected?.id?.value == "kids01"
        }
    }

    @Test
    fun anUnknownWidgetLinkKeepsWhatIsOpen() {
        add(FakeDirectory.OWNER)
        val second = add(FakeDirectory.SECOND)
        waitForRows("Work")

        for (link in listOf(open("forgedaccount000", "home01"), open(second.value, "nope99"))) {
            scenario?.close()
            scenario = ActivityScenario.launch(link)
            Thread.sleep(500)
            val state = graph.session.state.value as SessionState.Active
            assertEquals(second, state.account.id)
            assertEquals("work01", (state.profiles as? Profiles.Ready)?.selected?.id?.value)
        }
    }

    private fun open(account: String, profile: String): Intent =
        Intent(app, MainActivity::class.java)
            .setAction(ProfileWidget.ACTION_OPEN)
            .putExtra(ProfileWidget.EXTRA_ACCOUNT, account)
            .putExtra(ProfileWidget.EXTRA_PROFILE, profile)

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
