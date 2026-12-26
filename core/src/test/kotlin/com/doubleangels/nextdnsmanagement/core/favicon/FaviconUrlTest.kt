package com.doubleangels.nextdnsmanagement.core.favicon

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FaviconUrlTest {
    @Test
    fun `encodes the domain as hex with size and theme`() {
        assertEquals(
            "https://favicons.nextdns.io/hex:676f6f676c652e636f6d.png?size=48&theme=light",
            FaviconUrl.of("google.com", 63, dark = false).toString(),
        )
        assertEquals(
            "https://favicons.nextdns.io/hex:676f6f676c652e636f6d.png?size=16&theme=dark",
            FaviconUrl.of("google.com", 10, dark = true).toString(),
        )
    }

    @Test
    fun `encodes unicode as UTF-8`() {
        assertEquals(
            "https://favicons.nextdns.io/hex:62c3bc636865722e6578616d706c65.png?size=32&theme=light",
            FaviconUrl.of("bücher.example", 32, dark = false).toString(),
        )
    }

    @Test
    fun `picks the smallest accepted size that covers the request`() {
        assertEquals(16, FaviconUrl.sizeFor(1))
        assertEquals(16, FaviconUrl.sizeFor(16))
        assertEquals(32, FaviconUrl.sizeFor(17))
        assertEquals(48, FaviconUrl.sizeFor(33))
        assertEquals(48, FaviconUrl.sizeFor(200))
    }

    @Test
    fun `normalizes wildcards, trailing dots and case`() {
        assertEquals("example.com", FaviconUrl.normalize("*.Example.COM."))
        assertEquals("example.com", FaviconUrl.normalize("  example.com "))
    }

    @Test
    fun `refuses names it cannot look up`() {
        assertNull(FaviconUrl.of("", 32, dark = false))
        assertNull(FaviconUrl.of("*.", 32, dark = false))
        assertNull(FaviconUrl.of("a b.com", 32, dark = false))
        assertNull(FaviconUrl.of("a/b.com", 32, dark = false))
        assertNull(FaviconUrl.of("a".repeat(254), 32, dark = false))
    }
}
