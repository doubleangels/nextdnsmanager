package com.doubleangels.nextdnsmanagement.core.insights

import com.doubleangels.nextdnsmanagement.core.api.LogEntry
import java.time.Duration
import java.time.Instant

/** A name with how often it appeared, most frequent first. */
public data class Tally(val key: String, val label: String, val count: Int)

/** One hour of a 24 hour activity strip. [start] is the hour's first instant. */
public data class HourBucket(val start: Instant, val total: Int, val blocked: Int)

/**
 * What a sample of recent queries says about one domain or one device: how often it was
 * asked for, how much was blocked, by which devices, over which protocols, for which
 * reasons, and when. Built from the logs alone, so it covers what the sample covers and
 * [sampled] says how many queries that was.
 */
public data class Insight(
    val sampled: Int,
    val blocked: Int,
    val allowed: Int,
    val errors: Int,
    val encrypted: Int,
    val firstSeen: Instant?,
    val lastSeen: Instant?,
    val devices: List<Tally>,
    val protocols: List<Tally>,
    val reasons: List<Tally>,
    /** Domains in the sample, other than the one asked about, such as its subdomains. */
    val domains: List<Tally>,
    val hours: List<HourBucket>,
    /** True when the sample filled its page, so older queries were left out. */
    val truncated: Boolean,
) {
    val resolved: Int get() = sampled - blocked - allowed - errors
    val blockedShare: Double get() = if (sampled == 0) 0.0 else blocked.toDouble() / sampled
    val encryptedShare: Double get() = if (sampled == 0) 0.0 else encrypted.toDouble() / sampled

    public companion object {
        /** Builds the insight. [exclude] is the domain the screen is about, left out of [domains]. */
        public fun of(entries: List<LogEntry>, now: Instant, pageSize: Int, exclude: String? = null): Insight {
            val hourStart = now.truncatedTo(java.time.temporal.ChronoUnit.HOURS)
            val hours = (23 downTo 0).map { back ->
                val start = hourStart.minus(Duration.ofHours(back.toLong()))
                val end = start.plus(Duration.ofHours(1))
                val inHour = entries.filter { !it.timestamp.isBefore(start) && it.timestamp.isBefore(end) }
                HourBucket(start, inHour.size, inHour.count { it.status == "blocked" })
            }
            return Insight(
                sampled = entries.size,
                blocked = entries.count { it.status == "blocked" },
                allowed = entries.count { it.status == "allowed" },
                errors = entries.count { it.status == "error" },
                encrypted = entries.count { it.encrypted },
                firstSeen = entries.minOfOrNull { it.timestamp },
                lastSeen = entries.maxOfOrNull { it.timestamp },
                devices = tally(entries.mapNotNull { e -> e.device?.let { it.id to (it.name ?: it.id) } }),
                protocols = tally(entries.mapNotNull { e -> e.protocol?.let { it to it } }),
                reasons = tally(entries.flatMap { e -> e.reasons.map { it.id to it.name } }),
                domains = tally(entries.filter { it.domain != exclude }.map { it.domain to it.domain }),
                hours = hours,
                truncated = entries.size >= pageSize,
            )
        }

        private fun tally(pairs: List<Pair<String, String>>): List<Tally> =
            pairs.groupBy { it.first }
                .map { (key, all) -> Tally(key, all.first().second, all.size) }
                .sortedWith(compareByDescending<Tally> { it.count }.thenBy { it.label })
    }
}
