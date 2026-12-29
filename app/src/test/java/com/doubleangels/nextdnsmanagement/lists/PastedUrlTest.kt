package com.doubleangels.nextdnsmanagement.lists

import com.doubleangels.nextdnsmanagement.design.components.hostOfPastedUrl

import org.junit.Assert.assertEquals
import org.junit.Test

class PastedUrlTest {

    @Test
    fun aPastedLinkBecomesItsHostname() {
        assertEquals("foo.bar", hostOfPastedUrl("https://foo.bar/path"))
        assertEquals("www.example.com", hostOfPastedUrl("https://user@www.example.com:8443/a?b#c"))
        assertEquals("example.com", hostOfPastedUrl("http://example.com"))
    }

    @Test
    fun typedTextStaysAsTyped() {
        assertEquals("ads.example", hostOfPastedUrl("ads.example"))
        assertEquals("*.example.com", hostOfPastedUrl("*.example.com"))
    }
}
