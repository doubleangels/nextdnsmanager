package com.doubleangels.nextdnsmanagement.core

import com.doubleangels.nextdnsmanagement.core.validation.DomainName
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError.Empty
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError.InvalidCharacters
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError.InvalidFormat
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError.IpAddressNotAllowed
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError.LabelTooLong
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError.NameTooLong
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError.NotADomain
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError.TooLong
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainNameTest {

    private data class Case(val input: String, val ascii: String?, val error: ValidationError? = null)

    private val cases = listOf(
        // Plain domains
        Case("example.com", "example.com"),
        Case("  Example.COM  ", "example.com"),
        Case("example.com.", "example.com"),
        Case("sub.domain.example.co.uk", "sub.domain.example.co.uk"),
        Case("a-b.example", "a-b.example"),
        Case("*.example.com", "example.com"),
        // Pasted URLs
        Case("https://www.example.com/path?q=1#frag", "www.example.com"),
        Case("http://user:pass@example.com:8080/", "example.com"), // trufflehog:ignore (fake credentials, test data)
        Case("HTTPS://Example.com", "example.com"),
        Case("example.com/some/page", "example.com"),
        Case("example.com:443", "example.com"),
        Case("ftp://files.example.org", "files.example.org"),
        Case("example.com?x=1", "example.com"),
        // Internationalized
        Case("bücher.example", "xn--bcher-kva.example"),
        Case("xn--bcher-kva.example", "xn--bcher-kva.example"),
        Case("https://例え.テスト/", "xn--r8jz45g.xn--zckzah"),
        // Bidi and invisible characters are removed, not kept
        Case("\u202Eexample.com", "example.com"),
        Case("exam​ple.com", "example.com"),
        Case("﻿example.com‎", "example.com"),
        // Rejected
        Case("", null, Empty),
        Case("   ", null, Empty),
        Case("https://", null, Empty),
        Case("*.", null, Empty),
        Case("localhost", null, NotADomain),
        Case("com", null, NotADomain),
        Case("exa mple.com", null, InvalidCharacters),
        Case("exa_mple.com", null, InvalidCharacters),
        Case("example..com", null, InvalidFormat),
        Case(".example.com", null, InvalidFormat),
        Case("-example.com", null, InvalidFormat),
        Case("example-.com", null, InvalidFormat),
        Case("1.2.3.4", null, IpAddressNotAllowed),
        Case("http://192.168.0.1/admin", null, IpAddressNotAllowed),
        Case("[::1]", null, IpAddressNotAllowed),
        Case("http://[2001:db8::1]:80/", null, IpAddressNotAllowed),
        Case("example.123", null, IpAddressNotAllowed),
        Case("a".repeat(64) + ".com", null, LabelTooLong),
        Case(List(5) { "a".repeat(60) }.joinToString(".") + ".com", null, NameTooLong),
        Case("x".repeat(3000), null, TooLong),
        Case("../etc/passwd", null, InvalidFormat),
        Case("example.com\nevil.com", null, InvalidCharacters),
    )

    @Test
    fun table() {
        for (c in cases) {
            assertResult(c.input, DomainName.parse(c.input), c.error, { it.ascii }, c.ascii)
        }
    }

    @Test
    fun singleLabelAllowedWhenAsked() {
        assertEquals("com", DomainName.parse("com", minLabels = 1).valueOrNull()?.ascii)
        assertEquals("xn--p1ai", DomainName.parse("рф", minLabels = 1).valueOrNull()?.ascii)
    }

    @Test
    fun displayFormDecodesPunycode() {
        val d = DomainName.parse("xn--bcher-kva.example").valueOrNull()!!
        assertEquals("bücher.example", d.unicode)
        assertTrue(d.isInternationalized)
        assertFalse(DomainName.parse("example.com").valueOrNull()!!.isInternationalized)
    }

    @Test
    fun maximumLengthsAreAccepted() {
        val label63 = "a".repeat(63)
        assertEquals(label63 + ".com", DomainName.parse(label63 + ".com").valueOrNull()?.ascii)
        val name253 = List(3) { "a".repeat(63) }.joinToString(".") + "." + "b".repeat(61)
        assertEquals(253, name253.length)
        assertEquals(name253, DomainName.parse(name253).valueOrNull()?.ascii)
    }
}
