package com.doubleangels.nextdnsmanagement.shell

import androidx.compose.material3.ButtonDefaults
import com.doubleangels.nextdnsmanagement.design.components.ShapedIcon
import androidx.compose.material3.MaterialShapes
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.accounts.KeyForm
import com.doubleangels.nextdnsmanagement.core.session.SessionState
import com.doubleangels.nextdnsmanagement.core.vault.VaultFailure
import com.doubleangels.nextdnsmanagement.design.components.ConfirmDialog
import com.doubleangels.nextdnsmanagement.design.components.MessageState

/** A centred, scrollable column for the full-screen states before the main shell. */
@Composable
internal fun GateLayout(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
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
internal fun WipeButton(onWipe: () -> Unit, primary: Boolean) {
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
        ShapedIcon(Icons.Outlined.Lock, MaterialShapes.Cookie12Sided, size = 112.dp)
        Text(
            stringResource(R.string.lock_locked),
            style = MaterialTheme.typography.headlineMediumEmphasized,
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

/**
 * The active account's key was refused. The key can be replaced in place, which
 * keeps the account. Other accounts stay one tap away, and are unaffected.
 */
@Composable
fun KeyRejectedScreen(state: SessionState.KeyRejected, actions: ShellActions) {
    var confirmRemove by rememberSaveable { mutableStateOf(false) }
    val label = state.account.label
    GateLayout {
        ShapedIcon(Icons.Outlined.Key, MaterialShapes.Burst, size = 112.dp, container = MaterialTheme.colorScheme.errorContainer, content = MaterialTheme.colorScheme.onErrorContainer)
        Text(
            stringResource(R.string.key_rejected, label),
            style = MaterialTheme.typography.headlineMediumEmphasized,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(stringResource(R.string.accounts_replace_key_body, label), textAlign = TextAlign.Center)
        KeyForm(
            submitLabel = stringResource(R.string.accounts_replace_key),
            onSubmit = { key, force -> actions.replaceKey(state.account.id, key, force) },
            accountLabel = label,
            modifier = Modifier.fillMaxWidth(),
        )
        state.accounts.filter { it.id != state.account.id }.forEach { other ->
            OutlinedButton(onClick = { actions.switchAccount(other.id) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.accounts_switch_to_named, other.label))
            }
        }
        TextButton(onClick = { confirmRemove = true }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text(stringResource(R.string.accounts_remove)) }
    }
    if (confirmRemove) {
        ConfirmDialog(
            title = stringResource(R.string.accounts_remove),
            text = stringResource(R.string.accounts_remove_confirm, label),
            confirmVerb = stringResource(R.string.remove),
            dismissLabel = stringResource(R.string.cancel),
            onConfirm = { confirmRemove = false; actions.removeAccount(state.account.id) },
            onDismiss = { confirmRemove = false },
        )
    }
}

const val ACCOUNT_URL: String = "https://my.nextdns.io/account"
