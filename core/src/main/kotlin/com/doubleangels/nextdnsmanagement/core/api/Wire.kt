package com.doubleangels.nextdnsmanagement.core.api

import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.core.model.RecreationTime
import com.doubleangels.nextdnsmanagement.core.model.RecreationWindow
import com.doubleangels.nextdnsmanagement.core.model.Weekday
import com.doubleangels.nextdnsmanagement.core.net.ApiResponse
import com.doubleangels.nextdnsmanagement.core.net.ApiResult
import com.doubleangels.nextdnsmanagement.core.session.ProfileSummary
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.model.Role
import com.doubleangels.nextdnsmanagement.core.text.SafeText
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import java.time.Instant
import java.time.format.DateTimeParseException

/** Thrown inside parsers and turned into [AppError.Malformed] at the edge. */
internal class MalformedException(message: String) : Exception(message)

/**
 * Tolerant readers for API responses. Required fields that are missing or of
 * the wrong type fail the whole response. Optional fields that are missing or
 * of the wrong type read as null. Unknown fields are ignored, except booleans
 * in toggle sections, which are kept.
 */
internal object Wire {

    fun <T> parse(response: ApiResult<ApiResponse>, block: (JsonElement?) -> T): ApiResult<T> = when (response) {
        is ApiResult.Failure -> response
        is ApiResult.Success -> try {
            ApiResult.Success(block(response.value.body))
        } catch (e: MalformedException) {
            ApiResult.Failure(AppError.Malformed(e.message ?: "unexpected response"))
        }
    }

    fun unit(response: ApiResult<ApiResponse>): ApiResult<Unit> = parse(response) { }

    // ---- Primitives ----

    fun JsonElement?.obj(what: String): JsonObject = this as? JsonObject ?: throw MalformedException("$what is not an object")

    fun JsonElement?.arr(what: String): JsonArray = this as? JsonArray ?: throw MalformedException("$what is not an array")

    fun JsonElement?.data(): JsonElement = obj("response")["data"] ?: throw MalformedException("response has no data")

    fun JsonObject.string(key: String): String =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: throw MalformedException("$key is missing")

    fun JsonObject.stringOrNull(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

    /** A string for display: control, bidi and invisible characters are removed. */
    fun JsonObject.text(key: String): String = SafeText.singleLine(string(key))

    fun JsonObject.textOrNull(key: String): String? = stringOrNull(key)?.let(SafeText::singleLine)

    fun JsonObject.bool(key: String): Boolean = boolOrNull(key) ?: throw MalformedException("$key is missing")

    fun JsonObject.boolOrNull(key: String): Boolean? = (this[key] as? JsonPrimitive)?.takeIf { !it.isString }?.booleanOrNull

    fun JsonObject.long(key: String): Long = longOrNull(key) ?: throw MalformedException("$key is missing")

    fun JsonObject.longOrNull(key: String): Long? = (this[key] as? JsonPrimitive)?.takeIf { !it.isString }?.longOrNull

    fun JsonObject.doubleOrNull(key: String): Double? = (this[key] as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull

    fun JsonObject.instant(key: String): Instant = instantOrNull(key) ?: throw MalformedException("$key is not a time")

    fun JsonObject.instantOrNull(key: String): Instant? = stringOrNull(key)?.let {
        try { Instant.parse(it) } catch (_: DateTimeParseException) { null }
    }

    fun JsonObject.strings(key: String): List<String> =
        (this[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }.orEmpty()

    /** `[{"id": "x"}, ...]` as a list of IDs. */
    fun JsonObject.ids(key: String): List<String> =
        (this[key] as? JsonArray)?.map { it.obj(key).string("id") }.orEmpty()

    /** Every top-level boolean, in the server's order. */
    fun JsonObject.toggles(): Map<String, Boolean> = buildMap {
        for ((k, v) in this@toggles) {
            val p = v as? JsonPrimitive ?: continue
            if (!p.isString) p.booleanOrNull?.let { put(k, it) }
        }
    }

    // ---- Sections ----

    fun profiles(body: JsonElement?): List<ProfileSummary> = body.data().arr("data").map { profile(it) }

    fun profile(element: JsonElement): ProfileSummary {
        val o = element.obj("profile")
        val id = ProfileId.parse(o.string("id")).valueOrNull() ?: throw MalformedException("profile id is invalid")
        return ProfileSummary(id, o.textOrNull("name").orEmpty(), Role.fromWire(o.stringOrNull("role") ?: "owner"))
    }

    fun setup(element: JsonElement): Setup {
        val o = element.obj("setup")
        val linked = (o["linkedIp"] as? JsonObject)?.let {
            LinkedIp(it.strings("servers"), it.stringOrNull("ip"), it.stringOrNull("ddns"), it.stringOrNull("updateToken"))
        }
        return Setup(o.strings("ipv4"), o.strings("ipv6"), linked, o.stringOrNull("dnscrypt"))
    }

    fun members(element: JsonElement): List<Member> = element.arr("access").map {
        val o = it.obj("member")
        Member(o.text("email"), o.stringOrNull("role") ?: "viewer", o.boolOrNull("pending") ?: false)
    }

    fun security(element: JsonElement): Security {
        val o = element.obj("security")
        return Security(o.toggles(), o.ids("tlds"))
    }

    fun blocklist(element: JsonElement): BlocklistRef {
        val o = element.obj("blocklist")
        return BlocklistRef(
            id = o.string("id"),
            name = o.textOrNull("name"),
            website = o.stringOrNull("website"),
            entries = o.longOrNull("entries"),
            updatedOn = o.instantOrNull("updatedOn"),
            description = o.textOrNull("description"),
        )
    }

    fun privacy(element: JsonElement): Privacy {
        val o = element.obj("privacy")
        return Privacy(o.toggles(), (o["blocklists"] as? JsonArray)?.map(::blocklist).orEmpty(), o.ids("natives"))
    }

    private fun parentalItems(o: JsonObject, key: String): List<ParentalItem> = (o[key] as? JsonArray)?.map {
        val item = it.obj(key)
        ParentalItem(item.string("id"), item.boolOrNull("active") ?: true, item.boolOrNull("recreation") ?: false, item.stringOrNull("website"))
    }.orEmpty()

    fun recreation(element: JsonElement?): RecreationSchedule {
        val o = element as? JsonObject ?: return RecreationSchedule(emptyMap(), null, emptySet())
        val days = mutableMapOf<Weekday, RecreationWindow>()
        val unreadable = mutableSetOf<Weekday>()
        for ((name, value) in (o["times"] as? JsonObject).orEmpty()) {
            val day = Weekday.fromWire(name) ?: continue
            val window = (value as? JsonObject)?.let { w ->
                val start = w.stringOrNull("start")?.let { RecreationTime.parse(it).valueOrNull() }
                val end = w.stringOrNull("end")?.let { RecreationTime.parse(it).valueOrNull() }
                if (start != null && end != null) RecreationWindow.of(start, end).valueOrNull() else null
            }
            if (window != null) days[day] = window else unreadable += day
        }
        return RecreationSchedule(days, o.stringOrNull("timezone"), unreadable)
    }

    fun parental(element: JsonElement): ParentalControl {
        val o = element.obj("parentalControl")
        return ParentalControl(o.toggles(), parentalItems(o, "services"), parentalItems(o, "categories"), recreation(o["recreation"]))
    }

    fun listEntries(element: JsonElement): List<ListEntry> = element.arr("list").map {
        val o = it.obj("entry")
        ListEntry(o.string("id"), o.boolOrNull("active") ?: true)
    }

    fun rewrite(element: JsonElement): Rewrite {
        val o = element.obj("rewrite")
        return Rewrite(o.string("id"), o.string("name"), o.stringOrNull("type") ?: "", o.string("content"))
    }

    fun settings(element: JsonElement): Settings {
        val o = element.obj("settings")
        val logs = (o["logs"] as? JsonObject).orEmpty()
        val drop = (logs["drop"] as? JsonObject).orEmpty()
        val perf = (o["performance"] as? JsonObject).orEmpty()
        return Settings(
            logs = LogSettings(
                enabled = logs.boolOrNull("enabled") ?: false,
                dropIp = drop.boolOrNull("ip") ?: false,
                dropDomain = drop.boolOrNull("domain") ?: false,
                retentionSeconds = logs.longOrNull("retention"),
                location = logs.stringOrNull("location"),
            ),
            blockPage = (o["blockPage"] as? JsonObject)?.boolOrNull("enabled") ?: false,
            performance = Performance(
                perf.boolOrNull("ecs") ?: false,
                perf.boolOrNull("cacheBoost") ?: false,
                perf.boolOrNull("cnameFlattening") ?: false,
            ),
            toggles = o.toggles(),
        )
    }

    // ---- Logs ----

    fun logEntry(element: JsonElement): LogEntry {
        val o = element.obj("log")
        val device = (o["device"] as? JsonObject)?.let { d ->
            d.stringOrNull("id")?.let { LogDevice(it, d.textOrNull("name"), d.textOrNull("model")) }
        }
        return LogEntry(
            timestamp = o.instant("timestamp"),
            // A profile that drops domains from its logs sends none: the row still counts.
            domain = o.stringOrNull("domain").orEmpty(),
            root = o.stringOrNull("root"),
            tracker = o.stringOrNull("tracker"),
            encrypted = o.boolOrNull("encrypted") ?: false,
            protocol = o.stringOrNull("protocol"),
            clientIp = o.stringOrNull("clientIp"),
            status = o.stringOrNull("status") ?: "default",
            reasons = (o["reasons"] as? JsonArray)?.map { r ->
                val ro = r.obj("reason")
                LogReason(ro.string("id"), ro.textOrNull("name") ?: ro.string("id"))
            }.orEmpty(),
            device = device,
            type = o.stringOrNull("type"),
            dnssec = o.boolOrNull("dnssec"),
        )
    }

    fun logPage(body: JsonElement?): LogPage {
        val meta = (body.obj("response")["meta"] as? JsonObject).orEmpty()
        return LogPage(
            entries = body.data().arr("data").map(::logEntry),
            cursor = (meta["pagination"] as? JsonObject)?.stringOrNull("cursor"),
            streamId = (meta["stream"] as? JsonObject)?.stringOrNull("id"),
        )
    }

    // ---- Analytics ----

    /** The fields that name a row, in the order they are tried. */
    private val KEY_FIELDS = listOf("status", "domain", "ip", "protocol", "version", "validated", "encrypted", "company", "code", "type", "id")

    private fun rowKey(o: JsonObject): Pair<String, String?> {
        for (field in KEY_FIELDS) {
            val p = o[field] as? JsonPrimitive ?: continue
            if (p is JsonNull) continue
            val label = when (field) {
                "type", "id", "code" -> o.textOrNull("name")
                else -> null
            }
            return p.content to label
        }
        throw MalformedException("analytics row has no key")
    }

    fun analyticsPage(body: JsonElement?): AnalyticsPage {
        val rows = body.data().arr("data").map { element ->
            val o = element.obj("row")
            val (key, label) = rowKey(o)
            AnalyticsRow(
                key = key,
                label = label,
                queries = o.long("queries"),
                root = o.stringOrNull("root"),
                tracker = o.stringOrNull("tracker"),
                network = (o["network"] as? JsonObject)?.let { n ->
                    IpNetwork(n.boolOrNull("cellular") ?: false, n.boolOrNull("vpn") ?: false, n.textOrNull("isp"), n.longOrNull("asn"))
                },
                geo = (o["geo"] as? JsonObject)?.let { g ->
                    IpGeo(g.stringOrNull("countryCode"), g.textOrNull("country"), g.textOrNull("city"), g.doubleOrNull("latitude"), g.doubleOrNull("longitude"))
                },
                domains = o.strings("domains"),
            )
        }
        val meta = (body.obj("response")["meta"] as? JsonObject).orEmpty()
        return AnalyticsPage(rows, (meta["pagination"] as? JsonObject)?.stringOrNull("cursor"))
    }

    fun analyticsSeries(body: JsonElement?): AnalyticsSeries {
        val rows = body.data().arr("data").map { element ->
            val o = element.obj("row")
            val (key, label) = rowKey(o)
            val counts = o["queries"].arr("queries").map { (it as? JsonPrimitive)?.longOrNull ?: throw MalformedException("queries is not a number") }
            SeriesRow(key, label, counts)
        }
        val series = ((body.obj("response")["meta"] as? JsonObject)?.get("series") as? JsonObject).orEmpty()
        val times = (series["times"] as? JsonArray)?.map {
            val text = (it as? JsonPrimitive)?.content ?: throw MalformedException("times holds a non-string")
            try { Instant.parse(text) } catch (_: DateTimeParseException) { throw MalformedException("times holds a bad time") }
        }.orEmpty()
        if (rows.any { it.queries.size != times.size }) throw MalformedException("series lengths differ from times")
        return AnalyticsSeries(rows, times, series.longOrNull("interval"))
    }

    // ---- Catalogs ----

    fun catalogItems(body: JsonElement?): List<CatalogItem> = body.data().arr("data").map {
        val o = it.obj("item")
        CatalogItem(o.string("id"), o.stringOrNull("website"))
    }

    fun blocklists(body: JsonElement?): List<BlocklistRef> = body.data().arr("data").map(::blocklist)

    fun tlds(body: JsonElement?): List<Tld> = body.data().arr("data").map {
        val o = it.obj("tld")
        Tld(o.string("id"), o.longOrNull("spamhaus")?.toInt() ?: 0)
    }

    /** `/trackers/:id` is the one endpoint without a `data` wrapper. */
    fun tracker(body: JsonElement?): Tracker {
        val o = body.obj("tracker")
        val company = (o["company"] as? JsonObject)?.let { c ->
            c.textOrNull("name")?.let { TrackerCompany(it, c.textOrNull("description"), c.stringOrNull("privacyUrl")) }
        }
        return Tracker(o.string("id"), o.textOrNull("name") ?: o.string("id"), o.stringOrNull("category"), o.stringOrNull("website"), company)
    }

    private fun JsonObject?.orEmpty(): JsonObject = this ?: JsonObject(emptyMap())
}
