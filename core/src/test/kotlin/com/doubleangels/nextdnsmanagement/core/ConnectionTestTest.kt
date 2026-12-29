package com.doubleangels.nextdnsmanagement.core

import com.doubleangels.nextdnsmanagement.core.setup.ConnectionTest
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectionTestTest {

    @Test
    fun readsAWorkingConnection() {
        val report = ConnectionTest.parse("""{"status":"ok","protocol":"DOH","profile":"abc123","client":"192.0.2.1","server":"zepto-ams-1"}""", 23)!!
        assertTrue(report.usingNextDns)
        assertEquals("abc123", report.profile)
        assertEquals("DoH", report.protocolLabel)
        assertEquals("zepto-ams-1", report.server)
        assertEquals(23, report.latencyMs)
    }

    @Test
    fun readsAnUnconfiguredDevice() {
        val report = ConnectionTest.parse("""{"status":"unconfigured","protocol":"UDP"}""", 5)!!
        assertFalse(report.usingNextDns)
        assertEquals("DNS", report.protocolLabel)
        assertNull(report.server)
    }

    @Test
    fun labelsEveryProtocol() {
        fun label(p: String?) = ConnectionTest.parse(if (p == null) """{"status":"ok"}""" else """{"status":"ok","protocol":"$p"}""", 0)!!.protocolLabel
        assertEquals("DoT", label("DOT"))
        assertEquals("DoQ", label("doq"))
        assertEquals("DoH", label("DOH3"))
        assertEquals("DNS", label("TCP"))
        assertEquals("HTTP", label("HTTP"))
        assertNull(label(null))
    }

    @Test
    fun rejectsAnythingElse() {
        assertNull(ConnectionTest.parse("<html>captive portal</html>", 0))
        assertNull(ConnectionTest.parse("[1,2]", 0))
        assertNull(ConnectionTest.parse("""{"protocol":"DOH"}""", 0))
    }

    @Test
    fun runsAgainstTheTestPage() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse.Builder().body("""{"status":"ok","protocol":"DOT","server":"anycast"}""").build())
            server.enqueue(MockResponse.Builder().code(503).build())
            server.start()
            var tick = 0L
            val report = ConnectionTest.run(url = server.url("/"), now = { tick.also { tick += 7_000_000 } })!!
            assertEquals("DoT", report.protocolLabel)
            assertEquals(7, report.latencyMs)
            assertNull(server.takeRequest().headers["X-Api-Key"])
            assertNull(ConnectionTest.run(url = server.url("/")))
        }
    }

    @Test
    fun anUnreachablePageIsNull() = runBlocking {
        val server = MockWebServer()
        server.start()
        val url = server.url("/")
        server.close()
        assertNull(ConnectionTest.run(url = url))
    }
}
