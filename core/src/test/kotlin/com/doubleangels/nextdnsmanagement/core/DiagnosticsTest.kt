package com.doubleangels.nextdnsmanagement.core

import com.doubleangels.nextdnsmanagement.core.diagnostics.CrashRecorder
import com.doubleangels.nextdnsmanagement.core.diagnostics.Diagnostics
import com.doubleangels.nextdnsmanagement.core.diagnostics.Scrubber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CancellationException

class DiagnosticsTest {
    private val key = "0123456789abcdef0123456789abcdef01234567"

    @Test
    fun scrubsSecretsDomainsAddressesAndKnownValues() {
        val scrubber = Scrubber(known = listOf("abc123", "Kids room", "x"))
        val text = "key=$key profile abc123 (Kids room) blocked ads.example.co.uk via https://api.nextdns.io/profiles/abc123?search=foo.com " +
            "from 192.168.1.20 and 2001:db8::1 or fe80:0:0:0:1:2:3:4, mail bob@example.org, at 12:30:45"
        val out = scrubber.scrub(text)
        for (leak in listOf(key, "abc123", "Kids room", "example", "nextdns.io", "foo.com", "192.168", "2001:db8", "fe80", "bob@")) {
            assertFalse("'$leak' left in: $out", out.contains(leak, ignoreCase = true))
        }
        assertTrue(out, out.contains("<secret>") && out.contains("<redacted>") && out.contains("<domain>"))
        assertTrue(out, out.contains("<url>") && out.contains("<ip>") && out.contains("<email>"))
        assertTrue("Times are not addresses: $out", out.contains("12:30:45"))
        assertEquals("Values shorter than 3 characters are not replaced", "x y", Scrubber(listOf("x")).scrub("x y"))
    }

    @Test
    fun keepsStackTracesReadable() {
        val frame = "java.lang.IllegalStateException: Boom\n" +
            "\tat com.doubleangels.nextdnsmanagement.MainActivity.onCreate(MainActivity.kt:42)\n" +
            "\tat android.app.Activity.performCreate(Activity.java:8000)\n" +
            "\tat kotlinx.coroutines.DispatchedTask.run(DispatchedTask.kt:108)"
        assertEquals(frame, Scrubber().scrub(frame))
        assertEquals("Lowercase file-like names are domains", "<domain>", Scrubber().scrub("tracker.kt"))
        assertEquals("Long words without digits stay", "ThisIsAVeryLongKotlinClassName", Scrubber().scrub("ThisIsAVeryLongKotlinClassName"))
    }

    @Test
    fun theCrashRecorderAlwaysDelegatesEvenWhenRecordingFails() {
        var delegated: Throwable? = null
        val next = Thread.UncaughtExceptionHandler { _, e -> delegated = e }
        var written: String? = null
        val error = CancellationException("cancelled while loading tracker.example.com")
        CrashRecorder(next, { Scrubber() }) { written = it }.uncaughtException(Thread.currentThread(), error)
        assertSame("Named like a cancellation, still delegated (C1)", error, delegated)
        val record = written.orEmpty()
        assertTrue(record, record.contains("<domain>") && !record.contains("example"))

        delegated = null
        val timeout = RuntimeException("timeout")
        CrashRecorder(next, { error("scrubber broke") }) { }.uncaughtException(Thread("worker"), timeout)
        assertSame(timeout, delegated)
        CrashRecorder(null, { Scrubber() }) { }.uncaughtException(Thread("worker"), timeout)
    }

    @Test
    fun theCrashRecordIsCappedAndNamesNoThread() {
        var written = ""
        val deep = RuntimeException("x".repeat(20_000))
        CrashRecorder(null, { Scrubber() }) { written = it }.uncaughtException(Thread("Sync for abc123"), deep)
        assertEquals(CrashRecorder.MAX_CHARS, written.length)
        assertTrue(written.startsWith("Thread: background"))
    }

    @Test
    fun theExportHoldsCountsNotNames() {
        val diagnostics = Diagnostics(
            appVersion = "7.0.0", versionCode = 700, androidSdk = 34, device = "Google Pixel 8", locale = "en-US",
            accounts = 2, damagedAccounts = 0, profiles = null, sessionState = "Active", appLock = true,
            sessionOnly = false, online = false, privateDns = "Hostname (this profile, working)", crashReports = false,
            lastCrash = "at host ads.example.com with $key",
        )
        val text = diagnostics.render(Scrubber())
        assertTrue(text, text.contains("Accounts: 2 (0 damaged)") && text.contains("not loaded") && text.contains("App lock: on"))
        assertTrue(text, text.contains("Network: offline") && text.contains("Crash reports: off"))
        assertFalse(text, text.contains("example") || text.contains(key))
        assertTrue(diagnostics.copy(lastCrash = null, profiles = 3, online = true).render(Scrubber()).contains("Last crash:\nnone"))
    }
}
