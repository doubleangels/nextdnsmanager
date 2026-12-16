package com.doubleangels.nextdnsmanagement.design.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.core.error.AppError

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
    is AppError.Rejected, is AppError.Malformed, is AppError.Invalid, AppError.StorageUnavailable -> stringResource(R.string.error_generic)
}
