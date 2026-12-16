package com.doubleangels.nextdnsmanagement.core

import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.ApiKey
import com.doubleangels.nextdnsmanagement.core.model.DeviceName
import com.doubleangels.nextdnsmanagement.core.model.Endpoints
import com.doubleangels.nextdnsmanagement.core.model.InviteEmail
import com.doubleangels.nextdnsmanagement.core.model.LogRetention
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.model.ProfileName
import com.doubleangels.nextdnsmanagement.core.model.RewriteAnswer
import com.doubleangels.nextdnsmanagement.core.model.Role
import com.doubleangels.nextdnsmanagement.core.validation.SharedText
import com.doubleangels.nextdnsmanagement.core.validation.TldInput
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError.Empty
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError.InvalidCharacters
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError.InvalidFormat
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError.LabelTooLong
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError.NotADomain
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError.PathTraversal
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError.TooLong
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError.TooShort
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError.UnknownTld
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ValuesTest {

    @Test
    fun profileIds() {
        assertResult("abc123", ProfileId.parse("abc123"), null, { it.value }, "abc123")
        assertResult(" abc123 ", ProfileId.parse(" abc123 "), null, { it.value }, "abc123")
        assertResult("", ProfileId.parse(""), Empty)
        assertResult("..", ProfileId.parse(".."), PathTraversal)
        assertResult(".", ProfileId.parse("."), PathTraversal)
        assertResult("ABC123", ProfileId.parse("ABC123"), InvalidCharacters)
        assertResult("abc/123", ProfileId.parse("abc/123"), InvalidCharacters)
        assertResult("abc%2F", ProfileId.parse("abc%2F"), InvalidCharacters)
        assertResult("a".repeat(33), ProfileId.parse("a".repeat(33)), TooLong)
    }

    @Test
    fun accountIds() {
        val generated = AccountId.generate()
        assertEquals(32, generated.value.length)
        assertEquals(generated, AccountId.parse(generated.value).valueOrNull())
        assertResult("short", AccountId.parse("short"), InvalidCharacters)
        assertResult("has space here", AccountId.parse("has space here"), InvalidCharacters)
        assertResult("x".repeat(65), AccountId.parse("x".repeat(65)), TooLong)
    }

    @Test
    fun apiKeys() {
        val raw = "a1b2c3d4e5f6a7b8c9d0e1f2a3b4c5d6e7f8a9b0"
        val key = ApiKey.parse("  ​$raw\n").valueOrNull()!!
        assertEquals(raw, key.reveal())
        assertEquals("a9b0", key.suffix)
        assertFalse("toString must not reveal the key", key.toString().contains(raw.take(10)))
        assertResult("", ApiKey.parse(""), Empty)
        assertResult("short", ApiKey.parse("shortkey"), TooShort)
        assertResult("header injection", ApiKey.parse("abcdefabcdefabcdef\r\nX-Evil: 1"), InvalidCharacters)
        assertResult("spaces", ApiKey.parse("abcdefabcd efabcdef"), InvalidCharacters)
        assertResult("newline inside", ApiKey.parse("abcdefabcd\nefabcdef"), InvalidCharacters)
        assertResult("long", ApiKey.parse("a".repeat(129)), TooLong)
    }

    @Test
    fun profileNames() {
        assertResult("Home", ProfileName.parse("  Home  "), null, { it.value }, "Home")
        assertResult("multi", ProfileName.parse("Kids\n  phone"), null, { it.value }, "Kids phone")
        assertResult("bidi", ProfileName.parse("\u202Eevil"), null, { it.value }, "evil")
        assertResult("emoji", ProfileName.parse("🏠 Home"), null, { it.value }, "🏠 Home")
        assertResult("", ProfileName.parse("   "), Empty)
        assertResult("only invisible", ProfileName.parse("​‎"), Empty)
        assertResult("255 emoji", ProfileName.parse("🙂".repeat(255)), null)
        assertResult("256", ProfileName.parse("a".repeat(256)), TooLong)
    }

    @Test
    fun inviteEmails() {
        assertResult("ok", InviteEmail.parse(" person@Example.COM "), null, { it.value }, "person@example.com")
        assertResult("idn", InviteEmail.parse("a@bücher.example"), null, { it.value }, "a@xn--bcher-kva.example")
        assertResult("no at", InviteEmail.parse("not-an-email"), InvalidFormat)
        assertResult("two at", InviteEmail.parse("a@b@example.com"), InvalidFormat)
        assertResult("no domain", InviteEmail.parse("a@"), InvalidFormat)
        assertResult("no local", InviteEmail.parse("@example.com"), InvalidFormat)
        assertResult("bad domain", InviteEmail.parse("a@localhost"), InvalidFormat)
        assertResult("space", InviteEmail.parse("a b@example.com"), InvalidCharacters)
        assertResult("", InviteEmail.parse(""), Empty)
    }

    @Test
    fun roles() {
        assertEquals(Role.Owner, Role.fromWire("owner"))
        assertEquals(Role.Unknown("admin"), Role.fromWire("admin"))
        assertTrue(Role.Editor.canEdit)
        assertFalse(Role.Viewer.canEdit)
        assertFalse("unknown roles are read-only", Role.Unknown("admin").canEdit)
        assertEquals(listOf("editor", "viewer"), Role.invitable.map { it.wire })
    }

    @Test
    fun dotHostnames() {
        val p = ProfileId.parse("abc123").valueOrNull()!!
        assertEquals("abc123.dns.nextdns.io", Endpoints.dotHostname(p).valueOrNull())
        val router = DeviceName.parse("John Router").valueOrNull()!!
        assertEquals("John--Router-abc123.dns.nextdns.io", Endpoints.dotHostname(p, router).valueOrNull())
        val long = DeviceName.parse("a".repeat(50)).valueOrNull()!!
        val longId = ProfileId.parse("b".repeat(20)).valueOrNull()!!
        assertResult("too long label", Endpoints.dotHostname(longId, long), LabelTooLong)
        assertResult("apostrophe", DeviceName.parse("John's phone"), InvalidCharacters)
        assertResult("dot", DeviceName.parse("a.b"), InvalidCharacters)
        assertResult("dash edge", DeviceName.parse("-phone"), InvalidFormat)
        assertResult("", DeviceName.parse(" "), Empty)
    }

    @Test
    fun rewriteAnswers() {
        assertEquals(RewriteAnswer.Ipv4("192.0.2.1"), RewriteAnswer.parse(" 192.0.2.1 ").valueOrNull())
        assertEquals(RewriteAnswer.Ipv6("2001:db8::1"), RewriteAnswer.parse("2001:DB8::1").valueOrNull())
        assertEquals(RewriteAnswer.Ipv6("::1"), RewriteAnswer.parse("[::1]").valueOrNull())
        assertEquals("target.example.org", RewriteAnswer.parse("target.example.org").valueOrNull()?.wire)
        assertEquals("router", RewriteAnswer.parse("router").valueOrNull()?.wire)
        assertResult("bad", RewriteAnswer.parse("not an ip!"), InvalidCharacters)
        assertResult("bad ip", RewriteAnswer.parse("999.1.1.1"), com.doubleangels.nextdnsmanagement.core.validation.ValidationError.IpAddressNotAllowed)
        assertResult("", RewriteAnswer.parse(""), Empty)
    }

    @Test
    fun retentionMatchesTheApi() {
        assertEquals(9, LogRetention.entries.size)
        assertEquals(LogRetention.ThreeMonths, LogRetention.fromSeconds(7_776_000))
        assertNull("rejected by the API in M0.2", LogRetention.fromSeconds(12_345))
    }

    @Test
    fun sharedText() {
        val cases = listOf(
            "https://www.example.com/watch?v=1" to "www.example.com",
            "Check this out: https://news.example.org/a/b, it's great" to "news.example.org",
            "Look at (https://a.example/x)" to "a.example",
            "example.net" to "example.net",
            "visit example.net today!" to "example.net",
            "Title of page\nhttps://bücher.example/" to "xn--bcher-kva.example",
            "\u202Ehttps://example.com" to "example.com",
        )
        for ((input, expected) in cases) assertResult(input, SharedText.domainFrom(input), null, { it.ascii }, expected)
        assertResult("no domain", SharedText.domainFrom("hello world"), NotADomain)
        assertResult("ip only", SharedText.domainFrom("http://10.0.0.1/"), com.doubleangels.nextdnsmanagement.core.validation.ValidationError.IpAddressNotAllowed)
        assertResult("", SharedText.domainFrom("  "), Empty)
        assertResult("huge", SharedText.domainFrom("a".repeat(9000)), TooLong)
    }

    @Test
    fun tlds() {
        val catalog = setOf("zip", "xn--p1ai", "com")
        assertResult(".zip", TldInput.parse(".ZIP", catalog), null, { it }, "zip")
        assertResult("рф", TldInput.parse("рф", catalog), null, { it }, "xn--p1ai")
        assertResult("unknown", TldInput.parse("notreal", catalog), UnknownTld)
        assertResult("two labels", TldInput.parse("co.uk", catalog), InvalidFormat)
        assertResult("", TldInput.parse("", catalog), Empty)
    }
}
