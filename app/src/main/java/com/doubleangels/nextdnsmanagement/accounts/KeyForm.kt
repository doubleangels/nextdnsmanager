package com.doubleangels.nextdnsmanagement.accounts

import androidx.compose.ui.semantics.isSensitiveData
import androidx.compose.ui.semantics.semantics
import com.doubleangels.nextdnsmanagement.shell.SecureScreen
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.design.components.ConfirmDialog
import com.doubleangels.nextdnsmanagement.shell.KeyError
import kotlinx.coroutines.launch

const val KEY_FIELD_TAG: String = "apiKeyField"

/**
 * API key entry, shared by sign-in, "Add account", key replacement and the
 * rejected-key screen. The key is held in plain `remember`, never in saved
 * instance state, so it is not written to disk if the process is stopped.
 *
 * @param onSubmit checks and stores the key. `force` is true after the user
 *   confirms a key that sees none of the account's profiles.
 * @param accountLabel names the account in that confirmation.
 */
@Composable
fun KeyForm(
    submitLabel: String,
    onSubmit: suspend (key: String, force: Boolean) -> KeyError?,
    modifier: Modifier = Modifier,
    accountLabel: String? = null,
    onDone: () -> Unit = {},
) {
    SecureScreen()
    var key by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<KeyError?>(null) }
    val scope = rememberCoroutineScope()

    fun submit(force: Boolean) {
        if (busy || key.isBlank()) return
        busy = true
        error = null
        scope.launch {
            val result = onSubmit(key, force)
            busy = false
            if (result == null) onDone() else error = result
        }
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        OutlinedTextField(
            value = key,
            onValueChange = { key = it; error = null },
            label = { Text(stringResource(R.string.onboarding_key_label)) },
            singleLine = true,
            enabled = !busy,
            isError = error != null && error != KeyError.NoSharedProfiles,
            supportingText = {
                val shown = error?.takeIf { it != KeyError.NoSharedProfiles }
                Text(stringResource(shown?.message() ?: R.string.onboarding_key_storage))
            },
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { submit(force = false) }),
            trailingIcon = {
                IconButton(onClick = { visible = !visible }) {
                    Icon(
                        if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = stringResource(if (visible) R.string.onboarding_hide_key else R.string.onboarding_show_key),
                    )
                }
            },
            // Kept out of accessibility event text and content capture, like a password.
            modifier = Modifier.fillMaxWidth().testTag(KEY_FIELD_TAG).semantics { isSensitiveData = true },
        )
        Button(onClick = { submit(force = false) }, enabled = !busy && key.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
            if (busy) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp)) else Text(submitLabel)
        }
    }

    if (error == KeyError.NoSharedProfiles) {
        ConfirmDialog(
            title = stringResource(R.string.key_no_shared_profiles_title),
            text = stringResource(R.string.key_no_shared_profiles, accountLabel.orEmpty()),
            confirmVerb = stringResource(R.string.key_use_anyway),
            dismissLabel = stringResource(R.string.cancel),
            onConfirm = { submit(force = true) },
            onDismiss = { error = null },
        )
    }
}

private fun KeyError.message(): Int = when (this) {
    KeyError.Format -> R.string.onboarding_key_format
    KeyError.Rejected -> R.string.onboarding_invalid_key
    KeyError.Network -> R.string.onboarding_failed
    KeyError.Storage -> R.string.onboarding_storage_failed
    KeyError.AlreadyAdded -> R.string.key_already_added
    KeyError.NoSharedProfiles -> R.string.key_no_shared_profiles_title
}
