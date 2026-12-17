package com.doubleangels.nextdnsmanagement.core.share

import com.doubleangels.nextdnsmanagement.core.validation.DomainName
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull

/**
 * Text another app shared with this one (D8). It is untrusted input, so only
 * the first 4 KiB are read and only a validated domain comes out.
 */
public object SharedText {
    private const val MAX_READ = 4096
    private const val MAX_CANDIDATES = 4
    private val SPLIT = Regex("\\s+")
    private const val WRAPPERS = "<>\"'()[]{},;!?"

    /**
     * The domain of the first link in [text], or of the first word that is a
     * domain, followed by its parent domains down to two labels, so the user
     * can block `example.com` from a link to `ads.cdn.example.com`. Empty when
     * nothing in the text is a domain.
     */
    public fun candidates(text: String?): List<DomainName> {
        if (text.isNullOrBlank()) return emptyList()
        val words = text.take(MAX_READ).split(SPLIT).map { it.trim { c -> c in WRAPPERS } }.filter { it.isNotEmpty() }
        val link = words.firstNotNullOfOrNull { word -> if ("://" in word) DomainName.parse(word).valueOrNull() else null }
        val host = link ?: words.firstNotNullOfOrNull { word ->
            // A trailing full stop ends a sentence, not a domain.
            if ('.' in word.trimEnd('.')) DomainName.parse(word.trimEnd('.')).valueOrNull() else null
        } ?: return emptyList()
        val labels = host.ascii.split('.')
        return (0..labels.size - 2)
            .map { labels.drop(it).joinToString(".") }
            .mapNotNull { DomainName.parse(it).valueOrNull() }
            .take(MAX_CANDIDATES)
    }
}
