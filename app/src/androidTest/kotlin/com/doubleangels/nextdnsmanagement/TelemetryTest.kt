package com.doubleangels.nextdnsmanagement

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
}
