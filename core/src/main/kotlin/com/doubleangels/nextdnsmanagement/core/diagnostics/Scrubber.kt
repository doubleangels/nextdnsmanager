package com.doubleangels.nextdnsmanagement.core.diagnostics

/**
 * Removes what must never leave the device in a crash report or a diagnostics
 * export (section 7.5): API keys and other secrets, domains, URLs, IP addresses,
 * email addresses, and any [known] value such as profile IDs and names.
 *
 * Stack traces keep their class and file names, which are needed to read them.
 */
public class Scrubber(known: Collection<String> = emptyList()) {
    private val known: List<String> = known.filter { it.length >= MIN_KNOWN }.distinct().sortedByDescending { it.length }

    public fun scrub(text: String): String {
        var out = text
        for (value in known) out = out.replace(value, REDACTED, ignoreCase = true)
        out = URL.replace(out, "<url>")
        out = EMAIL.replace(out, "<email>")
        out = IPV6.replace(out) { if (it.value.contains("::") || it.value.count { c -> c == ':' } >= 3) "<ip>" else it.value }
        out = IPV4.replace(out, "<ip>")
        out = DOMAIN.replace(out) { if (isCodeName(it.value)) it.value else "<domain>" }
        out = SECRET.replace(out) { if (it.value.any(Char::isDigit) && it.value.any(Char::isLetter)) "<secret>" else it.value }
        return out
    }

    private fun isCodeName(name: String): Boolean {
        val lower = name.lowercase()
        if (CODE_PREFIXES.any { lower.startsWith(it) }) return true
        // A source file in a stack frame, such as MainActivity.kt.
        val last = lower.substringAfterLast('.')
        return (last == "kt" || last == "java") && name.first().isUpperCase()
    }

    public companion object {
        public const val REDACTED: String = "<redacted>"
        private const val MIN_KNOWN = 3

        private val URL = Regex("""\b[a-zA-Z][a-zA-Z0-9+.-]*://\S+""")
        private val EMAIL = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")
        private val IPV6 = Regex("""(?<![\w:])(?:[0-9A-Fa-f]{0,4}:){2,7}[0-9A-Fa-f]{0,4}(?![\w:])""")
        private val IPV4 = Regex("""\b(?:\d{1,3}\.){3}\d{1,3}\b""")
        private val DOMAIN = Regex("""\b(?:[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?\.)+[A-Za-z]{2,63}\b""")
        private val SECRET = Regex("""\b[A-Za-z0-9_-]{24,}\b""")

        /** Packages whose names look like domains but belong to code in stack traces. */
        private val CODE_PREFIXES = listOf(
            "com.doubleangels.", "java.", "javax.", "jdk.", "kotlin.", "kotlinx.", "android.", "androidx.",
            "com.android.", "com.google.android.", "dalvik.", "libcore.", "sun.", "okhttp3.", "okio.", "io.sentry.", "org.json.",
        )
    }
}
