package com.doubleangels.nextdnsmanagement.core.api

import com.doubleangels.nextdnsmanagement.core.model.RecreationWindow
import com.doubleangels.nextdnsmanagement.core.model.Weekday
import java.time.Instant

// Server strings shown to the user are cleaned with SafeText when parsed. IDs,
// domains and other values that are sent back to the API are kept as they are.

// ---- Setup ----

public data class LinkedIp(
    val servers: List<String>,
    val ip: String?,
    val ddns: String?,
    /** Part of the URL that links an IP without the API key. Treat it as a secret. */
    val updateToken: String?,
) {
    override fun toString(): String = "LinkedIp(servers=$servers, ip=$ip, ddns=$ddns, updateToken=${if (updateToken == null) "null" else "…"})"
}

public data class Setup(
    val ipv4: List<String>,
    val ipv6: List<String>,
    val linkedIp: LinkedIp?,
    val dnscrypt: String?,
)

// ---- Sharing ----

public data class Member(val email: String, val role: String, val pending: Boolean)

// ---- Security, privacy, parental control ----

/**
 * The security section. [toggles] keeps every boolean the server sends, in its
 * order, including ones this app version does not know (M0.2 finding 5).
 */
public data class Security(val toggles: Map<String, Boolean>, val tlds: List<String>)

public data class BlocklistRef(
    val id: String,
    val name: String?,
    val website: String?,
    val entries: Long?,
    val updatedOn: Instant?,
    val description: String?,
)

public data class Privacy(
    val toggles: Map<String, Boolean>,
    val blocklists: List<BlocklistRef>,
    val natives: List<String>,
)

public data class ParentalItem(val id: String, val active: Boolean, val recreation: Boolean, val website: String?)

/**
 * The recreation schedule. A day the server holds with a time this app cannot
 * represent (off the 30 minute grid, or the server-accepted `25:00:00` of M0.2
 * finding 2) is listed in [unreadable] instead of being dropped silently.
 */
public data class RecreationSchedule(
    val days: Map<Weekday, RecreationWindow>,
    val timezone: String?,
    val unreadable: Set<Weekday>,
)

public data class ParentalControl(
    val toggles: Map<String, Boolean>,
    val services: List<ParentalItem>,
    val categories: List<ParentalItem>,
    val recreation: RecreationSchedule,
)

// ---- Lists and rewrites ----

public data class ListEntry(val domain: String, val active: Boolean)

public enum class ListKind(public val wire: String) { Denylist("denylist"), Allowlist("allowlist") }

public data class Rewrite(val id: String, val name: String, val type: String, val content: String)

// ---- Settings ----

public data class LogSettings(
    val enabled: Boolean,
    val dropIp: Boolean,
    val dropDomain: Boolean,
    val retentionSeconds: Long?,
    val location: String?,
)

public data class Performance(val ecs: Boolean, val cacheBoost: Boolean, val cnameFlattening: Boolean)

/** [toggles] holds the top-level booleans: `bav` (age verification), `web3`, `csam` and any new ones. */
public data class Settings(
    val logs: LogSettings,
    val blockPage: Boolean,
    val performance: Performance,
    val toggles: Map<String, Boolean>,
)

// ---- Logs ----

public data class LogReason(val id: String, val name: String)

public data class LogDevice(val id: String, val name: String?, val model: String?)

public data class LogEntry(
    val timestamp: Instant,
    val domain: String,
    val root: String?,
    val tracker: String?,
    val encrypted: Boolean,
    val protocol: String?,
    val clientIp: String?,
    val status: String,
    val reasons: List<LogReason>,
    val device: LogDevice?,
    /** The record type, such as `AAAA`. Only in raw logs. */
    val type: String? = null,
    /** Whether the answer was DNSSEC-validated. Only in raw logs. */
    val dnssec: Boolean? = null,
)

public data class LogPage(val entries: List<LogEntry>, val cursor: String?, val streamId: String?)

// ---- Analytics ----

/**
 * One row of an analytics breakdown. [key] identifies the row (a status, a
 * domain, an IP, a protocol, `true`/`false` for DNSSEC and encryption) and
 * [label] is the readable name when the API gives one. Fields that only some
 * breakdowns have are null elsewhere.
 */
public data class AnalyticsRow(
    val key: String,
    val label: String?,
    val queries: Long,
    val root: String? = null,
    val tracker: String? = null,
    val network: IpNetwork? = null,
    val geo: IpGeo? = null,
    val domains: List<String> = emptyList(),
)

public data class IpNetwork(val cellular: Boolean, val vpn: Boolean, val isp: String?, val asn: Long?)

public data class IpGeo(val countryCode: String?, val country: String?, val city: String?, val latitude: Double?, val longitude: Double?)

public data class AnalyticsPage(val rows: List<AnalyticsRow>, val cursor: String?)

/** A time series: each row's [SeriesRow.queries] lines up with [times]. */
public data class SeriesRow(val key: String, val label: String?, val queries: List<Long>)

public data class AnalyticsSeries(val rows: List<SeriesRow>, val times: List<Instant>, val intervalSeconds: Long?)

// ---- Catalogs ----

public data class CatalogItem(val id: String, val website: String?)

public data class Tld(val id: String, val spamhausScore: Int)

public data class TrackerCompany(val name: String, val description: String?, val privacyUrl: String?)

public data class Tracker(val id: String, val name: String, val category: String?, val website: String?, val company: TrackerCompany?)
