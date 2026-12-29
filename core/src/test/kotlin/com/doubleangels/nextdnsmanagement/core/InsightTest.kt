package com.doubleangels.nextdnsmanagement.core

import com.doubleangels.nextdnsmanagement.core.api.LogDevice
import com.doubleangels.nextdnsmanagement.core.api.LogEntry
import com.doubleangels.nextdnsmanagement.core.api.LogReason
import com.doubleangels.nextdnsmanagement.core.insights.Insight
import java.time.Duration
import java.time.Instant
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue

class InsightTest {
    private val now = Instant.parse("2026-12-16T12:30:00Z")
    private val phone = LogDevice("A1", "Pixel 9", "Google Pixel 9")
    private val tv = LogDevice("B2", null, null)

    private fun entry(minutesAgo: Long, domain: String, status: String = "default", device: LogDevice? = phone, protocol: String? = "DNS-over-HTTPS", encrypted: Boolean = true, reasons: List<LogReason> = emptyList()) =
        LogEntry(now.minus(Duration.ofMinutes(minutesAgo)), domain, "example.com", null, encrypted, protocol, null, status, reasons, device)

    @Test
    fun countsStatusesDevicesAndReasons() {
        val list = LogReason("blocklist:oisd", "OISD")
        val entries = listOf(
            entry(1, "ads.example.com", "blocked", reasons = listOf(list)),
            entry(5, "ads.example.com", "blocked", device = tv, protocol = "DNS", encrypted = false, reasons = listOf(list)),
            entry(70, "example.com", "allowed"),
            entry(90, "cdn.example.com", "error", device = null, protocol = null),
            entry(26 * 60, "example.com"),
        )
        val insight = Insight.of(entries, now, pageSize = 100, exclude = "example.com")
        assertEquals(5, insight.sampled)
        assertEquals(2, insight.blocked)
        assertEquals(1, insight.allowed)
        assertEquals(1, insight.errors)
        assertEquals(1, insight.resolved)
        assertEquals(0.4, insight.blockedShare, 1e-9)
        assertEquals(0.8, insight.encryptedShare, 1e-9)
        assertEquals(listOf("Pixel 9" to 3, "B2" to 1), insight.devices.map { it.label to it.count })
        assertEquals("DNS-over-HTTPS", insight.protocols.first().key)
        assertEquals(listOf("OISD" to 2), insight.reasons.map { it.label to it.count })
        assertEquals(listOf("ads.example.com", "cdn.example.com"), insight.domains.map { it.key })
        assertEquals(now.minus(Duration.ofMinutes(26 * 60)), insight.firstSeen)
        assertEquals(now.minus(Duration.ofMinutes(1)), insight.lastSeen)
        assertFalse(insight.truncated)
    }

    @Test
    fun bucketsTheLastDayByHour() {
        val entries = listOf(entry(1, "a.com", "blocked"), entry(20, "a.com"), entry(45, "a.com"), entry(25 * 60, "a.com"))
        val hours = Insight.of(entries, now, pageSize = 10).hours
        assertEquals(24, hours.size)
        assertEquals(Instant.parse("2026-12-16T12:00:00Z"), hours.last().start)
        assertEquals(2, hours.last().total)
        assertEquals(1, hours.last().blocked)
        assertEquals(1, hours[22].total)
        assertEquals(3, hours.sumOf { it.total })
    }

    @Test
    fun anEmptySampleHasNoTimesAndNoShares() {
        val insight = Insight.of(emptyList(), now, pageSize = 10)
        assertNull(insight.firstSeen)
        assertEquals(0.0, insight.blockedShare, 0.0)
        assertEquals(0.0, insight.encryptedShare, 0.0)
        assertTrue(insight.hours.all { it.total == 0 })
    }

    @Test
    fun aFullPageIsMarkedTruncated() {
        val entries = (1..10L).map { entry(it, "a.com") }
        assertTrue(Insight.of(entries, now, pageSize = 10).truncated)
    }
}
