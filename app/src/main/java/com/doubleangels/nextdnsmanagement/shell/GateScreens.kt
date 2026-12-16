package com.doubleangels.nextdnsmanagement.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.core.vault.VaultFailure
import com.doubleangels.nextdnsmanagement.design.components.ConfirmDialog
import com.doubleangels.nextdnsmanagement.design.components.MessageState
import kotlinx.coroutines.launch

/** A centred, scrollable column for the full-screen states before the main shell. */
@Composable
private fun GateLayout(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(modifier.fillMaxSize()) {
        Box(
            Modifier
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier.widthIn(max = 480.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) { content() }
        }
    }
}

/** Confirms "sign out and wipe" before calling [onWipe]. */
@Composable
private fun WipeButton(onWipe: () -> Unit, primary: Boolean) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    if (primary) {
        Button(onClick = { confirm = true }) { Text(stringResource(R.string.sign_out_wipe)) }
    } else {
        TextButton(onClick = { confirm = true }) { Text(stringResource(R.string.sign_out_wipe)) }
    }
    if (confirm) {
        ConfirmDialog(
            title = stringResource(R.string.sign_out_wipe),
            text = stringResource(R.string.sign_out_wipe_confirm),
            confirmVerb = stringResource(R.string.sign_out_wipe),
            dismissLabel = stringResource(R.string.cancel),
            onConfirm = { confirm = false; onWipe() },
            onDismiss = { confirm = false },
        )
    }
}

@Composable
fun LockScreen(canUnlock: Boolean, onUnlock: () -> Unit, onWipe: () -> Unit) {
    GateLayout {
        Icon(Icons.Outlined.Lock, contentDescription = null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
        Text(
            stringResource(R.string.lock_locked),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        if (canUnlock) {
            Text(stringResource(R.string.unlock_description), textAlign = TextAlign.Center)
            Button(onClick = onUnlock) { Text(stringResource(R.string.unlock_title)) }
        } else {
            // C3: without a screen lock the prompt can never succeed. Recovery is a wipe, never a bypass.
            Text(stringResource(R.string.lock_no_screen_lock), textAlign = TextAlign.Center)
            WipeButton(onWipe, primary = true)
        }
    }
}

@Composable
fun StorageScreen(failure: VaultFailure, onWipe: () -> Unit) {
    val reason = when (failure) {
        VaultFailure.Corrupt, VaultFailure.NotFound -> R.string.storage_corrupt
        VaultFailure.KeyInvalidated -> R.string.storage_key_invalidated
        VaultFailure.DeviceLocked -> R.string.storage_device_locked
        VaultFailure.Unavailable -> R.string.storage_unavailable
    }
    GateLayout {
        MessageState(
            icon = Icons.Outlined.ErrorOutline,
            title = stringResource(reason),
            body = stringResource(R.string.storage_recover),
        )
        WipeButton(onWipe, primary = true)
    }
}

@Composable
fun KeyRejectedScreen(accountLabel: String, onWipe: () -> Unit) {
    GateLayout {
        MessageState(
            icon = Icons.Outlined.Key,
            title = stringResource(R.string.key_rejected, accountLabel),
            body = stringResource(R.string.storage_recover),
        )
        WipeButton(onWipe, primary = true)
    }
}

/**
 * A minimal sign-in until M10 builds onboarding. The key is held in plain `remember`,
 * not `rememberSaveable`, so it never lands in the saved instance state on disk.
 */
@Composable
fun OnboardingScreen(onSubmit: suspend (String) -> OnboardingError?, onOpenUrl: (String) -> Unit) {
    var key by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<OnboardingError?>(null) }
    val scope = rememberCoroutineScope()
    val submit: () -> Unit = {
        if (!busy) {
            busy = true
            scope.launch {
                error = onSubmit(key)
                busy = false
            }
        }
    }
    GateLayout {
        Icon(Icons.Outlined.Key, contentDescription = null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
        Text(
            stringResource(R.string.onboarding_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(stringResource(R.string.onboarding_body), textAlign = TextAlign.Center)
        OutlinedTextField(
            value = key,
            onValueChange = { key = it; error = null },
            label = { Text(stringResource(R.string.onboarding_key_label)) },
            singleLine = true,
            enabled = !busy,
            isError = error != null,
            supportingText = { Text(stringResource(error?.message() ?: R.string.onboarding_key_storage)) },
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            trailingIcon = {
                IconButton(onClick = { visible = !visible }) {
                    Icon(
                        if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = stringResource(if (visible) R.string.onboarding_hide_key else R.string.onboarding_show_key),
                    )
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Button(onClick = submit, enabled = !busy && key.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.onboarding_continue))
        }
        OutlinedButton(onClick = { onOpenUrl(ACCOUNT_URL) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.onboarding_find_key))
        }
        Text(
            stringResource(R.string.disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

private fun OnboardingError.message(): Int = when (this) {
    OnboardingError.Format -> R.string.onboarding_key_format
    OnboardingError.Rejected -> R.string.onboarding_invalid_key
    OnboardingError.Network -> R.string.onboarding_failed
    OnboardingError.Storage -> R.string.onboarding_storage_failed
}

const val ACCOUNT_URL: String = "https://my.nextdns.io/account"
