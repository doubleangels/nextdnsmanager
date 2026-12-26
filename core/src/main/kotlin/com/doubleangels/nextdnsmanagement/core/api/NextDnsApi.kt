package com.doubleangels.nextdnsmanagement.core.api

import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.core.model.ApiKey
import com.doubleangels.nextdnsmanagement.core.model.InviteEmail
import com.doubleangels.nextdnsmanagement.core.model.LogLocation
import com.doubleangels.nextdnsmanagement.core.model.LogRetention
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.model.ProfileName
import com.doubleangels.nextdnsmanagement.core.model.RewriteAnswer
import com.doubleangels.nextdnsmanagement.core.model.Role
import com.doubleangels.nextdnsmanagement.core.model.Weekday
import com.doubleangels.nextdnsmanagement.core.net.ApiClient
import com.doubleangels.nextdnsmanagement.core.net.ApiRequest
import com.doubleangels.nextdnsmanagement.core.net.ApiResponse
import com.doubleangels.nextdnsmanagement.core.net.ApiResult
import com.doubleangels.nextdnsmanagement.core.net.HttpMethod
import com.doubleangels.nextdnsmanagement.core.session.ProfileDirectory
import com.doubleangels.nextdnsmanagement.core.session.ProfileSummary
import com.doubleangels.nextdnsmanagement.core.validation.DomainName
import com.doubleangels.nextdnsmanagement.core.validation.IpLiteral
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl

/** The analytics breakdowns. [wire] is the path segment, [type] the `type` parameter where one is needed. */
public enum class AnalyticsMetric(public val wire: String, public val type: String? = null) {
    Status("status"),
    Domains("domains"),
    Reasons("reasons"),
    Ips("ips"),
    Devices("devices"),
    Protocols("protocols"),
    QueryTypes("queryTypes"),
    IpVersions("ipVersions"),
    Dnssec("dnssec"),
    Encryption("encryption"),
    Countries("destinations", "countries"),
    Gafam("destinations", "gafam"),
}

/**
 * Filters for analytics. [from] and [to] take what the API takes: an ISO 8601
 * time, a Unix time or a relative time such as `-7d`.
 */
public data class AnalyticsQuery(
    val from: String? = null,
    val to: String? = null,
    val device: String? = null,
    val status: String? = null,
    /** A blocking reason ID such as `blocklist:nextdns-recommended`. Undocumented, verified in M11. */
    val reason: String? = null,
    val root: Boolean = false,
    val limit: Int? = null,
    val cursor: String? = null,
)

public data class LogQuery(
    val from: String? = null,
    val to: String? = null,
    val status: String? = null,
    val search: String? = null,
    val device: String? = null,
    val raw: Boolean = false,
    val limit: Int = 100,
    val cursor: String? = null,
) {
    init {
        require(limit in MIN_LIMIT..MAX_LIMIT) { "limit must be $MIN_LIMIT to $MAX_LIMIT (M0.2 finding 10)" }
    }

    public companion object {
        public const val MIN_LIMIT: Int = 10
        public const val MAX_LIMIT: Int = 1000
    }
}

/**
 * Every profile-level endpoint of the NextDNS API, for one account's key.
 *
 * A 401 or 403 on any call is passed to [onKeyRejected] as well as returned,
 * so the session can move that account to `KeyRejected` from one place.
 * Account endpoints (`/accounts/@me`) are deliberately absent: they answer 403
 * to every API key, which would wrongly mark the key as rejected (M3 notes).
 */
public class NextDnsApi(
    private val client: ApiClient,
    private val key: ApiKey,
    /** Where [linkCurrentIp] sends the update token. Tests point it at a local server. */
    private val linkIpBase: HttpUrl = LINK_IP,
    private val onKeyRejected: () -> Unit = {},
) {

    // ---- Profiles ----

    public suspend fun profiles(): ApiResult<List<ProfileSummary>> = get(listOf(PROFILES)) { Wire.profiles(it) }

    public suspend fun createProfile(name: ProfileName): ApiResult<ProfileSummary> =
        send(HttpMethod.POST, listOf(PROFILES), buildJsonObject { put("name", name.value) }) { Wire.profile(it.data()) }

    /** Creates a profile from a full configuration, as reduced by the duplicate and backup recipe (M0.2 finding 4). */
    public suspend fun createProfile(configuration: JsonObject): ApiResult<ProfileSummary> =
        send(HttpMethod.POST, listOf(PROFILES), configuration) { Wire.profile(it.data()) }

    public suspend fun renameProfile(profile: ProfileId, name: ProfileName): ApiResult<Unit> =
        patch(profile, emptyList(), buildJsonObject { put("name", name.value) })

    public suspend fun deleteProfile(profile: ProfileId): ApiResult<Unit> = delete(profile, emptyList())

    /** The whole configuration as the API returns it, for backup and duplicate. */
    public suspend fun profileConfiguration(profile: ProfileId): ApiResult<JsonObject> =
        get(path(profile)) { it.data().obj("profile") }

    /**
     * Copies [source] into a new profile called [name], following the recipe
     * of finding 4. Rewrites are added afterwards. Once the profile exists the
     * result is a success, with the number of rewrites that could not be added.
     */
    public suspend fun duplicateProfile(source: ProfileId, name: ProfileName): ApiResult<Duplicated> {
        val configuration = when (val result = profileConfiguration(source)) {
            is ApiResult.Success -> result.value
            is ApiResult.Failure -> return result
        }
        return createFromCopy(ProfileCopy.of(configuration).named(name))
    }

    /** Creates a profile from a reduced copy, then adds its rewrites. Used by duplicate and backup import. */
    public suspend fun createFromCopy(copy: ProfileCopy): ApiResult<Duplicated> {
        val created = when (val result = createProfile(copy.body)) {
            is ApiResult.Success -> result.value
            is ApiResult.Failure -> return result
        }
        var missing = 0
        for ((index, rewrite) in copy.rewrites.withIndex()) {
            val sent = send(HttpMethod.POST, path(created.id, "rewrites"), buildJsonObject {
                put("name", rewrite.name)
                put("content", rewrite.content)
            }) { }
            if (sent is ApiResult.Failure) {
                // A rate limit refuses the rest too, so stop and report them all.
                if (sent.error is AppError.RateLimited) {
                    missing += copy.rewrites.size - index
                    break
                }
                missing++
            }
        }
        return ApiResult.Success(Duplicated(created, missing))
    }

    /**
     * Copies [sections] of [source] onto [target], replacing what the target has there.
     * Each section is its own PATCH, since security TLDs and the denylist conflict in one
     * request. TLDs and rewrites have no PATCH form, so they are synced one at a time.
     * The result counts the parts that failed. The log storage location is left alone:
     * it cannot change once a profile has logs.
     */
    public suspend fun copySections(source: ProfileId, target: ProfileId, sections: Set<CopySection>): ApiResult<SectionCopyResult> {
        val configuration = when (val result = profileConfiguration(source)) {
            is ApiResult.Success -> result.value
            is ApiResult.Failure -> return result
        }
        val copy = ProfileCopy.of(configuration)
        var failed = 0
        for (section in CopySection.entries.filter { it in sections && it.key != null }) {
            val key = section.key ?: continue
            var value = copy.body[key] ?: continue
            if (section == CopySection.Security && value is JsonObject) value = JsonObject(value - "tlds")
            if (section == CopySection.Settings && value is JsonObject) value = settingsWithoutLocation(value)
            if (patch(target, emptyList(), JsonObject(mapOf(key to value))) is ApiResult.Failure) failed++
        }
        if (CopySection.Security in sections) {
            val wanted = ((copy.body["security"] as? JsonObject)?.get("tlds") as? JsonArray).orEmpty()
                .mapNotNull { ((it as? JsonObject)?.get("id") as? JsonPrimitive)?.content }
            when (val current = security(target)) {
                is ApiResult.Success -> {
                    current.value.tlds.filter { it !in wanted }.forEach { if (removeTld(target, it) is ApiResult.Failure) failed++ }
                    wanted.filter { it !in current.value.tlds }.forEach { if (addTld(target, it) is ApiResult.Failure) failed++ }
                }
                is ApiResult.Failure -> failed++
            }
        }
        if (CopySection.Rewrites in sections) {
            when (val current = rewrites(target)) {
                is ApiResult.Success -> {
                    current.value.forEach { if (removeRewrite(target, it.id) is ApiResult.Failure) failed++ }
                    copy.rewrites.forEach { rewrite ->
                        val sent = send(HttpMethod.POST, path(target, "rewrites"), buildJsonObject {
                            put("name", rewrite.name)
                            put("content", rewrite.content)
                        }) { }
                        if (sent is ApiResult.Failure) failed++
                    }
                }
                is ApiResult.Failure -> failed++
            }
        }
        return ApiResult.Success(SectionCopyResult(failed))
    }

    private fun settingsWithoutLocation(settings: JsonObject): JsonObject {
        val logs = settings["logs"] as? JsonObject ?: return settings
        return JsonObject(settings + ("logs" to JsonObject(logs - "location")))
    }

    // ---- Setup and sharing ----

    public suspend fun setup(profile: ProfileId): ApiResult<Setup> = get(path(profile, "setup")) { Wire.setup(it.data()) }

    /** Sets or clears the DDNS hostname of the linked IP. The API reports an invalid name in a 200 body. */
    public suspend fun setLinkedIpDdns(profile: ProfileId, hostname: DomainName?): ApiResult<Unit> =
        patch(profile, listOf("setup", "linkedIp"), buildJsonObject { put("ddns", hostname?.ascii?.let(::JsonPrimitive) ?: JsonNull) })

    /**
     * Links the IP this device reaches NextDNS from, through the profile's
     * update URL, which needs no key (M14). The host has IPv4 only, so this
     * links an IPv4 address. Returns the linked IP.
     */
    public suspend fun linkCurrentIp(profile: ProfileId, updateToken: String): ApiResult<String> {
        if (!UPDATE_TOKEN.matches(updateToken)) return ApiResult.Failure(AppError.Invalid(ValidationError.InvalidCharacters))
        val url = linkIpBase.newBuilder().addPathSegment(profile.value).addPathSegment(updateToken).build()
        return when (val result = client.fetchText(url)) {
            is ApiResult.Failure -> result
            is ApiResult.Success -> if (IpLiteral.isIpv4(result.value) || IpLiteral.isIpv6(result.value)) {
                result
            } else {
                ApiResult.Failure(AppError.Malformed("The update URL did not answer with an IP"))
            }
        }
    }

    public suspend fun members(profile: ProfileId): ApiResult<List<Member>> = get(path(profile, "access")) { Wire.members(it.data()) }

    /** Changes a member's role. Verified on a pending invite (finding 21). */
    public suspend fun setMemberRole(profile: ProfileId, email: String, role: Role): ApiResult<Unit> {
        if (role !in Role.invitable) return ApiResult.Failure(AppError.Invalid(ValidationError.NotAllowedValue))
        return patch(profile, listOf("access", email), buildJsonObject { put("role", role.wire) })
    }

    /** Removes a member or cancels an invite. */
    public suspend fun removeMember(profile: ProfileId, email: String): ApiResult<Unit> = delete(profile, listOf("access", email))

    public suspend fun invite(profile: ProfileId, email: InviteEmail, role: Role): ApiResult<Unit> {
        if (role !in Role.invitable) return ApiResult.Failure(AppError.Invalid(ValidationError.NotAllowedValue))
        return send(HttpMethod.POST, path(profile, "access"), buildJsonObject {
            put("email", email.value)
            put("role", role.wire)
        }) { }
    }

    // ---- Security ----

    public suspend fun security(profile: ProfileId): ApiResult<Security> = get(path(profile, "security")) { Wire.security(it.data()) }

    public suspend fun setSecurity(profile: ProfileId, toggle: String, enabled: Boolean): ApiResult<Unit> =
        setToggle(profile, listOf("security"), toggle, enabled)

    public suspend fun addTld(profile: ProfileId, tld: String): ApiResult<Unit> = addId(profile, listOf("security", "tlds"), tld)

    public suspend fun removeTld(profile: ProfileId, tld: String): ApiResult<Unit> = delete(profile, listOf("security", "tlds", tld))

    // ---- Privacy ----

    public suspend fun privacy(profile: ProfileId): ApiResult<Privacy> = get(path(profile, "privacy")) { Wire.privacy(it.data()) }

    public suspend fun setPrivacy(profile: ProfileId, toggle: String, enabled: Boolean): ApiResult<Unit> =
        setToggle(profile, listOf("privacy"), toggle, enabled)

    public suspend fun addBlocklist(profile: ProfileId, id: String): ApiResult<Unit> = addId(profile, listOf("privacy", "blocklists"), id)

    public suspend fun removeBlocklist(profile: ProfileId, id: String): ApiResult<Unit> = delete(profile, listOf("privacy", "blocklists", id))

    public suspend fun addNative(profile: ProfileId, id: String): ApiResult<Unit> = addId(profile, listOf("privacy", "natives"), id)

    public suspend fun removeNative(profile: ProfileId, id: String): ApiResult<Unit> = delete(profile, listOf("privacy", "natives", id))

    // ---- Parental control ----

    public suspend fun parentalControl(profile: ProfileId): ApiResult<ParentalControl> =
        get(path(profile, PARENTAL)) { Wire.parental(it.data()) }

    public suspend fun setParental(profile: ProfileId, toggle: String, enabled: Boolean): ApiResult<Unit> =
        setToggle(profile, listOf(PARENTAL), toggle, enabled)

    /** Replaces the recreation schedule. Days absent from [schedule] have no recreation time. */
    public suspend fun setRecreation(profile: ProfileId, schedule: RecreationSchedule): ApiResult<Unit> =
        patch(profile, listOf(PARENTAL), buildJsonObject {
            putJsonObject("recreation") {
                putJsonObject("times") {
                    for (day in Weekday.entries) {
                        val window = schedule.days[day] ?: continue
                        putJsonObject(day.wire) {
                            put("start", window.start.wire)
                            put("end", window.end.wire)
                        }
                    }
                }
                schedule.timezone?.let { put("timezone", it) }
            }
        })

    public suspend fun addService(profile: ProfileId, id: String, active: Boolean = true, recreation: Boolean = false): ApiResult<Unit> =
        addParental(profile, "services", id, active, recreation)

    public suspend fun updateService(profile: ProfileId, id: String, active: Boolean? = null, recreation: Boolean? = null): ApiResult<Unit> =
        updateParental(profile, "services", id, active, recreation)

    public suspend fun removeService(profile: ProfileId, id: String): ApiResult<Unit> = delete(profile, listOf(PARENTAL, "services", id))

    public suspend fun addCategory(profile: ProfileId, id: String, active: Boolean = true, recreation: Boolean = false): ApiResult<Unit> =
        addParental(profile, "categories", id, active, recreation)

    public suspend fun updateCategory(profile: ProfileId, id: String, active: Boolean? = null, recreation: Boolean? = null): ApiResult<Unit> =
        updateParental(profile, "categories", id, active, recreation)

    public suspend fun removeCategory(profile: ProfileId, id: String): ApiResult<Unit> = delete(profile, listOf(PARENTAL, "categories", id))

    // ---- Denylist and allowlist ----

    public suspend fun list(profile: ProfileId, kind: ListKind): ApiResult<List<ListEntry>> =
        get(path(profile, kind.wire)) { Wire.listEntries(it.data()) }

    /** Adds a domain. The API takes punycode only, so the ASCII form is sent. Duplicates come back as `duplicate` in a 200. */
    public suspend fun addEntry(profile: ProfileId, kind: ListKind, domain: DomainName, active: Boolean = true): ApiResult<Unit> =
        send(HttpMethod.POST, path(profile, kind.wire), buildJsonObject {
            put("id", domain.ascii)
            put("active", active)
        }) { }

    /**
     * Adds back an entry exactly as the API listed it, for undoing a removal.
     * The ID came from the API, so it is sent as is, even when [DomainName] would reject it.
     */
    public suspend fun restoreEntry(profile: ProfileId, kind: ListKind, entry: ListEntry): ApiResult<Unit> =
        send(HttpMethod.POST, path(profile, kind.wire), buildJsonObject {
            put("id", entry.domain)
            put("active", entry.active)
        }) { }

    /** [domain] is the entry's ID exactly as listed, so entries the app cannot parse can still be changed. */
    public suspend fun setEntryActive(profile: ProfileId, kind: ListKind, domain: String, active: Boolean): ApiResult<Unit> =
        patch(profile, listOf(kind.wire, domain), buildJsonObject { put("active", active) })

    public suspend fun removeEntry(profile: ProfileId, kind: ListKind, domain: String): ApiResult<Unit> = delete(profile, listOf(kind.wire, domain))

    /** Replaces the whole list. Idempotent, so it is retried like any PUT. */
    public suspend fun replaceList(profile: ProfileId, kind: ListKind, entries: List<ListEntry>): ApiResult<Unit> =
        send(HttpMethod.PUT, path(profile, kind.wire), buildJsonArray {
            for (entry in entries) {
                add(buildJsonObject {
                    put("id", entry.domain)
                    put("active", entry.active)
                })
            }
        }) { }

    // ---- Settings ----

    public suspend fun settings(profile: ProfileId): ApiResult<Settings> = get(path(profile, "settings")) { Wire.settings(it.data()) }

    /** Top-level settings toggles: `bav` (age verification), `web3`, `csam`. */
    public suspend fun setSetting(profile: ProfileId, toggle: String, enabled: Boolean): ApiResult<Unit> =
        setToggle(profile, listOf("settings"), toggle, enabled)

    public suspend fun setLogs(
        profile: ProfileId,
        enabled: Boolean? = null,
        retention: LogRetention? = null,
        dropIp: Boolean? = null,
        dropDomain: Boolean? = null,
        location: LogLocation? = null,
    ): ApiResult<Unit> = patch(profile, listOf("settings", "logs"), buildJsonObject {
        enabled?.let { put("enabled", it) }
        retention?.let { put("retention", it.seconds) }
        location?.let { put("location", it.wire) }
        if (dropIp != null || dropDomain != null) {
            putJsonObject("drop") {
                dropIp?.let { put("ip", it) }
                dropDomain?.let { put("domain", it) }
            }
        }
    })

    public suspend fun setBlockPage(profile: ProfileId, enabled: Boolean): ApiResult<Unit> =
        patch(profile, listOf("settings", "blockPage"), buildJsonObject { put("enabled", enabled) })

    public suspend fun setPerformance(
        profile: ProfileId,
        ecs: Boolean? = null,
        cacheBoost: Boolean? = null,
        cnameFlattening: Boolean? = null,
    ): ApiResult<Unit> = patch(profile, listOf("settings", "performance"), buildJsonObject {
        ecs?.let { put("ecs", it) }
        cacheBoost?.let { put("cacheBoost", it) }
        cnameFlattening?.let { put("cnameFlattening", it) }
    })

    // ---- Rewrites ----

    public suspend fun rewrites(profile: ProfileId): ApiResult<List<Rewrite>> =
        get(path(profile, "rewrites")) { body -> body.data().arr("rewrites").map(Wire::rewrite) }

    public suspend fun addRewrite(profile: ProfileId, name: DomainName, answer: RewriteAnswer): ApiResult<Rewrite> =
        send(HttpMethod.POST, path(profile, "rewrites"), buildJsonObject {
            put("name", name.ascii)
            put("content", answer.wire)
        }) { Wire.rewrite(it.data()) }

    public suspend fun removeRewrite(profile: ProfileId, id: String): ApiResult<Unit> = delete(profile, listOf("rewrites", id))

    // ---- Logs ----

    public suspend fun logs(profile: ProfileId, query: LogQuery = LogQuery()): ApiResult<LogPage> {
        val params = buildList {
            query.from?.let { add("from" to it) }
            query.to?.let { add("to" to it) }
            query.status?.let { add("status" to it) }
            query.search?.let { add("search" to it) }
            query.device?.let { add("device" to it) }
            if (query.raw) add("raw" to "1")
            add("limit" to query.limit.toString())
            query.cursor?.let { add("cursor" to it) }
        }
        return get(path(profile, "logs"), params) { Wire.logPage(it) }
    }

    public suspend fun clearLogs(profile: ProfileId): ApiResult<Unit> = delete(profile, listOf("logs"))

    /** Writes every log of [profile] as CSV to [sink], through the signed download URL. Returns the bytes written. */
    public suspend fun downloadLogs(profile: ProfileId, sink: java.io.OutputStream): ApiResult<Long> {
        val result = client.download(key, ApiRequest(HttpMethod.GET, path(profile, "logs", "download")), sink)
        if (result is ApiResult.Failure && result.error == AppError.KeyRejected) onKeyRejected()
        return result
    }

    // ---- Analytics ----

    public suspend fun analytics(profile: ProfileId, metric: AnalyticsMetric, query: AnalyticsQuery = AnalyticsQuery()): ApiResult<AnalyticsPage> =
        get(path(profile, "analytics", metric.wire), analyticsParams(metric, query)) { Wire.analyticsPage(it) }

    /** The same breakdown as a time series. [intervalSeconds] null lets the API choose. */
    public suspend fun series(
        profile: ProfileId,
        metric: AnalyticsMetric,
        query: AnalyticsQuery = AnalyticsQuery(),
        intervalSeconds: Long? = null,
    ): ApiResult<AnalyticsSeries> {
        val params = analyticsParams(metric, query) + listOfNotNull(intervalSeconds?.let { "interval" to it.toString() })
        return call(ApiRequest(HttpMethod.GET, path(profile, "analytics", metric.wire), params, series = true)) { Wire.analyticsSeries(it) }
    }

    // ---- Internals ----

    private fun path(profile: ProfileId, vararg rest: String): List<String> = listOf(PROFILES, profile.value) + rest

    private fun analyticsParams(metric: AnalyticsMetric, query: AnalyticsQuery): List<Pair<String, String>> = buildList {
        metric.type?.let { add("type" to it) }
        query.from?.let { add("from" to it) }
        query.to?.let { add("to" to it) }
        query.device?.let { add("device" to it) }
        query.status?.let { add("status" to it) }
        query.reason?.let { add("reason" to it) }
        if (query.root) add("root" to "true")
        query.limit?.let { add("limit" to it.toString()) }
        query.cursor?.let { add("cursor" to it) }
    }

    private suspend fun setToggle(profile: ProfileId, section: List<String>, toggle: String, enabled: Boolean): ApiResult<Unit> {
        if (!TOGGLE.matches(toggle)) return ApiResult.Failure(AppError.Invalid(ValidationError.InvalidCharacters))
        return patch(profile, section, buildJsonObject { put(toggle, enabled) })
    }

    private suspend fun addId(profile: ProfileId, section: List<String>, id: String): ApiResult<Unit> =
        send(HttpMethod.POST, path(profile, *section.toTypedArray()), buildJsonObject { put("id", id) }) { }

    private suspend fun addParental(profile: ProfileId, kind: String, id: String, active: Boolean, recreation: Boolean): ApiResult<Unit> =
        send(HttpMethod.POST, path(profile, PARENTAL, kind), buildJsonObject {
            put("id", id)
            put("active", active)
            put("recreation", recreation)
        }) { }

    private suspend fun updateParental(profile: ProfileId, kind: String, id: String, active: Boolean?, recreation: Boolean?): ApiResult<Unit> =
        patch(profile, listOf(PARENTAL, kind, id), buildJsonObject {
            active?.let { put("active", it) }
            recreation?.let { put("recreation", it) }
        })

    private suspend fun patch(profile: ProfileId, rest: List<String>, body: JsonObject): ApiResult<Unit> =
        send(HttpMethod.PATCH, path(profile, *rest.toTypedArray()), body) { }

    private suspend fun delete(profile: ProfileId, rest: List<String>): ApiResult<Unit> =
        call(ApiRequest(HttpMethod.DELETE, path(profile, *rest.toTypedArray()))) { }

    private suspend fun <T> get(path: List<String>, query: List<Pair<String, String>> = emptyList(), parse: (JsonElement?) -> T): ApiResult<T> =
        call(ApiRequest(HttpMethod.GET, path, query), parse)

    private suspend fun <T> send(method: HttpMethod, path: List<String>, body: JsonElement, parse: (JsonElement?) -> T): ApiResult<T> =
        call(ApiRequest(method, path, body = body), parse)

    private suspend fun <T> call(request: ApiRequest, parse: (JsonElement?) -> T): ApiResult<T> {
        val response: ApiResult<ApiResponse> = client.execute(key, request)
        if (response is ApiResult.Failure && response.error == AppError.KeyRejected) onKeyRejected()
        return Wire.parse(response, parse)
    }

    private fun JsonElement?.data(): JsonElement = with(Wire) { this@data.data() }

    private fun JsonElement?.obj(what: String): JsonObject = with(Wire) { this@obj.obj(what) }

    private fun JsonElement?.arr(what: String) = with(Wire) { this@arr.arr(what) }

    internal companion object {
        const val PROFILES = "profiles"
        const val PARENTAL = "parentalControl"
        val TOGGLE = Regex("[A-Za-z][A-Za-z0-9]{0,63}")
        val UPDATE_TOKEN = Regex("[A-Za-z0-9]{1,64}")
        val LINK_IP = "https://link-ip.nextdns.io/".toHttpUrl()
    }
}

/**
 * Lists a key's profiles for the session: at sign-in, on key replacement and
 * on refresh. It reports nothing to [NextDnsApi]'s rejection callback, since
 * the session handles a rejected key itself.
 */
public class ApiProfileDirectory(private val client: ApiClient) : ProfileDirectory {
    override suspend fun list(apiKey: ApiKey): ApiResult<List<ProfileSummary>> = NextDnsApi(client, apiKey).profiles()
}

/** The public catalogs. They need no key, so none is sent. */
public class CatalogApi(private val client: ApiClient) {

    public suspend fun blocklists(locale: String = "en"): ApiResult<List<BlocklistRef>> =
        get(listOf("privacy", "blocklists"), listOf("locale" to locale)) { Wire.blocklists(it) }

    public suspend fun natives(): ApiResult<List<CatalogItem>> = get(listOf("privacy", "natives")) { Wire.catalogItems(it) }

    public suspend fun services(): ApiResult<List<CatalogItem>> = get(listOf("parentalControl", "services")) { Wire.catalogItems(it) }

    public suspend fun categories(): ApiResult<List<CatalogItem>> = get(listOf("parentalControl", "categories")) { Wire.catalogItems(it) }

    public suspend fun tlds(): ApiResult<List<Tld>> = get(listOf("security", "tlds")) { Wire.tlds(it) }

    public suspend fun tracker(id: String): ApiResult<Tracker> = get(listOf("trackers", id)) { Wire.tracker(it) }

    private suspend fun <T> get(path: List<String>, query: List<Pair<String, String>> = emptyList(), parse: (JsonElement?) -> T): ApiResult<T> =
        Wire.parse(client.execute(null, ApiRequest(HttpMethod.GET, path, query)), parse)
}
