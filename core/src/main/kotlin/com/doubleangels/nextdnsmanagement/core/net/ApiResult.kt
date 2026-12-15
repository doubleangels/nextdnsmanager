package com.doubleangels.nextdnsmanagement.core.net

import com.doubleangels.nextdnsmanagement.core.error.AppError
import kotlinx.serialization.json.JsonElement

/** The outcome of an API call. */
public sealed interface ApiResult<out T> {
    public data class Success<out T>(val value: T) : ApiResult<T>
    public data class Failure(val error: AppError) : ApiResult<Nothing>
}

/** A successful response: its status and its parsed body, null when the body was empty (204). */
public data class ApiResponse(val status: Int, val body: JsonElement?)

public inline fun <T, R> ApiResult<T>.map(transform: (T) -> R): ApiResult<R> = when (this) {
    is ApiResult.Success -> ApiResult.Success(transform(value))
    is ApiResult.Failure -> this
}
