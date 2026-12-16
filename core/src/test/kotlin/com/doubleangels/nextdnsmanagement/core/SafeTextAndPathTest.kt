package com.doubleangels.nextdnsmanagement.core

import com.doubleangels.nextdnsmanagement.core.text.SafeText
import com.doubleangels.nextdnsmanagement.core.validation.PathSegment
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError
import org.junit.Assert.assertEquals
import org.junit.Test

class SafeTextAndPathTest {

    @Test
    fun stripRemovesBidiControlAndInvisible() {
        val cases = mapOf(
            "\u202Emoc.elgoog" to "moc.elgoog",
            "a\u2066b\u2069c" to "abc",
            "a‍b" to "ab",
            "tab\there" to "tab here",
            "line\nbreak" to "line break",
            "null\u0000byte" to "nullbyte",
            "bell\u0007" to "bell",
            "؜arabic mark" to "arabic mark",
            "keep spaces and émojis 🙂" to "keep spaces and émojis 🙂",
        )
        for ((input, expected) in cases) assertEquals(input, expected, SafeText.strip(input))
    }

    @Test
    fun singleLineCollapsesWhitespace() {
        assertEquals("a b c", SafeText.singleLine("  a\n\n b\t\tc \r\n"))
    }

    @Test
    fun pathSegments() {
        val cases = listOf(
            "abc123" to "abc123",
            "example.com" to "example.com",
            "a/b" to "a%2Fb",
            "a?b#c" to "a%3Fb%23c",
            "../x" to "..%2Fx",
            "a b" to "a%20b",
            "%2e%2e" to "%252e%252e",
            "bücher" to "b%C3%BCcher",
            "~user_-." to "~user_-.",
        )
        for ((input, expected) in cases) assertResult(input, PathSegment.encode(input), null, { it }, expected)
        assertResult("..", PathSegment.encode(".."), ValidationError.PathTraversal)
        assertResult(".", PathSegment.encode("."), ValidationError.PathTraversal)
        assertResult("", PathSegment.encode(""), ValidationError.Empty)
    }
}
