package com.doubleangels.nextdnsmanagement.core

import com.doubleangels.nextdnsmanagement.core.api.CopySection
import com.doubleangels.nextdnsmanagement.core.api.AnalyticsMetric
import com.doubleangels.nextdnsmanagement.core.api.AnalyticsQuery
import com.doubleangels.nextdnsmanagement.core.api.ApiProfileDirectory
import com.doubleangels.nextdnsmanagement.core.api.CatalogApi
import com.doubleangels.nextdnsmanagement.core.api.Catalogs
import com.doubleangels.nextdnsmanagement.core.api.ListEntry
import com.doubleangels.nextdnsmanagement.core.api.ListKind
import com.doubleangels.nextdnsmanagement.core.api.LogQuery
import com.doubleangels.nextdnsmanagement.core.api.NextDnsApi
import com.doubleangels.nextdnsmanagement.core.api.RecreationSchedule
import com.doubleangels.nextdnsmanagement.core.error.ApiErrorCode
import com.doubleangels.nextdnsmanagement.core.error.ApiProblem
import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.core.model.ApiKey
import com.doubleangels.nextdnsmanagement.core.model.InviteEmail
import com.doubleangels.nextdnsmanagement.core.model.LogLocation
import com.doubleangels.nextdnsmanagement.core.model.LogRetention
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.model.ProfileName
import com.doubleangels.nextdnsmanagement.core.model.RecreationTime
import com.doubleangels.nextdnsmanagement.core.model.RecreationWindow
import com.doubleangels.nextdnsmanagement.core.model.RewriteAnswer
import com.doubleangels.nextdnsmanagement.core.model.Role
import com.doubleangels.nextdnsmanagement.core.model.Weekday
import com.doubleangels.nextdnsmanagement.core.net.ApiClient
import com.doubleangels.nextdnsmanagement.core.net.ApiHosts
import com.doubleangels.nextdnsmanagement.core.net.ApiResult
import com.doubleangels.nextdnsmanagement.core.validation.DomainName
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant

class NextDnsApiTest {

    private lateinit var server: MockWebServer
    private lateinit var client: ApiClient
    private lateinit var api: NextDnsApi
    private var rejections = 0

    private val key = ApiKey.parse("0123456789abcdef0123456789abcdef").valueOrNull()!!
    private val p = ProfileId.parse("abc123").valueOrNull()!!

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        client = ApiClient(
            baseUrl = server.url("/"),
            hosts = ApiHosts(setOf(server.hostName), requireHttps = false),
            sleep = {},
        )
        api = NextDnsApi(client, key) { rejections++ }
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun fixture(name: String): String =
        checkNotNull(javaClass.getResource("/fixtures/$name.json")) { "missing fixture $name" }.readText()

    private fun respond(code: Int = 200, body: String = "") {
        server.enqueue(MockResponse.Builder().code(code).body(body).build())
    }

    private fun serve(name: String) = respond(200, fixture(name))

    private fun <T> run(block: suspend () -> ApiResult<T>): T = when (val r = runBlocking { block() }) {
        is ApiResult.Success -> r.value
        is ApiResult.Failure -> error("Expected success but was ${r.error}")
    }

    private fun <T> fail(block: suspend () -> ApiResult<T>): AppError = when (val r = runBlocking { block() }) {
        is ApiResult.Success -> error("Expected failure but was ${r.value}")
        is ApiResult.Failure -> r.error
    }

    private fun taken(): RecordedRequest = server.takeRequest()

    private fun RecordedRequest.json(): JsonElement = Json.parseToJsonElement(body!!.utf8())

    private fun RecordedRequest.line(): String = "$method ${url.encodedPath}${url.encodedQuery?.let { "?$it" } ?: ""}"

    private fun domain(s: String) = DomainName.parse(s).valueOrNull()!!

    // ---- Reading recorded fixtures ----

    @Test
    fun profiles() {
        serve("profiles")
        val list = run { api.profiles() }
        assertEquals(listOf("abc123", "def456"), list.map { it.id.value })
        assertEquals(listOf(Role.Owner, Role.Viewer), list.map { it.role })
        assertEquals("GET /profiles", taken().line())
    }

    @Test
    fun fullConfigurationIsKeptRaw() {
        serve("profile")
        val config = run { api.profileConfiguration(p) }
        for (section in listOf("setup", "security", "privacy", "parentalControl", "denylist", "allowlist", "settings", "rewrites")) {
            assertTrue(section, config.containsKey(section))
        }
        assertEquals("GET /profiles/abc123", taken().line())
    }

    @Test
    fun setupHidesTheUpdateTokenFromLogs() {
        serve("setup")
        val setup = run { api.setup(p) }
        assertEquals(2, setup.ipv6.size)
        assertEquals(listOf("45.90.28.10", "45.90.30.10"), setup.linkedIp!!.servers)
        assertEquals("0123456789abcdef", setup.linkedIp.updateToken)
        assertFalse(setup.toString().contains("0123456789abcdef"))
        assertTrue(setup.dnscrypt!!.startsWith("sdns://"))
    }

    @Test
    fun members() {
        serve("access")
        assertEquals(emptyList<Any>(), run { api.members(p) })
        serve("access_members")
        val members = run { api.members(p) }
        assertEquals(listOf(false, true), members.map { it.pending })
        assertEquals("viewer", members[1].role)
    }

    @Test
    fun securityKeepsEveryToggleIncludingUnknownOnes() {
        serve("security")
        val security = run { api.security(p) }
        assertEquals(24, security.toggles.size)
        assertEquals(true, security.toggles["cryptojacking"])
        assertEquals(listOf("zip"), security.tlds)

        val future = fixture("security").replace("\"csam\": false", "\"csam\": false, \"futureToggle\": true, \"label\": \"x\"")
        respond(200, future)
        val later = run { api.security(p) }
        assertEquals(true, later.toggles["futureToggle"])
        assertFalse("Strings are not toggles", later.toggles.containsKey("label"))
        assertEquals("futureToggle", later.toggles.keys.last())
    }

    @Test
    fun privacy() {
        serve("privacy")
        val privacy = run { api.privacy(p) }
        assertEquals(true, privacy.toggles["disguisedTrackers"])
        val list = privacy.blocklists.single()
        assertEquals("nextdns-recommended", list.id)
        assertNull("The recommended list has no name: the app supplies one", list.name)
        assertEquals(Instant.parse("2026-12-13T21:00:17Z"), list.updatedOn)
        assertTrue(list.entries!! > 0)
        assertEquals(listOf("apple"), privacy.natives)
    }

    @Test
    fun parentalControlAndRecreation() {
        serve("parentalControl")
        val parental = run { api.parentalControl(p) }
        assertEquals(mapOf("safeSearch" to true, "youtubeRestrictedMode" to true, "blockBypass" to false), parental.toggles)
        val tiktok = parental.services.single()
        assertEquals("tiktok", tiktok.id)
        assertTrue(tiktok.recreation)
        assertEquals("https://www.tiktok.com", tiktok.website)
        assertFalse(parental.categories.single().recreation)
        val monday = parental.recreation.days.getValue(Weekday.Monday)
        assertEquals("18:00:00", monday.start.wire)
        assertEquals("20:30:00", monday.end.wire)
        assertEquals("Europe/Paris", parental.recreation.timezone)
        assertTrue(parental.recreation.unreadable.isEmpty())
    }

    @Test
    fun unreadableRecreationTimesAreReportedNotDropped() {
        respond(200, """{"data":{"recreation":{"times":{
            "monday":{"start":"25:00:00","end":"26:00:00"},
            "tuesday":{"start":"09:15:00","end":"10:00:00"},
            "wednesday":{"start":"20:00:00","end":"18:00:00"},
            "thursday":"nonsense",
            "someday":{"start":"09:00:00","end":"10:00:00"},
            "friday":{"start":"09:00:00","end":"00:00:00"}}}}}""")
        val schedule = run { api.parentalControl(p) }.recreation
        assertEquals(setOf(Weekday.Monday, Weekday.Tuesday, Weekday.Wednesday, Weekday.Thursday), schedule.unreadable)
        assertEquals(setOf(Weekday.Friday), schedule.days.keys)
        assertNull(schedule.timezone)
    }

    @Test
    fun lists() {
        serve("denylist")
        val deny = run { api.list(p, ListKind.Denylist) }
        assertEquals(listOf(true, false, true), deny.map { it.active })
        assertEquals("GET /profiles/abc123/denylist", taken().line())
        serve("allowlist")
        assertTrue(run { api.list(p, ListKind.Allowlist) }.any { it.domain == "xn--bcher-kva.example" })
    }

    @Test
    fun settings() {
        serve("settings")
        val settings = run { api.settings(p) }
        assertTrue(settings.logs.enabled)
        assertEquals(LogRetention.ThreeMonths, LogRetention.fromSeconds(settings.logs.retentionSeconds!!))
        assertEquals("us", settings.logs.location)
        assertFalse(settings.blockPage)
        assertEquals(mapOf("bav" to false, "web3" to false, "csam" to false), settings.toggles)
    }

    @Test
    fun rewrites() {
        serve("rewrites")
        val rewrites = run { api.rewrites(p) }
        assertEquals(listOf("A", "CNAME"), rewrites.map { it.type })
        assertEquals("nas.home.arpa", rewrites[0].name)
    }

    @Test
    fun logs() {
        serve("logs")
        val page = run { api.logs(p, LogQuery(limit = 10, status = "blocked", raw = true, search = "ads", from = "-1d", to = "now", device = "dev1", cursor = "c1")) }
        assertEquals(9, page.entries.size)
        assertEquals("fixturestreamid0001", page.streamId)
        assertNull(page.cursor)
        val blocked = page.entries.filter { it.status == "blocked" }
        assertEquals(3, blocked.size)
        assertEquals("denylist", blocked.first { it.domain == "ads.example.com" }.reasons.single().id)
        assertTrue(page.entries.all { it.encrypted && it.protocol == "DNS-over-HTTPS" })
        assertEquals(
            "GET /profiles/abc123/logs?from=-1d&to=now&status=blocked&search=ads&device=dev1&raw=1&limit=10&cursor=c1",
            taken().line(),
        )
    }

    @Test
    fun logLimitIsChecked() {
        assertTrue(runCatching { LogQuery(limit = 9) }.isFailure)
        assertTrue(runCatching { LogQuery(limit = 1001) }.isFailure)
    }

    @Test
    fun logDeviceIsParsedWhenPresent() {
        respond(200, """{"data":[{"timestamp":"2026-12-15T20:44:41.862Z","domain":"a.example","device":{"id":"D1","name":"Phone\u202E","model":"Pixel"}}]}""")
        val entry = run { api.logs(p) }.entries.single()
        assertEquals("Phone", entry.device!!.name)
        assertEquals("default", entry.status)
        assertTrue(entry.reasons.isEmpty())
    }

    @Test
    fun rawLogFieldsAndAMissingDomain() {
        respond(200, """{"data":[{"timestamp":"2026-12-15T20:44:41.862Z","type":"AAAA","dnssec":true},{"timestamp":"2026-12-15T20:44:40Z","domain":"b.example"}]}""")
        val (raw, plain) = run { api.logs(p) }.entries
        assertEquals("", raw.domain)
        assertEquals("AAAA", raw.type)
        assertEquals(true, raw.dnssec)
        assertNull(plain.type)
        assertNull(plain.dnssec)
    }

    @Test
    fun everyAnalyticsBreakdown() {
        val expected = mapOf(
            AnalyticsMetric.Status to ("analytics_status" to "default"),
            AnalyticsMetric.Domains to ("analytics_domains" to "example.org"),
            AnalyticsMetric.Reasons to ("analytics_reasons" to "blocklist:nextdns-recommended"),
            AnalyticsMetric.Ips to ("analytics_ips" to "192.0.2.10"),
            AnalyticsMetric.Devices to ("analytics_devices" to "__UNIDENTIFIED__"),
            AnalyticsMetric.Protocols to ("analytics_protocols" to "DNS-over-HTTPS"),
            AnalyticsMetric.QueryTypes to ("analytics_queryTypes" to "1"),
            AnalyticsMetric.IpVersions to ("analytics_ipVersions" to "4"),
            AnalyticsMetric.Dnssec to ("analytics_dnssec" to "true"),
            AnalyticsMetric.Encryption to ("analytics_encryption" to "true"),
            AnalyticsMetric.Countries to ("analytics_destinations_countries" to "US"),
            AnalyticsMetric.Gafam to ("analytics_destinations_gafam" to "others"),
        )
        for ((metric, pair) in expected) {
            serve(pair.first)
            val page = run { api.analytics(p, metric, AnalyticsQuery(from = "-1d")) }
            assertEquals("first key of $metric", pair.second, page.rows.first().key)
            assertTrue(page.rows.all { it.queries > 0 })
            val line = taken().line()
            assertTrue(line, line.startsWith("GET /profiles/abc123/analytics/${metric.wire}?"))
            metric.type?.let { assertTrue(line, line.contains("type=$it")) }
        }
    }

    @Test
    fun analyticsDetails() {
        serve("analytics_reasons")
        assertEquals("NextDNS Ads & Trackers Blocklist", run { api.analytics(p, AnalyticsMetric.Reasons) }.rows.first().label)
        serve("analytics_queryTypes")
        assertEquals(listOf("A", "AAAA"), run { api.analytics(p, AnalyticsMetric.QueryTypes) }.rows.map { it.label })
        serve("analytics_ips")
        val ip = run { api.analytics(p, AnalyticsMetric.Ips) }.rows.first()
        assertEquals(64496L, ip.network!!.asn)
        assertTrue(ip.network.vpn)
        assertEquals("US", ip.geo!!.countryCode)
        serve("analytics_destinations_countries")
        assertEquals(listOf("wikipedia.org"), run { api.analytics(p, AnalyticsMetric.Countries) }.rows.single().domains)
        serve("analytics_domains_blocked")
        val blocked = run {
            api.analytics(p, AnalyticsMetric.Domains, AnalyticsQuery(status = "blocked", root = true, limit = 5, cursor = "x", device = "d", to = "now"))
        }
        assertTrue(blocked.rows.isNotEmpty())
        repeat(4) { taken() }
        assertEquals("GET /profiles/abc123/analytics/domains?to=now&device=d&status=blocked&root=true&limit=5&cursor=x", taken().line())
    }

    @Test
    fun series() {
        serve("analytics_status_series")
        val series = run { api.series(p, AnalyticsMetric.Status, AnalyticsQuery(from = "-6h"), intervalSeconds = 3600) }
        assertEquals(6, series.times.size)
        assertEquals(3600L, series.intervalSeconds)
        assertEquals(listOf(0L, 0, 0, 0, 0, 6), series.rows.first { it.key == "default" }.queries)
        assertEquals("GET /profiles/abc123/analytics/status;series?from=-6h&interval=3600", taken().line())

        respond(200, """{"data":[{"status":"default","queries":[1,2]}],"meta":{"series":{"times":["2026-12-15T14:44:53.118Z"]}}}""")
        assertTrue(fail { api.series(p, AnalyticsMetric.Status) } is AppError.Malformed)
    }

    // ---- Catalogs ----

    @Test
    fun catalogsSendNoKey() {
        val catalogs = CatalogApi(client)
        serve("cat_blocklists")
        assertEquals(4, run { catalogs.blocklists("fr") }.size)
        val recorded = taken()
        assertEquals("GET /privacy/blocklists?locale=fr", recorded.line())
        assertNull(recorded.headers["X-Api-Key"])
        serve("cat_natives"); assertTrue(run { catalogs.natives() }.any { it.id == "apple" })
        serve("cat_services"); assertEquals("https://www.tiktok.com", run { catalogs.services() }.first().website)
        serve("cat_categories"); assertTrue(run { catalogs.categories() }.any { it.id == "gambling" })
        serve("cat_tlds"); assertEquals(6, run { catalogs.tlds() }.size)
        serve("tracker")
        val tracker = run { catalogs.tracker("doubleclick") }
        assertEquals("DoubleClick", tracker.name)
        assertEquals("Google", tracker.company!!.name)
        repeat(5) { assertNull(taken().headers["X-Api-Key"]) }
    }

    @Test
    fun catalogCacheSharesSuccessAndRetriesFailure() = runBlocking {
        val catalogs = Catalogs(CatalogApi(client))
        respond(503); respond(503); respond(503)
        assertTrue(catalogs.natives() is ApiResult.Failure)
        serve("cat_natives")
        assertTrue(catalogs.natives() is ApiResult.Success)
        assertTrue(catalogs.natives() is ApiResult.Success)
        assertEquals("one failure with retries, one success, then cache", 4, server.requestCount)
        serve("cat_blocklists"); serve("cat_blocklists")
        catalogs.blocklists("en"); catalogs.blocklists("en"); catalogs.blocklists("de")
        assertEquals(6, server.requestCount)
        catalogs.clear()
        serve("cat_natives"); serve("cat_services"); serve("cat_categories"); serve("cat_tlds")
        catalogs.natives(); catalogs.services(); catalogs.categories(); catalogs.tlds(); catalogs.tlds()
        assertEquals(10, server.requestCount)
        serve("tracker")
        catalogs.tracker("doubleclick"); catalogs.tracker("doubleclick")
        assertEquals(11, server.requestCount)
        catalogs.clear()
        serve("tracker")
        assertTrue(catalogs.tracker("doubleclick") is ApiResult.Success)
        assertEquals(12, server.requestCount)
    }

    // ---- Errors ----

    @Test
    fun errorsAreTyped() {
        respond(404, fixture("notfound"))
        assertEquals(AppError.NotFound, fail { api.security(p) })
        respond(200, """{"errors":[{"code":"duplicate","source":{"pointer":"/id"}}]}""")
        val dup = fail { api.addEntry(p, ListKind.Denylist, domain("ads.example.com")) } as AppError.Rejected
        assertTrue(dup.isDuplicate)
        respond(400, """{"errors":[{"code":"format","source":{"pointer":"/id"}}]}""")
        assertEquals(ApiErrorCode.WrongFormat, (fail { api.addEntry(p, ListKind.Allowlist, domain("a.example")) } as AppError.Rejected).problems.single().code)
        assertEquals(0, rejections)
    }

    @Test
    fun keyRejectionIsReportedOnce() {
        respond(403)
        assertEquals(AppError.KeyRejected, fail { api.settings(p) })
        assertEquals(1, rejections)
    }

    @Test
    fun malformedResponses() {
        respond(200, """{"data":{"id":"abc123"}}""")
        assertTrue(fail { api.profiles() } is AppError.Malformed)
        respond(200, """{"data":[{"id":"NOT VALID","name":"x"}]}""")
        assertTrue(fail { api.profiles() } is AppError.Malformed)
        respond(200, """{"nodata":true}""")
        assertTrue(fail { api.settings(p) } is AppError.Malformed)
        respond(200, """{"data":[{"status":"default"}]}""")
        assertTrue("queries is required", fail { api.analytics(p, AnalyticsMetric.Status) } is AppError.Malformed)
        respond(200, """{"data":[{"queries":3}]}""")
        assertTrue("a row needs a key", fail { api.analytics(p, AnalyticsMetric.Status) } is AppError.Malformed)
        respond(200, """{"data":[{"timestamp":"yesterday","domain":"a.example"}]}""")
        assertTrue(fail { api.logs(p) } is AppError.Malformed)
    }

    // ---- Writes: method, path and body ----

    @Test
    fun profileWrites() {
        serve("profile")
        val created = run { api.createProfile(ProfileName.parse("Kids").valueOrNull()!!) }
        assertEquals("abc123", created.id.value)
        assertEquals("POST /profiles", taken().line())
        respond(204)
        run { api.renameProfile(p, ProfileName.parse("New").valueOrNull()!!) }
        val rename = taken()
        assertEquals("PATCH /profiles/abc123", rename.line())
        assertEquals("""{"name":"New"}""", rename.body!!.utf8())
        respond(204)
        run { api.deleteProfile(p) }
        assertEquals("DELETE /profiles/abc123", taken().line())
        serve("profile")
        run { api.createProfile(kotlinx.serialization.json.buildJsonObject { put("name", kotlinx.serialization.json.JsonPrimitive("Copy")) }) }
        assertEquals("""{"name":"Copy"}""", taken().body!!.utf8())
    }

    @Test
    fun listWrites() {
        respond(204)
        run { api.addEntry(p, ListKind.Allowlist, domain("bücher.example"), active = false) }
        val add = taken()
        assertEquals("POST /profiles/abc123/allowlist", add.line())
        assertEquals("""{"id":"xn--bcher-kva.example","active":false}""", add.body!!.utf8())

        respond(204)
        run { api.restoreEntry(p, ListKind.Denylist, ListEntry("under_score.example", active = false)) }
        assertEquals("""{"id":"under_score.example","active":false}""", taken().body!!.utf8())

        respond(204)
        run { api.setEntryActive(p, ListKind.Denylist, "ads.example.com", true) }
        val patch = taken()
        assertEquals("PATCH /profiles/abc123/denylist/ads.example.com", patch.line())
        assertEquals("""{"active":true}""", patch.body!!.utf8())

        respond(204)
        run { api.removeEntry(p, ListKind.Denylist, "zip") }
        assertEquals("DELETE /profiles/abc123/denylist/zip", taken().line())

        respond(204)
        run { api.replaceList(p, ListKind.Denylist, listOf(ListEntry("a.example", true), ListEntry("b.example", false))) }
        val put = taken()
        assertEquals("PUT /profiles/abc123/denylist", put.line())
        assertEquals("""[{"id":"a.example","active":true},{"id":"b.example","active":false}]""", put.body!!.utf8())
    }

    @Test
    fun sectionWrites() {
        repeat(13) { respond(204) }
        run { api.setSecurity(p, "aiThreatDetection", true) }
        run { api.addTld(p, "zip") }
        run { api.removeTld(p, "zip") }
        run { api.setPrivacy(p, "allowAffiliate", false) }
        run { api.addBlocklist(p, "oisd") }
        run { api.removeBlocklist(p, "oisd") }
        run { api.addNative(p, "apple") }
        run { api.removeNative(p, "apple") }
        run { api.setParental(p, "safeSearch", true) }
        run { api.addService(p, "tiktok", recreation = true) }
        run { api.updateService(p, "tiktok", active = false) }
        run { api.removeService(p, "tiktok") }
        run { api.setSetting(p, "bav", true) }
        val expected = listOf(
            "PATCH /profiles/abc123/security" to """{"aiThreatDetection":true}""",
            "POST /profiles/abc123/security/tlds" to """{"id":"zip"}""",
            "DELETE /profiles/abc123/security/tlds/zip" to "",
            "PATCH /profiles/abc123/privacy" to """{"allowAffiliate":false}""",
            "POST /profiles/abc123/privacy/blocklists" to """{"id":"oisd"}""",
            "DELETE /profiles/abc123/privacy/blocklists/oisd" to "",
            "POST /profiles/abc123/privacy/natives" to """{"id":"apple"}""",
            "DELETE /profiles/abc123/privacy/natives/apple" to "",
            "PATCH /profiles/abc123/parentalControl" to """{"safeSearch":true}""",
            "POST /profiles/abc123/parentalControl/services" to """{"id":"tiktok","active":true,"recreation":true}""",
            "PATCH /profiles/abc123/parentalControl/services/tiktok" to """{"active":false}""",
            "DELETE /profiles/abc123/parentalControl/services/tiktok" to "",
            "PATCH /profiles/abc123/settings" to """{"bav":true}""",
        )
        for ((line, body) in expected) {
            val r = taken()
            assertEquals(line, r.line())
            assertEquals(line, body, r.body?.utf8().orEmpty())
        }
        repeat(3) { respond(204) }
        run { api.addCategory(p, "gambling") }
        run { api.updateCategory(p, "gambling", recreation = true) }
        run { api.removeCategory(p, "gambling") }
        assertEquals("POST /profiles/abc123/parentalControl/categories", taken().line())
        assertEquals("""{"recreation":true}""", taken().body!!.utf8())
        assertEquals("DELETE /profiles/abc123/parentalControl/categories/gambling", taken().line())
    }

    @Test
    fun invalidTogglesAndRolesAreRefusedLocally() {
        assertEquals(AppError.Invalid(ValidationError.InvalidCharacters), fail { api.setSecurity(p, "a\"b", true) })
        assertEquals(AppError.Invalid(ValidationError.InvalidCharacters), fail { api.setSetting(p, "", true) })
        val email = InviteEmail.parse("friend@example.com").valueOrNull()!!
        assertEquals(AppError.Invalid(ValidationError.NotAllowedValue), fail { api.invite(p, email, Role.Owner) })
        assertEquals(0, server.requestCount)
        respond(200, """{"data":{}}""")
        run { api.invite(p, email, Role.Editor) }
        val invite = taken()
        assertEquals("POST /profiles/abc123/access", invite.line())
        assertEquals("""{"email":"friend@example.com","role":"editor"}""", invite.body!!.utf8())
    }

    @Test
    fun settingsWrites() {
        repeat(4) { respond(204) }
        run { api.setLogs(p, enabled = true, retention = LogRetention.OneWeek, dropIp = true) }
        run { api.setLogs(p, dropDomain = false) }
        run { api.setBlockPage(p, true) }
        run { api.setPerformance(p, ecs = true, cnameFlattening = false) }
        taken().let {
            assertEquals("PATCH /profiles/abc123/settings/logs", it.line())
            assertEquals("""{"enabled":true,"retention":604800,"drop":{"ip":true}}""", it.body!!.utf8())
        }
        assertEquals("""{"drop":{"domain":false}}""", taken().body!!.utf8())
        assertEquals("""{"enabled":true}""", taken().body!!.utf8())
        assertEquals("""{"ecs":true,"cnameFlattening":false}""", taken().body!!.utf8())
        respond(204)
        run { api.setPerformance(p, cacheBoost = true) }
        assertEquals("""{"cacheBoost":true}""", taken().body!!.utf8())
    }

    @Test
    fun recreationWrite() {
        respond(204)
        val window = RecreationWindow.of(RecreationTime.parse("18:00").valueOrNull()!!, RecreationTime.MIDNIGHT).valueOrNull()!!
        run { api.setRecreation(p, RecreationSchedule(mapOf(Weekday.Friday to window), "Europe/Paris", emptySet())) }
        val r = taken()
        assertEquals("PATCH /profiles/abc123/parentalControl", r.line())
        assertEquals("""{"recreation":{"times":{"friday":{"start":"18:00:00","end":"00:00:00"}},"timezone":"Europe/Paris"}}""", r.body!!.utf8())
    }

    @Test
    fun duplicateFollowsTheRecipe() {
        serve("profile")
        respond(200, """{"data":{"id":"new123","fingerprint":"f","role":"owner","name":"Copy"}}""")
        val rewrites = Json.parseToJsonElement(fixture("profile")).jsonObject["data"]!!.jsonObject["rewrites"]!!.jsonArray
        repeat(rewrites.size) { respond(200, """{"data":{"id":"r$it","name":"a","type":"A","content":"192.0.2.1"}}""") }
        val result = run { api.duplicateProfile(p, ProfileName.parse("Copy").valueOrNull()!!) }
        assertEquals("new123", result.profile.id.value)
        assertEquals(0, result.rewritesMissing)
        assertEquals("GET /profiles/abc123", taken().line())
        val create = taken()
        assertEquals("POST /profiles", create.line())
        val body = Json.parseToJsonElement(create.body!!.utf8()).jsonObject
        assertEquals("\"Copy\"", body["name"].toString())
        for (gone in listOf("id", "fingerprint", "setup", "rewrites")) assertFalse(gone, body.containsKey(gone))
        val blocklists = body["privacy"]!!.jsonObject["blocklists"]!!.jsonArray
        assertTrue(blocklists.all { it.jsonObject.keys == setOf("id") })
        val services = body["parentalControl"]!!.jsonObject["services"]!!.jsonArray
        assertTrue(services.all { it.jsonObject.keys.all { k -> k in setOf("id", "active", "recreation") } })
        assertTrue(body["security"]!!.jsonObject["tlds"]!!.jsonArray.all { it.jsonObject.keys == setOf("id") })
        repeat(rewrites.size) { assertEquals("POST /profiles/new123/rewrites", taken().line()) }
    }

    @Test
    fun copySectionsPatchesEachSectionAndSyncsTldsAndRewrites() {
        val source = """{"data":{"id":"abc123","name":"Home",
            "security":{"cryptojacking":true,"tlds":[{"id":"zip"},{"id":"mov"}]},
            "privacy":{"blocklists":[{"id":"oisd","name":"OISD","entries":5}]},
            "denylist":[{"id":"bad.example","active":true}],
            "settings":{"web3":true,"logs":{"enabled":true,"location":"eu","retention":86400}},
            "rewrites":[{"id":"1","name":"r.example","type":"A","content":"192.0.2.1"}]}}"""
        respond(200, source)
        respond(204) // security
        respond(204) // privacy
        respond(204) // denylist
        respond(204) // settings
        respond(200, """{"data":{"threatIntelligenceFeeds":true,"tlds":[{"id":"zip"},{"id":"xyz"}]}}""")
        respond(204) // remove xyz
        respond(204) // add mov
        respond(200, """{"data":[{"id":"old","name":"o.example","type":"A","content":"192.0.2.9"}]}""")
        respond(204) // remove old rewrite
        respond(400, """{"errors":[{"code":"invalid"}]}""") // add rewrite refused
        val sections = setOf(CopySection.Security, CopySection.Privacy, CopySection.Denylist, CopySection.Settings, CopySection.Rewrites)
        val result = run { api.copySections(p, ProfileId.parse("def456").valueOrNull()!!, sections) }
        assertEquals(1, result.failed)
        assertEquals("GET /profiles/abc123", taken().line())
        val security = taken()
        assertEquals("PATCH /profiles/def456", security.line())
        assertEquals("""{"security":{"cryptojacking":true}}""", security.body!!.utf8())
        assertEquals("""{"privacy":{"blocklists":[{"id":"oisd"}]}}""", taken().body!!.utf8())
        assertEquals("""{"denylist":[{"id":"bad.example","active":true}]}""", taken().body!!.utf8())
        assertEquals("""{"settings":{"web3":true,"logs":{"enabled":true,"retention":86400}}}""", taken().body!!.utf8())
        assertEquals("GET /profiles/def456/security", taken().line())
        assertEquals("DELETE /profiles/def456/security/tlds/xyz", taken().line())
        assertEquals("POST /profiles/def456/security/tlds", taken().line())
        assertEquals("GET /profiles/def456/rewrites", taken().line())
        assertEquals("DELETE /profiles/def456/rewrites/old", taken().line())
        assertEquals("POST /profiles/def456/rewrites", taken().line())

        respond(404, """{"errors":[{"code":"notFound"}]}""")
        assertTrue(fail { api.copySections(p, p, sections) } is AppError.NotFound)
    }

    @Test
    fun duplicateReportsRewritesItCouldNotAdd() {
        val config = """{"data":{"id":"abc123","name":"Home","settings":{},"rewrites":[
            {"id":"1","name":"a.example","type":"A","content":"192.0.2.1"},
            {"id":"2","name":"b.example","type":"A","content":"192.0.2.2"},
            {"id":"3","name":"c.example","type":"A","content":"192.0.2.3"}]}}"""
        respond(200, config)
        respond(200, """{"data":{"id":"new123","fingerprint":"f","role":"owner","name":"Copy"}}""")
        respond(200, """{"errors":[{"code":"invalid"}]}""")
        respond(429, """{"errors":[{"code":"rateLimit"}]}""")
        val result = run { api.duplicateProfile(p, ProfileName.parse("Copy").valueOrNull()!!) }
        assertEquals("One refused, then the rate limit stops the rest", 3, result.rewritesMissing)

        respond(429, """{"errors":[{"code":"rateLimit"}]}""")
        respond(429, """{"errors":[{"code":"rateLimit"}]}""")
        respond(429, """{"errors":[{"code":"rateLimit"}]}""")
        assertTrue(fail { api.duplicateProfile(p, ProfileName.parse("Copy").valueOrNull()!!) } is AppError.RateLimited)
    }

    @Test
    fun memberWritesAndLogLocation() {
        respond(204)
        run { api.setMemberRole(p, "nobody@example.com", Role.Editor) }
        taken().let {
            assertEquals("PATCH /profiles/abc123/access/nobody%40example.com", it.line())
            assertEquals("""{"role":"editor"}""", it.body!!.utf8())
        }
        respond(204)
        run { api.removeMember(p, "nobody@example.com") }
        assertEquals("DELETE /profiles/abc123/access/nobody%40example.com", taken().line())
        assertEquals(AppError.Invalid(ValidationError.NotAllowedValue), fail { api.setMemberRole(p, "x@example.com", Role.Owner) })

        respond(204)
        run { api.setLogs(p, location = LogLocation.Switzerland) }
        assertEquals("""{"location":"ch"}""", taken().body!!.utf8())
        assertEquals(LogLocation.EuropeanUnion, LogLocation.fromWire("eu"))
        assertEquals(null, LogLocation.fromWire("gb"))
    }

    @Test
    fun ddnsProblemsInA200AreFailures() {
        respond(200, """{"errors":[{"code":"different"}]}""")
        val error = fail { api.setLinkedIpDdns(p, domain("home.example.org")) }
        assertEquals(AppError.Rejected(listOf(ApiProblem(ApiErrorCode.Different))), error)
    }

    @Test
    fun linkCurrentIpUsesTheUpdateUrlWithoutTheKey() {
        val linking = NextDnsApi(client, key, linkIpBase = server.url("/link/"))
        respond(200, "203.0.113.7\n")
        assertEquals("203.0.113.7", run { linking.linkCurrentIp(p, "0123abcdEF") })
        val request = taken()
        assertEquals("GET /link/abc123/0123abcdEF", request.line())
        assertEquals(null, request.headers["X-Api-Key"])

        respond(200, "<html>oops</html>")
        assertTrue(fail { linking.linkCurrentIp(p, "0123abcdEF") } is AppError.Malformed)
        taken()

        respond(403, "")
        assertEquals(AppError.Server(403), fail { linking.linkCurrentIp(p, "0123abcdEF") })
        assertEquals("A refused update URL is not a rejected key", 0, rejections)
        taken()

        respond(429, "")
        assertEquals(AppError.RateLimited(null), fail { linking.linkCurrentIp(p, "0123abcdEF") })
        taken()

        respond(200, "x".repeat(2000))
        assertTrue(fail { linking.linkCurrentIp(p, "0123abcdEF") } is AppError.Malformed)
        taken()

        val count = server.requestCount
        assertEquals(AppError.Invalid(ValidationError.InvalidCharacters), fail { linking.linkCurrentIp(p, "../x") })
        assertEquals("A bad token is never sent", count, server.requestCount)
    }

    @Test
    fun linkCurrentIpNeedsHttpsWhenTheHostsDo() {
        val strict = ApiClient(baseUrl = server.url("/"), sleep = {})
        val linking = NextDnsApi(strict, key, linkIpBase = server.url("/link/"))
        assertTrue(fail { linking.linkCurrentIp(p, "abc") } is AppError.Malformed)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun setupAndRewriteWrites() {
        respond(200, """{"data":{}}""")
        respond(200, """{"data":{}}""")
        run { api.setLinkedIpDdns(p, domain("home.example.org")) }
        run { api.setLinkedIpDdns(p, null) }
        taken().let {
            assertEquals("PATCH /profiles/abc123/setup/linkedIp", it.line())
            assertEquals("""{"ddns":"home.example.org"}""", it.body!!.utf8())
        }
        assertEquals("""{"ddns":null}""", taken().body!!.utf8())

        respond(200, """{"data":{"id":"r1","name":"nas.home.arpa","type":"A","content":"192.168.1.10"}}""")
        val answer = RewriteAnswer.parse("192.168.1.10").valueOrNull()!!
        val rewrite = run { api.addRewrite(p, domain("nas.home.arpa"), answer) }
        assertEquals("r1", rewrite.id)
        assertEquals("""{"name":"nas.home.arpa","content":"192.168.1.10"}""", taken().body!!.utf8())
        respond(204)
        run { api.removeRewrite(p, "r1") }
        assertEquals("DELETE /profiles/abc123/rewrites/r1", taken().line())
        respond(204)
        run { api.clearLogs(p) }
        assertEquals("DELETE /profiles/abc123/logs", taken().line())
    }

    @Test
    fun directoryUsesTheGivenKey() {
        serve("profiles")
        val other = ApiKey.parse("ffffffffffffffffffffffffffffffff").valueOrNull()!!
        val list = run { ApiProfileDirectory(client).list(other) }
        assertEquals(2, list.size)
        assertEquals(other.reveal(), taken().headers["X-Api-Key"])
        assertTrue(Json.parseToJsonElement(fixture("profiles")).jsonObject.containsKey("data"))
    }
}
