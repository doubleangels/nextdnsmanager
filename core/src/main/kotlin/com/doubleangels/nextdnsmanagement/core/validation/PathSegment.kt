package com.doubleangels.nextdnsmanagement.core.validation

/**
 * Encodes one URL path segment. Every value that goes into an API path (profile
 * IDs, domains, rewrite IDs) passes through here, so a value can never add a
 * path segment or walk up the path.
 */
public object PathSegment {

    private const val UNRESERVED = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"
    private val HEX = "0123456789ABCDEF".toCharArray()

    public fun encode(segment: String): Validation<String> {
        if (segment.isEmpty()) return invalid(ValidationError.Empty)
        if (segment == "." || segment == "..") return invalid(ValidationError.PathTraversal)
        val bytes = segment.toByteArray(Charsets.UTF_8)
        val out = StringBuilder(bytes.size)
        for (b in bytes) {
            val c = (b.toInt() and 0xFF)
            if (c < 0x80 && UNRESERVED.indexOf(c.toChar()) >= 0) {
                out.append(c.toChar())
            } else {
                out.append('%').append(HEX[c shr 4]).append(HEX[c and 0x0F])
            }
        }
        return valid(out.toString())
    }
}
