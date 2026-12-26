package com.doubleangels.nextdnsmanagement.core.analytics

import com.doubleangels.nextdnsmanagement.core.api.AnalyticsRow
import com.doubleangels.nextdnsmanagement.core.api.AnalyticsSeries
import com.doubleangels.nextdnsmanagement.core.api.IpGeo
import com.doubleangels.nextdnsmanagement.core.api.IpNetwork
import com.doubleangels.nextdnsmanagement.core.api.SeriesRow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.time.Instant

/** An Overview kept from an earlier visit, and when it was loaded. */
public data class CachedOverview(val overview: Overview, val savedAt: Instant)

/**
 * The last Overview as JSON, so it shows at once and while offline. Only loaded
 * sections are kept. A section that is missing reads as loading, and anything
 * that does not parse makes the whole cache read as absent.
 */
public object OverviewCache {
    private const val VERSION = 1L

    public fun encode(overview: Overview, savedAt: Instant): String = JsonObject(
        buildMap {
            put("v", JsonPrimitive(VERSION))
            put("savedAt", JsonPrimitive(savedAt.toEpochMilli()))
            overview.series.valueOrNull?.let { put("series", series(it)) }
            overview.previous.valueOrNull?.let { put("previous", rows(it)) }
            put(
                "breakdowns",
                JsonObject(overview.breakdowns.mapNotNull { (b, s) -> s.valueOrNull?.let { b.name to rows(it) } }.toMap()),
            )
        },
    ).toString()

    public fun decode(text: String?): CachedOverview? {
        if (text.isNullOrBlank()) return null
        return runCatching {
            val o = Json.parseToJsonElement(text).jsonObject
            if (o["v"]?.jsonPrimitive?.longOrNull != VERSION) return null
            val savedAt = Instant.ofEpochMilli(o.getValue("savedAt").jsonPrimitive.longOrNull ?: return null)
            val breakdowns = o["breakdowns"]?.jsonObject.orEmpty().mapNotNull { (name, value) ->
                Breakdown.entries.firstOrNull { it.name == name }?.let { it to Section.Ready(rows(value.jsonArray)) }
            }.toMap()
            val overview = Overview(
                breakdowns = breakdowns,
                series = o["series"]?.let { Section.Ready(series(it.jsonObject)) } ?: Section.Loading,
                previous = o["previous"]?.let { Section.Ready(rows(it.jsonArray)) } ?: Section.Loading,
            )
            CachedOverview(overview, savedAt)
        }.getOrNull()
    }

    private fun series(s: AnalyticsSeries) = JsonObject(
        buildMap {
            put("times", JsonArray(s.times.map { JsonPrimitive(it.toEpochMilli()) }))
            s.intervalSeconds?.let { put("interval", JsonPrimitive(it)) }
            put(
                "rows",
                JsonArray(
                    s.rows.map { r ->
                        JsonObject(mapOf("k" to JsonPrimitive(r.key), "l" to str(r.label), "q" to JsonArray(r.queries.map(::JsonPrimitive))))
                    },
                ),
            )
        },
    )

    private fun series(o: JsonObject) = AnalyticsSeries(
        rows = o.getValue("rows").jsonArray.map { e ->
            val r = e.jsonObject
            SeriesRow(r.getValue("k").jsonPrimitive.content, r["l"]?.jsonPrimitive?.contentOrNull, r.getValue("q").jsonArray.map { it.jsonPrimitive.longOrNull ?: 0L })
        },
        times = o.getValue("times").jsonArray.map { Instant.ofEpochMilli(it.jsonPrimitive.longOrNull ?: 0L) },
        intervalSeconds = o["interval"]?.jsonPrimitive?.longOrNull,
    )

    private fun rows(rows: List<AnalyticsRow>) = JsonArray(
        rows.map { r ->
            JsonObject(
                buildMap {
                    put("k", JsonPrimitive(r.key))
                    put("q", JsonPrimitive(r.queries))
                    r.label?.let { put("l", JsonPrimitive(it)) }
                    r.root?.let { put("r", JsonPrimitive(it)) }
                    r.tracker?.let { put("t", JsonPrimitive(it)) }
                    if (r.domains.isNotEmpty()) put("d", JsonArray(r.domains.map(::JsonPrimitive)))
                    r.network?.let { n ->
                        put("n", JsonObject(mapOf("c" to JsonPrimitive(n.cellular), "v" to JsonPrimitive(n.vpn), "i" to str(n.isp), "a" to (n.asn?.let(::JsonPrimitive) ?: JsonNull))))
                    }
                    r.geo?.let { g ->
                        put("g", JsonObject(mapOf("cc" to str(g.countryCode), "c" to str(g.country), "ci" to str(g.city))))
                    }
                },
            )
        },
    )

    private fun rows(array: JsonArray): List<AnalyticsRow> = array.map { e ->
        val o = e.jsonObject
        AnalyticsRow(
            key = o.getValue("k").jsonPrimitive.content,
            label = o["l"]?.jsonPrimitive?.contentOrNull,
            queries = o["q"]?.jsonPrimitive?.longOrNull ?: 0L,
            root = o["r"]?.jsonPrimitive?.contentOrNull,
            tracker = o["t"]?.jsonPrimitive?.contentOrNull,
            domains = o["d"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty(),
            network = o["n"]?.jsonObject?.let { n ->
                IpNetwork(
                    cellular = n["c"]?.jsonPrimitive?.booleanOrNull ?: false,
                    vpn = n["v"]?.jsonPrimitive?.booleanOrNull ?: false,
                    isp = n["i"]?.jsonPrimitive?.contentOrNull,
                    asn = n["a"]?.jsonPrimitive?.longOrNull,
                )
            },
            geo = o["g"]?.jsonObject?.let { g ->
                IpGeo(g["cc"]?.jsonPrimitive?.contentOrNull, g["c"]?.jsonPrimitive?.contentOrNull, g["ci"]?.jsonPrimitive?.contentOrNull, null, null)
            },
        )
    }

    private fun str(value: String?): JsonElement = value?.let(::JsonPrimitive) ?: JsonNull
}
