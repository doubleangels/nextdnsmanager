package com.doubleangels.nextdnsmanagement.core.alerts

import com.doubleangels.nextdnsmanagement.core.api.AnalyticsRow
import com.doubleangels.nextdnsmanagement.core.api.LogEntry
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import java.time.Duration
import java.time.Instant

/** How often the summary notification comes. [period] is also the range it covers. */
public enum class SummaryFrequency(public val period: Duration?, public val apiFrom: String?) {
    Off(null, null),
    Daily(Duration.ofDays(1), "-24h"),
    Weekly(Duration.ofDays(7), "-7d"),
    ;

    /** True when a summary is due: never sent, or sent a full period ago. */
    public fun due(last: Instant?, now: Instant): Boolean {
        val period = period ?: return false
        return last == null || !now.isBefore(last.plus(period))
    }

    public companion object {
        public fun fromName(name: String?): SummaryFrequency = entries.firstOrNull { it.name == name } ?: Off
    }
}

/** Queries by status, from the status breakdown. A missing status counts as zero. */
public data class StatusTotals(val total: Long, val blocked: Long, val allowed: Long) {
    val resolved: Long get() = (total - blocked - allowed).coerceAtLeast(0)

    /** The blocked share from 0 to 1, or null when there were no queries. */
    val blockedShare: Double? get() = if (total > 0) blocked.toDouble() / total else null

    public companion object {
        public fun of(rows: List<AnalyticsRow>): StatusTotals = StatusTotals(
            total = rows.sumOf { it.queries },
            blocked = rows.filter { it.key == "blocked" }.sumOf { it.queries },
            allowed = rows.filter { it.key == "allowed" }.sumOf { it.queries },
        )
    }
}

/** A change from the previous period. [ratio] is null when the previous period had nothing to compare with. */
public data class Change(val current: Long, val previous: Long) {
    val ratio: Double? get() = if (previous > 0) (current - previous).toDouble() / previous else null
}

/**
 * A domain allowed for a while. A background job removes it from the allowlist
 * at [until]. Stored as one line, so preferences can keep a set of them.
 */
public data class TemporaryAllow(val account: AccountId, val profile: ProfileId, val domain: String, val until: Instant) {
    public fun encode(): String = listOf(account.value, profile.value, domain, until.toEpochMilli().toString()).joinToString(SEPARATOR)

    public fun expired(now: Instant): Boolean = !now.isBefore(until)

    public companion object {
        private const val SEPARATOR = "|"

        /** Null for anything that is not a line [encode] wrote. */
        public fun parse(line: String): TemporaryAllow? {
            val parts = line.split(SEPARATOR)
            if (parts.size != 4) return null
            val account = AccountId.parse(parts[0]).valueOrNull() ?: return null
            val profile = ProfileId.parse(parts[1]).valueOrNull() ?: return null
            val until = parts[3].toLongOrNull()?.let(Instant::ofEpochMilli) ?: return null
            if (parts[2].isBlank()) return null
            return TemporaryAllow(account, profile, parts[2], until)
        }
    }
}

/** A watched domain that showed up in the logs: how often, and from which devices. */
public data class WatchHit(val domain: String, val count: Int, val devices: List<String>, val last: Instant)

public object Watch {
    /** True when [domain] is [watched] or one of its subdomains. */
    public fun matches(domain: String, watched: String): Boolean {
        val d = domain.trimEnd('.').lowercase()
        val w = watched.trimEnd('.').lowercase()
        return d == w || d.endsWith(".$w")
    }

    /** One hit per watched domain seen in [entries] after [since], newest first. */
    public fun hits(entries: List<LogEntry>, watched: Collection<String>, since: Instant): List<WatchHit> =
        watched.mapNotNull { w ->
            val seen = entries.filter { it.timestamp.isAfter(since) && matches(it.domain, w) }
            if (seen.isEmpty()) return@mapNotNull null
            WatchHit(
                domain = w,
                count = seen.size,
                devices = seen.mapNotNull { it.device?.name ?: it.device?.id }.distinct(),
                last = seen.maxOf { it.timestamp },
            )
        }.sortedByDescending { it.last }
}
