package com.doubleangels.nextdnsmanagement.core.text

/**
 * Cleans text before it is shown or validated.
 *
 * Bidirectional controls can make a domain read differently from what it is
 * (for example `moc.elgoog` shown as `google.com`), so they are always removed.
 * Other control and invisible formatting characters are removed too.
 */
public object SafeText {

    /**
     * Removes control, bidi and zero-width characters. Line breaks and tabs become
     * spaces rather than disappearing, so `a.com\nb.com` cannot turn into `a.comb.com`.
     */
    public fun strip(input: String): String {
        val out = StringBuilder(input.length)
        var i = 0
        while (i < input.length) {
            val cp = input.codePointAt(i)
            when {
                cp == '\n'.code || cp == '\r'.code || cp == '\t'.code -> out.append(' ')
                !isUnsafe(cp) -> out.appendCodePoint(cp)
            }
            i += Character.charCount(cp)
        }
        return out.toString()
    }

    /** Collapses runs of whitespace to one space and trims, after [strip]. */
    public fun singleLine(input: String): String =
        strip(input)
            .trim()
            .replace(WHITESPACE_RUN, " ")

    /** True when the code point is a control, bidi or invisible formatting character. */
    public fun isUnsafe(cp: Int): Boolean = when {
        cp in BIDI_CONTROLS -> true
        cp in INVISIBLE -> true
        Character.getType(cp) == Character.CONTROL.toInt() -> true
        Character.getType(cp) == Character.FORMAT.toInt() -> true
        else -> false
    }

    private val WHITESPACE_RUN = Regex("\\s+")

    private val BIDI_CONTROLS: Set<Int> = setOf(
        0x061C, 0x200E, 0x200F,
        0x202A, 0x202B, 0x202C, 0x202D, 0x202E,
        0x2066, 0x2067, 0x2068, 0x2069,
    )

    private val INVISIBLE: Set<Int> = setOf(0x00AD, 0x180E, 0x200B, 0x200C, 0x200D, 0x2060, 0xFEFF)
}
