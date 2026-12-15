package com.doubleangels.nextdnsmanagement.core.stream

import okio.Buffer

/** One server-sent event. [id] is the last event ID in effect when it was dispatched. */
public data class SseEvent(val type: String, val data: String, val id: String?)

/**
 * An incremental server-sent events parser, following the WHATWG
 * `text/event-stream` rules.
 *
 * - Bytes can arrive split anywhere, including inside a UTF-8 character or
 *   between the `\r` and `\n` of a line ending. Lines are decoded whole.
 * - Lines end with `\n`, `\r\n` or `\r`. A leading byte order mark is skipped.
 * - Comment lines (`:`), unknown fields and `retry` values that are not plain
 *   digits are ignored. An `id` containing NUL is ignored.
 * - A line longer than [maxLineBytes] is not buffered. The event it belongs to
 *   is dropped whole and counted in [droppedEvents], so a hostile or broken
 *   stream cannot exhaust memory and a cut event is never delivered.
 */
public class SseParser(private val maxLineBytes: Int = DEFAULT_MAX_LINE) {

    private val line = Buffer()
    private var discardingLine = false
    private var afterCr = false
    private var atStart = true
    private var bomBytesSeen = 0

    private val data = StringBuilder()
    private var hasData = false
    private var type = ""
    private var eventCorrupt = false

    /** The ID sent with `?id=` on reconnect. */
    public var lastEventId: String? = null
        private set

    /** The reconnection delay the server asked for with `retry:`, if any. */
    public var retryMillis: Long? = null
        private set

    public var droppedEvents: Int = 0
        private set

    public fun feed(bytes: ByteArray, offset: Int = 0, length: Int = bytes.size): List<SseEvent> {
        val events = mutableListOf<SseEvent>()
        var i = offset
        val end = offset + length
        while (i < end) {
            val b = bytes[i++]
            if (atStart && skipBom(b)) continue
            when (b) {
                LF -> {
                    if (afterCr) afterCr = false else endLine(events)
                }
                CR -> {
                    afterCr = true
                    endLine(events)
                }
                else -> {
                    afterCr = false
                    if (discardingLine) continue
                    if (line.size >= maxLineBytes) {
                        line.clear()
                        discardingLine = true
                        eventCorrupt = true
                    } else {
                        line.writeByte(b.toInt())
                    }
                }
            }
        }
        return events
    }

    /** Clears the partial event after a dropped connection. The last event ID and retry value stay. */
    public fun resetConnection() {
        line.clear()
        discardingLine = false
        afterCr = false
        atStart = true
        bomBytesSeen = 0
        resetEvent()
    }

    /** Returns true while the byte is part of a leading UTF-8 BOM (EF BB BF). */
    private fun skipBom(b: Byte): Boolean {
        val expected = BOM[bomBytesSeen]
        if (b == expected) {
            bomBytesSeen++
            if (bomBytesSeen == BOM.size) atStart = false
            return true
        }
        atStart = false
        if (bomBytesSeen > 0) {
            // Not a BOM after all: keep what was swallowed.
            line.write(BOM, 0, bomBytesSeen)
        }
        return false
    }

    private fun endLine(events: MutableList<SseEvent>) {
        atStart = false
        if (discardingLine) {
            discardingLine = false
            return
        }
        val text = line.readUtf8()
        if (text.isEmpty()) {
            dispatch(events)
            return
        }
        if (text[0] == ':') return
        val colon = text.indexOf(':')
        val field = if (colon < 0) text else text.substring(0, colon)
        var value = if (colon < 0) "" else text.substring(colon + 1)
        if (value.startsWith(' ')) value = value.substring(1)
        when (field) {
            "event" -> type = value
            "data" -> {
                if (hasData) data.append('\n')
                data.append(value)
                hasData = true
            }
            "id" -> if ('\u0000' !in value) lastEventId = value
            "retry" -> if (value.isNotEmpty() && value.all { it in '0'..'9' }) retryMillis = value.toLongOrNull()
        }
    }

    private fun dispatch(events: MutableList<SseEvent>) {
        if (eventCorrupt) {
            droppedEvents++
        } else if (hasData) {
            events += SseEvent(type.ifEmpty { "message" }, data.toString(), lastEventId?.ifEmpty { null })
        }
        resetEvent()
    }

    private fun resetEvent() {
        data.setLength(0)
        hasData = false
        type = ""
        eventCorrupt = false
    }

    public companion object {
        /** A NextDNS log event is well under 2 KiB. 64 KiB leaves room without letting a stream grow memory. */
        public const val DEFAULT_MAX_LINE: Int = 64 * 1024
        private const val LF: Byte = '\n'.code.toByte()
        private const val CR: Byte = '\r'.code.toByte()
        private val BOM = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
    }
}
