package com.doubleangels.nextdnsmanagement.core.lists

import com.doubleangels.nextdnsmanagement.core.api.ListEntry
import com.doubleangels.nextdnsmanagement.core.validation.DomainName
import com.doubleangels.nextdnsmanagement.core.validation.Validation

/** The domains found in pasted or imported text, and the lines that were not domains. */
public data class ParsedList(
    val domains: List<DomainName>,
    val rejected: List<String>,
    /** Domains whose line ended in `# off`, as [ListText.export] writes turned-off entries. */
    val off: Set<String> = emptySet(),
) {
    /** The entries to add, turned off where the text said so. */
    val entries: List<ListEntry> get() = domains.map { ListEntry(it.ascii, active = it.ascii !in off) }
}

/**
 * Plain text for lists: one domain per line. Import also takes hosts-file lines
 * (`0.0.0.0 ads.example.com`), commas and spaces, and skips `#` and `!` comments,
 * so most blocklist files paste in as they are.
 */
public object ListText {

    public fun parse(text: String): ParsedList {
        val domains = LinkedHashMap<String, DomainName>()
        val rejected = mutableListOf<String>()
        val off = mutableSetOf<String>()
        for (raw in text.lineSequence()) {
            val line = raw.substringBefore('#').trim()
            if (line.isEmpty() || line.startsWith("!")) continue
            val lineOff = raw.substringAfter('#', "").trim().equals("off", ignoreCase = true)
            line.split(',', ' ', '\t', ';').map(String::trim).filter(String::isNotEmpty).let(::dropHostsAddress).forEach { token ->
                when (val parsed = DomainName.parse(token)) {
                    is Validation.Valid -> {
                        domains.putIfAbsent(parsed.value.ascii, parsed.value)
                        if (lineOff) off += parsed.value.ascii
                    }
                    is Validation.Invalid -> rejected += token
                }
            }
        }
        return ParsedList(domains.values.toList(), rejected, off)
    }

    /** One domain per line, in list order. Turned-off entries are kept, marked with a comment. */
    public fun export(entries: List<ListEntry>): String = entries.joinToString(separator = "\n", postfix = "\n") {
        if (it.active) it.domain else "${it.domain} # off"
    }

    /** A hosts-file line starts with the address the domain maps to. That address is not an entry. */
    private fun dropHostsAddress(tokens: List<String>): List<String> =
        if (tokens.size > 1 && tokens[0] in HOSTS_ADDRESSES) tokens.drop(1) else tokens

    private val HOSTS_ADDRESSES = setOf("0.0.0.0", "127.0.0.1", "::", "::1", "::0")
}
