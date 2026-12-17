package com.doubleangels.nextdnsmanagement.core.error

import com.doubleangels.nextdnsmanagement.core.validation.ValidationError

/**
 * Every failure the app can show. Repositories map HTTP status codes and the
 * API's error bodies into this, so screens never see raw status codes.
 */
public sealed interface AppError {

    /** No network, DNS failure or a dropped connection. Retrying may help. */
    public data object Offline : AppError

    public data object Timeout : AppError

    /** The TLS handshake failed: a captive portal, a proxy or a wrong clock. */
    public data object Tls : AppError

    /** 401 or 403. The account's key was revoked or lacks access. */
    public data object KeyRejected : AppError

    public data object NotFound : AppError

    /** 429. [retryAfterSeconds] is null when the server did not say. */
    public data class RateLimited(val retryAfterSeconds: Long?) : AppError

    public data class Server(val status: Int) : AppError

    /**
     * The API rejected the request. NextDNS sends some of these with HTTP 200,
     * so the body is checked on every status.
     */
    public data class Rejected(val problems: List<ApiProblem>) : AppError {
        public val isDuplicate: Boolean get() = problems.any { it.code == ApiErrorCode.Duplicate }

        /** True when a list would go over its limit. [ApiProblem.limit] says how many entries it holds. */
        public val isListFull: Boolean get() = problems.any { it.code == ApiErrorCode.ListLimitExceeded }
    }

    /** The response did not match the expected shape. */
    public data class Malformed(val detail: String) : AppError

    /** Input was rejected before any request was made. */
    public data class Invalid(val error: ValidationError) : AppError

    /** The Keystore or the vault file is unusable. */
    public data object StorageUnavailable : AppError
}

/** One entry of the API's `errors` array. */
public data class ApiProblem(
    val code: ApiErrorCode,
    /** JSON pointer into the request body, such as `/name`. */
    val pointer: String? = null,
    /** Query parameter name, such as `limit`. */
    val parameter: String? = null,
    /** The limit the request went over, for `listLimitExceeded`. */
    val limit: Int? = null,
)

/** Error codes seen in M0.2. Unknown codes are kept so new ones still show something. */
public sealed interface ApiErrorCode {
    public val wire: String

    public data object NotFound : ApiErrorCode { override val wire: String = "notFound" }
    public data object Duplicate : ApiErrorCode { override val wire: String = "duplicate" }
    public data object Invalid : ApiErrorCode { override val wire: String = "invalid" }
    public data object Extraneous : ApiErrorCode { override val wire: String = "extraneous" }
    public data object NotAllowedValue : ApiErrorCode { override val wire: String = "enum" }
    public data object TooShort : ApiErrorCode { override val wire: String = "minLength" }
    public data object TooLong : ApiErrorCode { override val wire: String = "maxLength" }
    public data object BelowMinimum : ApiErrorCode { override val wire: String = "minimum" }
    public data object AboveMaximum : ApiErrorCode { override val wire: String = "maximum" }
    public data object WrongType : ApiErrorCode { override val wire: String = "type" }
    /** A value with the wrong format, such as a Unicode domain where punycode is required. */
    public data object WrongFormat : ApiErrorCode { override val wire: String = "format" }
    public data object RateLimit : ApiErrorCode { override val wire: String = "rateLimit" }
    /** A denylist or allowlist would go over its limit (5,000 entries in December 2026). */
    public data object ListLimitExceeded : ApiErrorCode { override val wire: String = "listLimitExceeded" }
    /** The request body was over the server's size limit (1 MiB). Sent with HTTP 413. */
    public data object ContentTooLarge : ApiErrorCode { override val wire: String = "contentTooLarge" }
    /** A DDNS hostname that does not resolve to the linked IP. Sent with HTTP 200 (M14). */
    public data object Different : ApiErrorCode { override val wire: String = "different" }
    public data class Unknown(override val wire: String) : ApiErrorCode

    public companion object {
        private val known: List<ApiErrorCode> = listOf(
            NotFound, Duplicate, Invalid, Extraneous, NotAllowedValue, TooShort, TooLong,
            BelowMinimum, AboveMaximum, WrongType, WrongFormat, RateLimit, ListLimitExceeded, ContentTooLarge, Different,
        )

        public fun fromWire(value: String): ApiErrorCode = known.firstOrNull { it.wire == value } ?: Unknown(value)
    }
}

/** Maps a response to an error. Returns null when the response is a success. */
public object HttpErrors {
    public fun fromStatus(status: Int, problems: List<ApiProblem>, retryAfterSeconds: Long?): AppError? = when {
        status == 401 || status == 403 -> AppError.KeyRejected
        status == 404 -> AppError.NotFound
        status == 429 -> AppError.RateLimited(retryAfterSeconds)
        problems.isNotEmpty() -> AppError.Rejected(problems)
        status in 500..599 -> AppError.Server(status)
        status !in 200..299 -> AppError.Server(status)
        else -> null
    }
}
