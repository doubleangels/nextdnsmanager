package com.doubleangels.nextdnsmanagement.core

import com.doubleangels.nextdnsmanagement.core.error.ApiErrorCode
import com.doubleangels.nextdnsmanagement.core.error.ApiProblem
import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.core.error.HttpErrors
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.route.Destination
import com.doubleangels.nextdnsmanagement.core.route.Route
import com.doubleangels.nextdnsmanagement.core.route.RouteCodec
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteAndErrorTest {

    private val account = AccountId.parse("0123456789abcdef0123456789abcdef").valueOrNull()!!
    private val other = AccountId.parse("ffffffffffffffffffffffffffffffff").valueOrNull()!!
    private val p1 = ProfileId.parse("abc123").valueOrNull()!!
    private val p2 = ProfileId.parse("def456").valueOrNull()!!

    @Test
    fun roundTrip() {
        for (d in Destination.entries) {
            val route = Route(account, p1, d)
            assertEquals(route, RouteCodec.decode(RouteCodec.encode(route)).valueOrNull())
        }
    }

    @Test
    fun malformedRoutes() {
        val a = account.value
        val cases = listOf(
            null to ValidationError.Empty,
            "" to ValidationError.Empty,
            "v1/$a/abc123" to ValidationError.InvalidFormat,
            "v1/$a/abc123/logs/extra" to ValidationError.InvalidFormat,
            "v2/$a/abc123/logs" to ValidationError.InvalidFormat,
            "v1/$a/../logs" to ValidationError.PathTraversal,
            "v1/../abc123/logs" to ValidationError.PathTraversal,
            "v1/$a/ABC123/logs" to ValidationError.InvalidFormat,
            "v1/$a/ abc123/logs" to ValidationError.InvalidFormat,
            "v1/$a/abc%2F123/logs" to ValidationError.InvalidFormat,
            "v1/short/abc123/logs" to ValidationError.InvalidFormat,
            "v1/$a/abc123/" + "x".repeat(300) to ValidationError.TooLong,
            "v1/$a/\u202Eabc123/logs" to ValidationError.InvalidFormat,
        )
        for ((input, expected) in cases) assertResult(input.toString(), RouteCodec.decode(input), expected)
    }

    @Test
    fun unknownDestinationOpensOverview() {
        val decoded = RouteCodec.decode("v1/${account.value}/abc123/futureScreen").valueOrNull()!!
        assertEquals(Destination.Overview, decoded.destination)
    }

    @Test
    fun resolveAgainstStoredAccounts() {
        val known = mapOf(account to listOf(p2, p1))
        val exact = Route(account, p1, Destination.Logs)
        assertEquals(exact, RouteCodec.resolve(exact, known))
        assertEquals(
            "a removed profile opens the account's first profile",
            Route(account, p2, Destination.Overview),
            RouteCodec.resolve(Route(account, ProfileId.parse("zzz999").valueOrNull()!!, Destination.Logs), known),
        )
        assertNull("a removed account opens the default screen", RouteCodec.resolve(Route(other, p1, Destination.Logs), known))
        assertNull(RouteCodec.resolve(exact, mapOf(account to emptyList())))
    }

    @Test
    fun httpErrorMapping() {
        val dup = listOf(ApiProblem(ApiErrorCode.fromWire("duplicate")))
        assertNull(HttpErrors.fromStatus(200, emptyList(), null))
        assertNull(HttpErrors.fromStatus(204, emptyList(), null))
        val rejected = HttpErrors.fromStatus(200, dup, null)
        assertTrue("errors in a 200 body", rejected is AppError.Rejected && rejected.isDuplicate)
        assertEquals(AppError.KeyRejected, HttpErrors.fromStatus(401, emptyList(), null))
        assertEquals(AppError.KeyRejected, HttpErrors.fromStatus(403, emptyList(), null))
        assertEquals(AppError.NotFound, HttpErrors.fromStatus(404, listOf(ApiProblem(ApiErrorCode.NotFound)), null))
        assertEquals(AppError.RateLimited(30), HttpErrors.fromStatus(429, listOf(ApiProblem(ApiErrorCode.RateLimit)), 30))
        assertEquals(AppError.RateLimited(null), HttpErrors.fromStatus(429, emptyList(), null))
        val schema = listOf(ApiProblem(ApiErrorCode.fromWire("enum"), pointer = "/retention"))
        assertEquals(AppError.Rejected(schema), HttpErrors.fromStatus(400, schema, null))
        assertEquals(AppError.Server(400), HttpErrors.fromStatus(400, emptyList(), null))
        assertEquals(AppError.Server(503), HttpErrors.fromStatus(503, emptyList(), null))
        assertEquals(ApiErrorCode.Unknown("brandNew"), ApiErrorCode.fromWire("brandNew"))
    }
}
