package com.doubleangels.nextdnsmanagement.core.validation

import com.doubleangels.nextdnsmanagement.core.text.SafeText

/** Parses text shared from another app (D8) into a domain to add to a list. */
public object SharedText {
    private const val MAX_INPUT = 8 * 1024
    private val URL = Regex("""(?i)\bhttps?://[^\s<>"']+""")
    private val TOKEN = Regex("""[^\s<>"'(),;]+""")

    /**
     * Prefers the first http(s) URL in the text, so "Look at https://a.example/x"
     * gives `a.example`. Otherwise takes the first word that is a valid domain.
     */
    public fun domainFrom(text: String): Validation<DomainName> {
        if (text.length > MAX_INPUT) return invalid(ValidationError.TooLong)
        val clean = SafeText.strip(text).trim()
        if (clean.isEmpty()) return invalid(ValidationError.Empty)
        URL.find(clean)?.let { return DomainName.parse(it.value.trimEnd('.', ',', ')', '!', '?')) }
        for (match in TOKEN.findAll(clean)) {
            val candidate = match.value.trimEnd('.', '!', '?', ':')
            val parsed = DomainName.parse(candidate)
            if (parsed is Validation.Valid) return parsed
        }
        return invalid(ValidationError.NotADomain)
    }
}

/** Validates a TLD against the catalog from `/security/tlds`. */
public object TldInput {
    public fun parse(input: String, catalog: Set<String>): Validation<String> {
        val text = input.trim().removePrefix(".")
        return when (val domain = DomainName.parse(text, minLabels = 1)) {
            is Validation.Invalid -> domain
            is Validation.Valid -> when {
                '.' in domain.value.ascii -> invalid(ValidationError.InvalidFormat)
                domain.value.ascii !in catalog -> invalid(ValidationError.UnknownTld)
                else -> valid(domain.value.ascii)
            }
        }
    }
}
