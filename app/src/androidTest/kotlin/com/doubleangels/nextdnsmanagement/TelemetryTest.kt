package com.doubleangels.nextdnsmanagement

import io.sentry.protocol.App
import io.sentry.protocol.Device
import io.sentry.protocol.Request
import io.sentry.protocol.User
import io.sentry.Breadcrumb
import io.sentry.SentryEvent
import io.sentry.protocol.SentryException
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.doubleangels.nextdnsmanagement.core.diagnostics.CrashRecorder
import com.doubleangels.nextdnsmanagement.core.session.SessionState
import io.sentry.Sentry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Crash reporting stays off, and Sentry never starts, until the user opts in (M20). */
@RunWith(AndroidJUnit4::class)
class TelemetryTest {
    private val app: NextDnsApplication get() = ApplicationProvider.getApplicationContext()
    private val graph: AppGraph get() = app.graph

    @Before
    fun signedOut() = runBlocking {
        graph.session.state.first { it !is SessionState.Initializing }
        graph.signOutAndWipe()
    }

    @After
    fun off() {
        graph.telemetry.setEnabled(false)
    }

    @Test
    fun nothingStartsBeforeOptIn() {
        assertFalse("Off by default", graph.telemetry.enabled)
        assertFalse("Sentry is not running", Sentry.isEnabled())
        val providers = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PROVIDERS).providers.orEmpty()
        assertEquals("No Sentry auto-start provider", emptyList<String>(), providers.map { it.name }.filter { it.startsWith("io.sentry") })
        assertTrue("The crash recorder hands on every exception (C1)", Thread.getDefaultUncaughtExceptionHandler() is CrashRecorder)
    }

    @Test
    fun optingInStartsSentryAndSigningOutStopsIt() {
        assertTrue("This build has a DSN", graph.telemetry.available)
        graph.telemetry.setEnabled(true)
        assertTrue(Sentry.isEnabled())
        graph.telemetry.setEnabled(false)
        assertFalse(Sentry.isEnabled())

        graph.telemetry.setEnabled(true)
        runBlocking { graph.signOutAndWipe() }
        assertFalse("Wiping turns crash reports off", graph.telemetry.enabled || Sentry.isEnabled())
        assertTrue("Sentry restored the crash recorder", Thread.getDefaultUncaughtExceptionHandler() is CrashRecorder)
    }

    /** A report keeps what broke, and nothing about queries, profiles, the device or the person. */
    @Test
    fun aReportCarriesNoPersonalData() {
        val event = SentryEvent()
        event.exceptions = listOf(SentryException().apply { type = "IllegalStateException"; value = "Lookup of tracker.example.com for 192.168.1.20 failed" })
        event.user = User().apply { id = "install-id"; ipAddress = "{{auto}}" }
        event.request = Request().apply { url = "https://api.nextdns.io/profiles/abc123/logs" }
        event.breadcrumbs = listOf(Breadcrumb("Opened logs"))
        event.setTag("profile", "abc123")
        event.contexts.setDevice(Device().apply { model = "Pixel 9" })
        event.contexts["culture"] = mapOf("timezone" to "Europe/Brussels", "locale" to "nl_BE")
        event.contexts.setApp(App().apply { appVersion = "6.0.0"; permissions = mapOf("POST_NOTIFICATIONS" to "granted") })

        val scrubbed = graph.telemetry.scrub(event)

        val message = scrubbed.exceptions.orEmpty().joinToString { it.value.orEmpty() }
        assertTrue("The error itself stays: $message", "Lookup of" in message)
        assertFalse("No domain: $message", "tracker.example.com" in message)
        assertFalse("No IP: $message", "192.168.1.20" in message)
        assertEquals(null, scrubbed.user)
        assertEquals(null, scrubbed.request)
        assertEquals(null, scrubbed.breadcrumbs)
        assertEquals(null, scrubbed.tags)
        assertEquals(null, scrubbed.contexts.device)
        assertFalse("No locale or time zone", scrubbed.contexts.containsKey("culture"))
        assertEquals("The app version stays", "6.0.0", scrubbed.contexts.app?.appVersion)
        assertEquals(null, scrubbed.contexts.app?.permissions)
    }
}
