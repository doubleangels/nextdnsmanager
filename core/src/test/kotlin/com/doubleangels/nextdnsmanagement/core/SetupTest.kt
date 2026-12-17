package com.doubleangels.nextdnsmanagement.core

import com.doubleangels.nextdnsmanagement.core.model.DeviceName
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.setup.HostnameMatch
import com.doubleangels.nextdnsmanagement.core.setup.PrivateDnsStatus
import com.doubleangels.nextdnsmanagement.core.setup.ProfileEndpoints
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SetupTest {

    private val p = ProfileId.parse("abc123").valueOrNull()!!

    private fun classify(name: String?, active: Boolean = true, validated: Boolean = true, connected: Boolean = true) =
        PrivateDnsStatus.classify(connected, name, active, validated, p)

    @Test
    fun privateDnsStates() {
        assertEquals(PrivateDnsStatus.NoNetwork, classify("abc123.dns.nextdns.io", connected = false))
        assertEquals(PrivateDnsStatus.Off, classify(null, active = false))
        assertEquals(PrivateDnsStatus.Automatic, classify(null, active = true))
        assertEquals("A blank name is no name", PrivateDnsStatus.Off, classify("  ", active = false))
        assertEquals(
            PrivateDnsStatus.Hostname("abc123.dns.nextdns.io", working = true, match = HostnameMatch.ThisProfile),
            classify("ABC123.dns.nextdns.io."),
        )
    }

    @Test
    fun aHostnameThatFailsValidationIsNotWorking() {
        val failing = classify("phone-abc123.dns.nextdns.io", active = true, validated = false) as PrivateDnsStatus.Hostname
        assertEquals(false, failing.working)
        assertEquals(HostnameMatch.ThisProfile, failing.match)
        val inactive = classify("abc123.dns.nextdns.io", active = false, validated = true) as PrivateDnsStatus.Hostname
        assertEquals(false, inactive.working)
    }

    @Test
    fun hostnamesAreMatchedToTheProfile() {
        fun match(name: String) = (classify(name) as PrivateDnsStatus.Hostname).match
        assertEquals(HostnameMatch.ThisProfile, match("John--Router-abc123.dns.nextdns.io"))
        assertEquals(HostnameMatch.OtherProfile, match("def456.dns.nextdns.io"))
        assertEquals("The ID must be the whole last part", HostnameMatch.OtherProfile, match("xabc123.dns.nextdns.io"))
        assertEquals(HostnameMatch.NotNextDns, match("dns.google"))
        assertEquals(HostnameMatch.NotNextDns, match("abc123.dns.nextdns.io.evil.example"))
        assertEquals(HostnameMatch.NotNextDns, match("a.abc123.dns.nextdns.io"))
        assertEquals(HostnameMatch.NotNextDns, match(".dns.nextdns.io"))
    }

    @Test
    fun endpoints() {
        val plain = ProfileEndpoints.of(p)
        assertEquals("abc123", plain.id)
        assertEquals("abc123.dns.nextdns.io", plain.dotHostname)
        assertEquals("https://dns.nextdns.io/abc123", plain.dohUrl)

        val device = DeviceName.parse("John Router").valueOrNull()!!
        val named = ProfileEndpoints.of(p, device)
        assertEquals("John--Router-abc123.dns.nextdns.io", named.dotHostname)
        assertEquals("https://dns.nextdns.io/abc123/John--Router", named.dohUrl)

        val long = DeviceName.parse("a".repeat(50)).valueOrNull()!!
        val longId = ProfileId.parse("a".repeat(20)).valueOrNull()!!
        assertNull("Over 63 characters cannot be a DNS label", ProfileEndpoints.of(longId, long).dotHostname)
    }
}
