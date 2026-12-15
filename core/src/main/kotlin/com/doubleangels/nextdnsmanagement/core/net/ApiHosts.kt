package com.doubleangels.nextdnsmanagement.core.net

import com.doubleangels.nextdnsmanagement.core.model.ApiKey
import okhttp3.Interceptor
import okhttp3.Response

/** The only hosts that ever receive the API key. */
public class ApiHosts(public val hosts: Set<String>, public val requireHttps: Boolean = true) {

    public fun accepts(scheme: String, host: String): Boolean =
        host in hosts && (!requireHttps || scheme == "https")

    public companion object {
        public const val HEADER: String = "X-Api-Key"
        public val NEXTDNS: ApiHosts = ApiHosts(setOf("api.nextdns.io", "ipv4.api.nextdns.io"))
    }
}

/** Carries the key on a request as a tag, so only [ApiKeyInterceptor] turns it into a header. */
internal class ApiKeyTag(val key: ApiKey)

/**
 * Adds `X-Api-Key` from the request's tag, only for [ApiHosts]. Any `X-Api-Key`
 * header set elsewhere is removed first, so the key cannot reach another host
 * even by mistake.
 */
internal class ApiKeyInterceptor(private val hosts: ApiHosts) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val builder = request.newBuilder().removeHeader(ApiHosts.HEADER)
        val tag = request.tag(ApiKeyTag::class)
        if (tag != null && hosts.accepts(request.url.scheme, request.url.host)) {
            builder.header(ApiHosts.HEADER, tag.key.reveal())
        }
        return chain.proceed(builder.build())
    }
}
