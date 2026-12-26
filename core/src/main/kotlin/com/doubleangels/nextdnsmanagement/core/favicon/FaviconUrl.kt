package com.doubleangels.nextdnsmanagement.core.favicon

import okhttp3.HttpUrl

/**
 * Favicons from NextDNS's own favicon service, the one the web dashboard uses (D7, ADR 0008).
 * NextDNS already sees every domain the app shows, so no new party learns what the user looks at.
 *
 * The service takes the UTF-8 domain as hex and only the sizes 16, 32 and 48. It answers
 * `404` when it has no icon, and the app then keeps its monogram.
 */
public object FaviconUrl {
    /** The sizes the service accepts, in pixels. Any other value is a `400`. */
    public val SIZES: List<Int> = listOf(16, 32, 48)

    /** The smallest accepted size that covers [pixels], or the largest one. */
    public fun sizeFor(pixels: Int): Int = SIZES.firstOrNull { it >= pixels } ?: SIZES.last()

    /**
     * The icon URL for [domain] at least [pixels] wide, or null when there is nothing to look up.
     * A wildcard prefix (`*.`) and a trailing dot are dropped, and case is folded, so one
     * icon serves every spelling of a domain.
     */
    public fun of(domain: String, pixels: Int, dark: Boolean): HttpUrl? {
        val name = normalize(domain) ?: return null
        return HttpUrl.Builder()
            .scheme("https")
            .host(HOST)
            .addPathSegment("hex:" + hex(name) + ".png")
            .addQueryParameter("size", sizeFor(pixels).toString())
            .addQueryParameter("theme", if (dark) "dark" else "light")
            .build()
    }

    /** The cache key for [domain], or null when [of] would return null. */
    public fun normalize(domain: String): String? {
        val name = domain.trim().removePrefix("*.").trimEnd('.').lowercase()
        if (name.isEmpty() || name.length > MAX_LENGTH || name.any { it.isWhitespace() || it == '/' }) return null
        return name
    }

    private fun hex(value: String): String =
        value.encodeToByteArray().joinToString("") { byte -> (byte.toInt() and 0xFF).toString(16).padStart(2, '0') }

    /** The service's host. It is not in [com.doubleangels.nextdnsmanagement.core.net.ApiHosts], so no API key is ever sent here. */
    public const val HOST: String = "favicons.nextdns.io"

    private const val MAX_LENGTH = 253
}
