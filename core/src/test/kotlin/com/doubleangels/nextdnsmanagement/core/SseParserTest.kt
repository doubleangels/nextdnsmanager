package com.doubleangels.nextdnsmanagement.core

import com.doubleangels.nextdnsmanagement.core.stream.SseEvent
import com.doubleangels.nextdnsmanagement.core.stream.SseParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SseParserTest {

    private fun SseParser.all(vararg chunks: ByteArray): List<SseEvent> = chunks.flatMap { feed(it) }

    private fun SseParser.text(vararg chunks: String): List<SseEvent> = all(*chunks.map { it.toByteArray() }.toTypedArray())

    @Test
    fun recordedNextDnsFrame() {
        val events = SseParser().text("id: 64vk\ndata: {\"domain\":\"example.com\"}\n\n")
        assertEquals(listOf(SseEvent("message", "{\"domain\":\"example.com\"}", "64vk")), events)
    }

    @Test
    fun linesSplitAnywhere() {
        val frame = "id: 1\ndata: hello\n\nid: 2\ndata: world\n\n".toByteArray()
        for (cut in 1 until frame.size) {
            val events = SseParser().all(frame.copyOfRange(0, cut), frame.copyOfRange(cut, frame.size))
            assertEquals("cut at $cut", listOf("hello", "world"), events.map { it.data })
            assertEquals(listOf("1", "2"), events.map { it.id })
        }
    }

    @Test
    fun byteByByteKeepsMultibyteCharacters() {
        val bytes = "data: bücher ✓ 🙂\n\n".toByteArray()
        val parser = SseParser()
        val events = bytes.flatMap { parser.feed(byteArrayOf(it)) }
        assertEquals("bücher ✓ 🙂", events.single().data)
    }

    @Test
    fun everyLineEnding() {
        assertEquals("a", SseParser().text("data: a\r\n\r\n").single().data)
        assertEquals("a", SseParser().text("data: a\r\r").single().data)
        // CR at the end of one chunk and LF at the start of the next is one line ending.
        val split = SseParser()
        assertTrue(split.text("data: a\r").isEmpty())
        assertTrue(split.text("\n").isEmpty())
        assertEquals("a", split.text("\r\n").single().data)
    }

    @Test
    fun commentsFieldsAndDefaults() {
        val events = SseParser().text(
            ": keep-alive\n",
            "event: custom\ndata:no space\ndata:  two spaces\nunknown: x\nid\n\n",
            "data\n\n",
        )
        assertEquals(SseEvent("custom", "no space\n two spaces", null), events[0])
        assertEquals(SseEvent("message", "", null), events[1])
    }

    @Test
    fun blankEventsAreNotDispatchedButIdsPersist() {
        val parser = SseParser()
        assertTrue(parser.text("id: 7\n\n").isEmpty())
        assertEquals("7", parser.lastEventId)
        assertEquals("7", parser.text("data: x\n\n").single().id)
        assertTrue(parser.text("id: bad\u0000id\n\n").isEmpty())
        assertEquals("ID with NUL is ignored", "7", parser.lastEventId)
    }

    @Test
    fun retry() {
        val parser = SseParser()
        assertNull(parser.retryMillis)
        parser.text("retry: 3000\n\n")
        assertEquals(3000L, parser.retryMillis)
        parser.text("retry: 1e3\nretry: -5\nretry:\n\n")
        assertEquals(3000L, parser.retryMillis)
    }

    @Test
    fun byteOrderMarkIsSkippedOnlyAtTheStart() {
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        assertEquals("a", SseParser().all(bom, "data: a\n\n".toByteArray()).single().data)
        // A partial BOM is data.
        val partial = SseParser().all(byteArrayOf(0xEF.toByte()), "data: a\n\n".toByteArray())
        assertTrue(partial.isEmpty())
    }

    @Test
    fun oversizeLineDropsItsWholeEvent() {
        val parser = SseParser(maxLineBytes = 16)
        val events = parser.text(
            "id: 1\ndata: ${"x".repeat(100)}\ndata: tail\n\n",
            "id: 2\ndata: fine\n\n",
        )
        assertEquals(listOf("fine"), events.map { it.data })
        assertEquals(1, parser.droppedEvents)
        assertEquals("2", parser.lastEventId)
    }

    @Test
    fun resetDropsAPartialEventButKeepsTheId() {
        val parser = SseParser()
        parser.text("id: 9\n\ndata: half")
        parser.resetConnection()
        assertEquals(listOf("new"), parser.text("data: new\n\n").map { it.data })
        assertEquals("9", parser.lastEventId)
    }
}
