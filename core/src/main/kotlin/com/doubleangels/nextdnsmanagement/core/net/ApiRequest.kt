package com.doubleangels.nextdnsmanagement.core.net

import kotlinx.serialization.json.JsonElement

public enum class HttpMethod(public val idempotent: Boolean) {
    GET(true),
    PUT(true),
    DELETE(true),
    // PATCH bodies carry absolute values, but a retried PATCH could still land after
    // a newer one from the mutation queue, so PATCH is not retried.
    PATCH(false),
    POST(false),
}

/**
 * One API call. [path] holds raw segments, such as `listOf("profiles", id, "denylist", domain)`.
 * Each segment is encoded on its own, so a value can never add or climb path segments.
 */
public data class ApiRequest(
    val method: HttpMethod,
    val path: List<String>,
    val query: List<Pair<String, String>> = emptyList(),
    val body: JsonElement? = null,
)
