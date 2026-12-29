package com.doubleangels.nextdnsmanagement.core.setup

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * What NextDNS's own test page says about this device's DNS: whether its queries reach
 * NextDNS, for which profile, over which protocol and through which server, and how long
 * the round trip took. The client address it also returns is not kept.
 */
public data class ConnectionReport(
    val usingNextDns: Boolean,
    val profile: String?,
    /** The wire name, such as `DOH`. [protocolLabel] is the readable one. */
    val protocol: String?,
    val server: String?,
    val latencyMs: Long,
) {
    /** `DoH`, `DoT`, `DoQ` or plain `DNS`, as people know them. */
    val protocolLabel: String? get() = when (protocol?.uppercase()) {
        null -> null
        "DOH", "DOH3" -> "DoH"
        "DOT" -> "DoT"
        "DOQ" -> "DoQ"
        "UDP", "TCP" -> "DNS"
        else -> protocol
    }
}

/** Calls the test page with a client of its own, so the API key is never sent there. */
public object ConnectionTest {
    public val URL: HttpUrl = "https://test.nextdns.io".toHttpUrl()

    private val json = Json { ignoreUnknownKeys = true }

    /** The report in [body], or null when it is not the test page's answer. */
    public fun parse(body: String, latencyMs: Long): ConnectionReport? {
        val obj = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: return null
        fun text(key: String) = (obj[key])?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.takeIf { it.isNotBlank() }
        val status = text("status") ?: return null
        return ConnectionReport(
            usingNextDns = status == "ok",
            profile = text("profile"),
            protocol = text("protocol"),
            server = text("server"),
            latencyMs = latencyMs,
        )
    }

    /** Runs the test, or null when the device is offline or the page did not answer as expected. */
    public suspend fun run(base: OkHttpClient = OkHttpClient(), url: HttpUrl = URL, now: () -> Long = System::nanoTime): ConnectionReport? =
        withContext(Dispatchers.IO) {
            val client = base.newBuilder()
                .cache(null)
                .followRedirects(false)
                .connectTimeout(5, TimeUnit.SECONDS)
                .callTimeout(8, TimeUnit.SECONDS)
                .build()
            val request = Request.Builder().url(url).header("Cache-Control", "no-cache").build()
            try {
                val start = now()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    val body = response.body.byteStream().readNBytes(MAX_BODY).decodeToString()
                    parse(body, (now() - start) / 1_000_000)
                }
            } catch (_: IOException) {
                null
            }
        }

    private const val MAX_BODY = 4_096
}
