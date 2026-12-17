package com.doubleangels.nextdnsmanagement.design.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.core.error.ApiErrorCode
import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError

/** A short, translated message for an error. Raw exception text never reaches the screen (section 2.4). */
@Composable
fun errorMessage(error: AppError): String = when (error) {
    AppError.Offline -> stringResource(R.string.error_offline)
    AppError.Timeout -> stringResource(R.string.error_timeout)
    AppError.Tls -> stringResource(R.string.error_tls)
    AppError.KeyRejected -> stringResource(R.string.error_key_rejected)
    AppError.NotFound -> stringResource(R.string.error_not_found)
    is AppError.RateLimited -> stringResource(R.string.error_rate_limited)
    is AppError.Server -> stringResource(R.string.error_server, error.status)
    is AppError.Invalid -> validationMessage(error.error)
    is AppError.Rejected -> when {
        error.isListFull -> error.problems.firstNotNullOfOrNull { it.limit }
            ?.let { pluralStringResource(R.plurals.error_list_full_limit, it, it) }
            ?: stringResource(R.string.error_list_full)
        error.isDuplicate -> stringResource(R.string.error_duplicate)
        error.problems.any { it.code == ApiErrorCode.Different } -> stringResource(R.string.error_ddns_different)
        else -> stringResource(R.string.error_generic)
    }
    is AppError.Malformed, AppError.StorageUnavailable -> stringResource(R.string.error_generic)
}

/** A short, translated message for input that failed validation. */
@Composable
fun validationMessage(error: ValidationError): String = stringResource(
    when (error) {
        ValidationError.Empty -> R.string.validation_empty
        ValidationError.TooLong, ValidationError.NameTooLong, ValidationError.LabelTooLong -> R.string.validation_too_long
        ValidationError.TooShort -> R.string.validation_too_short
        ValidationError.InvalidCharacters -> R.string.validation_characters
        ValidationError.NotADomain -> R.string.validation_not_domain
        ValidationError.IpAddressNotAllowed -> R.string.validation_ip
        ValidationError.InvalidFormat, ValidationError.UnknownTld, ValidationError.NotAllowedValue,
        ValidationError.EndBeforeStart, ValidationError.PathTraversal,
        -> R.string.validation_format
    },
)
