package com.doubleangels.nextdnsmanagement.core.analytics

import com.doubleangels.nextdnsmanagement.core.api.AnalyticsMetric
import com.doubleangels.nextdnsmanagement.core.api.AnalyticsPage
import com.doubleangels.nextdnsmanagement.core.api.AnalyticsQuery
import com.doubleangels.nextdnsmanagement.core.api.AnalyticsRow
import com.doubleangels.nextdnsmanagement.core.api.AnalyticsSeries
import com.doubleangels.nextdnsmanagement.core.api.NextDnsApi
import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.net.ApiResult
import com.doubleangels.nextdnsmanagement.core.net.map
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import java.time.Duration
import java.time.Instant

/** The period the Overview covers, and the bucket size of its chart. */
public sealed interface TimeRange {
    /** What the API takes as `from`: a relative time such as `-7d`, or an ISO 8601 time. */
    public val from: String

    /** Null means now. */
    public val to: String?

    public val intervalSeconds: Long

    /** The same length of time just before this range, as API `from` and `to`, for comparisons. */
    public val previous: Pair<String, String>?
}

/** The ranges offered as segmented buttons, with the bucket sizes the old app used. */
public enum class PresetRange(override val from: String, override val intervalSeconds: Long, private val earlier: String?) : TimeRange {
    Hour("-1h", 300, "-2h"),
    Day("-24h", 3_600, "-48h"),
    Week("-7d", 21_600, "-14d"),
    Month("-30d", 86_400, "-60d"),
    Quarter("-90d", 259_200, "-180d"),

    /** Everything NextDNS keeps: two years at most. Nothing comes before it, so no comparison. */
    All("-2y", 1_209_600, null),
    ;

    override val to: String? get() = null

    override val previous: Pair<String, String>? get() = earlier?.let { it to from }
}

/** A range picked in the date range picker. The bucket size keeps the chart at 60 points or fewer. */
public data class CustomRange(val start: Instant, val end: Instant) : TimeRange {
    init {
        require(end.isAfter(start)) { "a range must end after it starts" }
    }

    override val from: String get() = start.toString()
    override val to: String get() = end.toString()
    override val previous: Pair<String, String> get() = start.minus(Duration.between(start, end)).toString() to start.toString()
    override val intervalSeconds: Long
        get() {
            val span = Duration.between(start, end).seconds
            return INTERVALS.firstOrNull { span / it <= MAX_POINTS } ?: INTERVALS.last()
        }

    private companion object {
        const val MAX_POINTS = 60
        val INTERVALS = listOf(3_600L, 10_800, 21_600, 43_200, 86_400, 172_800, 259_200, 604_800, 1_209_600, 2_592_000)
    }
}

/**
 * What the Overview shows. [device] narrows every breakdown except the device
 * list itself, which feeds the device filter. [root] groups domains by their
 * registrable root (`root=true`) and only applies to the two domain lists.
 */
public data class OverviewFilter(
    val range: TimeRange = PresetRange.Week,
    val device: String? = null,
    val root: Boolean = false,
)

/** One part of the Overview, which loads and fails on its own. */
public sealed interface Section<out T> {
    public data object Loading : Section<Nothing>

    public data class Ready<out T>(val value: T) : Section<T>

    public data class Failed(val error: AppError) : Section<Nothing>

    public val valueOrNull: T? get() = (this as? Ready<T>)?.value
}

/** The breakdowns on the Overview. Two of them read the same metric with a different status. */
public enum class Breakdown(
    public val metric: AnalyticsMetric,
    internal val status: String? = null,
    internal val limit: Int? = null,
) {
    Status(AnalyticsMetric.Status),
    Domains(AnalyticsMetric.Domains, limit = TOP),
    BlockedDomains(AnalyticsMetric.Domains, status = "blocked", limit = TOP),
    Reasons(AnalyticsMetric.Reasons),
    Devices(AnalyticsMetric.Devices),
    ClientIps(AnalyticsMetric.Ips, limit = TOP),
    Protocols(AnalyticsMetric.Protocols),
    Encryption(AnalyticsMetric.Encryption),
    Dnssec(AnalyticsMetric.Dnssec),
    IpVersions(AnalyticsMetric.IpVersions),
    QueryTypes(AnalyticsMetric.QueryTypes),
    Countries(AnalyticsMetric.Countries),
    Companies(AnalyticsMetric.Gafam),
    ;

    internal fun query(filter: OverviewFilter): AnalyticsQuery = AnalyticsQuery(
        from = filter.range.from,
        to = filter.range.to,
        // The device list fills the device filter, so it must not be narrowed by it.
        device = filter.device.takeIf { this != Devices },
        status = status,
        root = filter.root && metric == AnalyticsMetric.Domains,
        limit = limit,
    )
}

private const val TOP = 10

/** Every section of the Overview at one moment. */
public data class Overview(
    val breakdowns: Map<Breakdown, Section<List<AnalyticsRow>>>,
    val series: Section<AnalyticsSeries>,
    /** Queries by status in the period before, for comparison. Its failure stays quiet. */
    val previous: Section<List<AnalyticsRow>> = Section.Loading,
) {
    public operator fun get(breakdown: Breakdown): Section<List<AnalyticsRow>> = breakdowns[breakdown] ?: Section.Loading

    /** Queries by status (`default`, `blocked`, `allowed`), when the status breakdown has loaded. */
    public val totals: Map<String, Long>?
        get() = this[Breakdown.Status].valueOrNull?.associate { it.key to it.queries }

    /** [totals] for the period before, when loaded. */
    public val previousTotals: Map<String, Long>?
        get() = previous.valueOrNull?.associate { it.key to it.queries }

    /** True once no section is still loading. */
    public val settled: Boolean get() = series != Section.Loading && Breakdown.entries.all { this[it] != Section.Loading }

    public companion object {
        public val Loading: Overview = Overview(emptyMap(), Section.Loading)
    }
}

/**
 * Loads the Overview for one profile and filter, at most [permits] requests at a
 * time (section 6.3), and emits after every section so each part shows as soon as
 * it arrives. GET requests are retried by the client, so nothing retries here.
 */
public class OverviewLoader(private val api: NextDnsApi, permits: Int = 4) {

    private val limiter = Semaphore(permits)

    /**
     * Sections start from [previous] when given, so a refresh keeps showing the
     * last values until new ones arrive instead of flashing skeletons.
     */
    public fun load(profile: ProfileId, filter: OverviewFilter, previous: Overview? = null): Flow<Overview> = channelFlow {
        var current = previous ?: Overview.Loading
        val guard = Mutex()
        send(current)
        suspend fun ProducerScope<Overview>.update(change: (Overview) -> Overview) = guard.withLock {
            current = change(current)
            send(current)
        }
        launch {
            val query = AnalyticsQuery(from = filter.range.from, to = filter.range.to, device = filter.device)
            val result = limiter.withPermit { api.series(profile, AnalyticsMetric.Status, query, filter.range.intervalSeconds) }
            update { it.copy(series = result.toSection()) }
        }
        filter.range.previous?.let { (from, to) -> launch {
            val query = AnalyticsQuery(from = from, to = to, device = filter.device)
            val section = limiter.withPermit { api.analytics(profile, AnalyticsMetric.Status, query) }.rows()
            update { it.copy(previous = section) }
        } }
        Breakdown.entries.forEach { breakdown ->
            launch {
                val section = limiter.withPermit { api.analytics(profile, breakdown.metric, breakdown.query(filter)) }.rows()
                update { it.copy(breakdowns = it.breakdowns + (breakdown to section)) }
            }
        }
    }

    /** The domains one blocking reason blocked, for the reason drill-down. */
    public suspend fun reasonDomains(profile: ProfileId, filter: OverviewFilter, reason: String): Section<List<AnalyticsRow>> {
        val query = AnalyticsQuery(
            from = filter.range.from,
            to = filter.range.to,
            device = filter.device,
            status = "blocked",
            reason = reason,
            root = filter.root,
            limit = DRILL_DOWN,
        )
        return limiter.withPermit { api.analytics(profile, AnalyticsMetric.Domains, query) }.rows()
    }

    private fun ApiResult<AnalyticsPage>.rows(): Section<List<AnalyticsRow>> = map { it.rows }.toSection()

    private fun <T> ApiResult<T>.toSection(): Section<T> = when (this) {
        is ApiResult.Success -> Section.Ready(value)
        is ApiResult.Failure -> Section.Failed(error)
    }

    private companion object {
        const val DRILL_DOWN = 50
    }
}
