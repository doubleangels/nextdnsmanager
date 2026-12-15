package com.doubleangels.nextdnsmanagement.core.validation

/**
 * Strict IP literal parsing without any name lookup. `java.net.InetAddress`
 * resolves anything that is not a literal, so it is never used on user input.
 */
public object IpLiteral {

    /** Dotted quad with four decimal parts, 0 to 255, no leading zeros. */
    public fun isIpv4(text: String): Boolean {
        val parts = text.split('.')
        if (parts.size != 4) return false
        return parts.all { p ->
            p.isNotEmpty() && p.length <= 3 && p.all { it in '0'..'9' } &&
                (p.length == 1 || p[0] != '0') && p.toInt() <= 255
        }
    }

    /** RFC 4291 text form, with `::` compression and an optional trailing IPv4 part. No zone IDs. */
    public fun isIpv6(text: String): Boolean {
        if (text.isEmpty() || text.length > 45 || '%' in text) return false
        val doubleColon = text.indexOf("::")
        if (doubleColon >= 0 && text.indexOf("::", doubleColon + 1) >= 0) return false

        fun groups(part: String): List<String>? = if (part.isEmpty()) emptyList() else part.split(':')

        val head: List<String>
        val tail: List<String>
        if (doubleColon >= 0) {
            head = groups(text.substring(0, doubleColon)) ?: return false
            tail = groups(text.substring(doubleColon + 2)) ?: return false
        } else {
            head = text.split(':')
            tail = emptyList()
        }
        val all = head + tail
        var units = 0
        for ((index, g) in all.withIndex()) {
            val last = index == all.lastIndex
            if (last && '.' in g) {
                if (!isIpv4(g)) return false
                units += 2
            } else {
                if (g.isEmpty() || g.length > 4 || !g.all { it.isHexDigit() }) return false
                units += 1
            }
        }
        return if (doubleColon >= 0) units <= 7 else units == 8
    }

    private fun Char.isHexDigit(): Boolean = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'
}
