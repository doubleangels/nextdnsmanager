package com.doubleangels.nextdnsmanagement.core.validation

import com.doubleangels.nextdnsmanagement.core.text.SafeText
import java.net.IDN

/**
 * A validated domain in ASCII (punycode) form, lowercase, without a trailing dot.
 * This is the form sent to the API. Use [unicode] for display.
 */
@JvmInline
public value class DomainName private constructor(public val ascii: String) {

    /** Display form. Punycode labels are decoded. Show [ascii] next to it when they differ. */
    public val unicode: String get() = IDN.toUnicode(ascii, IDN.USE_STD3_ASCII_RULES)

    public val isInternationalized: Boolean get() = ascii.split('.').any { it.startsWith("xn--") }

    override fun toString(): String = ascii

    public companion object {
        private const val MAX_INPUT = 2048
        private const val MAX_LENGTH = 253
        private const val MAX_LABEL = 63

        /**
         * Parses what a user typed or pasted. Accepts a URL and keeps only its
         * host, so `https://user@www.example.com:8443/a?b#c` becomes `www.example.com`.
         * A leading `*.` is dropped, because NextDNS lists already cover subdomains.
         *
         * @param minLabels 2 for list entries and hostnames, 1 for single labels such as TLDs.
         */
        public fun parse(input: String, minLabels: Int = 2): Validation<DomainName> {
            if (input.length > MAX_INPUT) return invalid(ValidationError.TooLong)
            var host = SafeText.strip(input).trim()
            if (host.isEmpty()) return invalid(ValidationError.Empty)

            host = hostOf(host)
            if (host.startsWith("*.")) host = host.substring(2)
            if (host.endsWith(".")) host = host.dropLast(1)
            if (host.isEmpty()) return invalid(ValidationError.Empty)
            if (host.any { it.isWhitespace() }) return invalid(ValidationError.InvalidCharacters)
            if (host.startsWith("[") || IpLiteral.isIpv4(host) || IpLiteral.isIpv6(host)) {
                return invalid(ValidationError.IpAddressNotAllowed)
            }

            if (host.all { it.code < 0x80 }) return fromAscii(host.lowercase(), minLabels)
            val ascii = try {
                IDN.toASCII(host, IDN.USE_STD3_ASCII_RULES).lowercase()
            } catch (_: IllegalArgumentException) {
                return invalid(ValidationError.InvalidCharacters)
            }
            return fromAscii(ascii, minLabels)
        }

        private fun fromAscii(ascii: String, minLabels: Int): Validation<DomainName> {
            if (ascii.isEmpty()) return invalid(ValidationError.Empty)
            if (ascii.length > MAX_LENGTH) return invalid(ValidationError.NameTooLong)
            val labels = ascii.split('.')
            if (labels.any { it.isEmpty() }) return invalid(ValidationError.InvalidFormat)
            if (labels.any { it.length > MAX_LABEL }) return invalid(ValidationError.LabelTooLong)
            for (label in labels) {
                if (!label.all { it in 'a'..'z' || it in '0'..'9' || it == '-' }) {
                    return invalid(ValidationError.InvalidCharacters)
                }
                if (label.startsWith("-") || label.endsWith("-")) return invalid(ValidationError.InvalidFormat)
            }
            if (labels.size < minLabels) return invalid(ValidationError.NotADomain)
            // A numeric last label is an IP-like string, not a domain.
            if (labels.last().all { it in '0'..'9' }) return invalid(ValidationError.IpAddressNotAllowed)
            return valid(DomainName(ascii))
        }

        /** Strips scheme, user info, port, path, query and fragment. */
        private fun hostOf(text: String): String {
            var s = text
            val scheme = s.indexOf("://")
            if (scheme in 1..20 && s.substring(0, scheme).all { it.isLetterOrDigit() || it in "+-." }) {
                s = s.substring(scheme + 3)
            }
            val end = s.indexOfFirst { it == '/' || it == '?' || it == '#' }
            if (end >= 0) s = s.substring(0, end)
            val at = s.lastIndexOf('@')
            if (at >= 0) s = s.substring(at + 1)
            if (s.startsWith("[")) return s // IPv6 literal, rejected by the caller
            val colon = s.lastIndexOf(':')
            if (colon >= 0 && s.substring(colon + 1).all { it in '0'..'9' }) s = s.substring(0, colon)
            return s
        }
    }
}
