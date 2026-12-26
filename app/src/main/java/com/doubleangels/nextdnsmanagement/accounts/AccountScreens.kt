package com.doubleangels.nextdnsmanagement.accounts

import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.FilledTonalButton
import com.doubleangels.nextdnsmanagement.design.components.ListGroup
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.session.AccountSummary
import com.doubleangels.nextdnsmanagement.core.session.SessionState
import com.doubleangels.nextdnsmanagement.design.components.AccountAvatar
import com.doubleangels.nextdnsmanagement.design.components.ConfirmDialog
import com.doubleangels.nextdnsmanagement.shell.ShellActions
import kotlinx.coroutines.launch

/** Every account with switch, rename, key replacement and removal. Damaged entries can only be removed. */
@Composable
fun ManageAccountsScreen(
    state: SessionState.Active,
    actions: ShellActions,
    onAdd: () -> Unit,
    onReplaceKey: (AccountId) -> Unit,
    modifier: Modifier = Modifier,
) {
    var renaming by rememberSaveable { mutableStateOf<String?>(null) }
    var removing by rememberSaveable { mutableStateOf<String?>(null) }
    val byId = state.accounts.associateBy { it.id.value }

    Column(modifier.verticalScroll(rememberScrollState()).padding(top = 8.dp)) {
        ListGroup {
        state.accounts.forEach { account ->
            AccountRow(
                account = account,
                active = account.id == state.account.id,
                onSwitch = { actions.switchAccount(account.id) },
                onRename = { renaming = account.id.value },
                onReplaceKey = { onReplaceKey(account.id) },
                onRemove = { removing = account.id.value },
            )
        }
        state.damaged.forEach { id ->
            ListItem(
                leadingContent = { Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                supportingContent = { Text(stringResource(R.string.accounts_damaged_body)) },
                trailingContent = {
                    TextButton(onClick = { actions.removeAccount(id) }) { Text(stringResource(R.string.remove)) }
                },
            ) { Text(stringResource(R.string.accounts_damaged)) }
        }
        }
        FilledTonalButton(onClick = onAdd, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp).sizeIn(minHeight = 48.dp)) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Text(stringResource(R.string.accounts_add), Modifier.padding(start = 8.dp))
        }
    }

    renaming?.let { id -> byId[id] }?.let { account ->
        RenameDialog(account, actions, onDismiss = { renaming = null })
    }
    removing?.let { id -> byId[id] }?.let { account ->
        ConfirmDialog(
            title = stringResource(R.string.accounts_remove),
            text = stringResource(R.string.accounts_remove_confirm, account.label),
            confirmVerb = stringResource(R.string.remove),
            dismissLabel = stringResource(R.string.cancel),
            onConfirm = { removing = null; actions.removeAccount(account.id) },
            onDismiss = { removing = null },
        )
    }
}

@Composable
private fun AccountRow(
    account: AccountSummary,
    active: Boolean,
    onSwitch: () -> Unit,
    onRename: () -> Unit,
    onReplaceKey: () -> Unit,
    onRemove: () -> Unit,
) {
    var menu by rememberSaveable { mutableStateOf(false) }
    ListItem(
        leadingContent = { AccountAvatar(account.label) },
        supportingContent = {
            val suffix = stringResource(R.string.accounts_key_suffix, account.keySuffix)
            Text(if (active) stringResource(R.string.accounts_active) + " · " + suffix else suffix)
        },
        trailingContent = {
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.accounts_more, account.label))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    if (!active) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.accounts_switch_to)) }, onClick = { menu = false; onSwitch() })
                    }
                    DropdownMenuItem(text = { Text(stringResource(R.string.accounts_rename)) }, onClick = { menu = false; onRename() })
                    DropdownMenuItem(text = { Text(stringResource(R.string.accounts_replace_key)) }, onClick = { menu = false; onReplaceKey() })
                    DropdownMenuItem(text = { Text(stringResource(R.string.accounts_remove)) }, onClick = { menu = false; onRemove() })
                }
            }
        },
        modifier = Modifier.clickableRow(onSwitch, enabled = !active),
    ) { Text(account.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

@Composable
private fun RenameDialog(account: AccountSummary, actions: ShellActions, onDismiss: () -> Unit) {
    var label by rememberSaveable(account.id.value) { mutableStateOf(account.label) }
    var invalid by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val save: () -> Unit = {
        scope.launch {
            if (actions.renameAccount(account.id, label)) onDismiss() else invalid = true
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.accounts_rename)) },
        text = {
            OutlinedTextField(
                value = label,
                onValueChange = { label = it; invalid = false },
                label = { Text(stringResource(R.string.accounts_name)) },
                singleLine = true,
                isError = invalid,
                supportingText = if (invalid) ({ Text(stringResource(R.string.accounts_name_invalid)) }) else null,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            )
        },
        confirmButton = { TextButton(onClick = save) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** "Add account" inside the shell. On success the new account is active and [onDone] returns to Overview. */
@Composable
fun AddAccountScreen(actions: ShellActions, onDone: () -> Unit, modifier: Modifier = Modifier) {
    FormLayout(modifier) {
        Text(stringResource(R.string.accounts_add_body))
        KeyForm(
            submitLabel = stringResource(R.string.accounts_add),
            onSubmit = { key, _ -> actions.addAccount(key) },
            onDone = onDone,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun ReplaceKeyScreen(account: AccountSummary, actions: ShellActions, onDone: () -> Unit, modifier: Modifier = Modifier) {
    FormLayout(modifier) {
        Text(stringResource(R.string.accounts_replace_key_body, account.label))
        KeyForm(
            submitLabel = stringResource(R.string.accounts_replace_key),
            onSubmit = { key, force -> actions.replaceKey(account.id, key, force) },
            accountLabel = account.label,
            onDone = onDone,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun FormLayout(modifier: Modifier, content: @Composable () -> Unit) {
    Box(modifier.verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) { content() }
    }
}

/**
 * The top bar's account menu, shown with two or more accounts: each account with
 * its monogram and the active one checked, then "Add account" and "Manage accounts".
 */
@Composable
fun AccountSwitcher(state: SessionState.Active, actions: ShellActions, onAdd: () -> Unit, onManage: () -> Unit) {
    if (state.accounts.size < 2) return
    var open by rememberSaveable { mutableStateOf(false) }
    Box {
        val description = stringResource(R.string.accounts_switch)
        IconButton(onClick = { open = true }, modifier = Modifier.semantics { contentDescription = description }) {
            AccountAvatar(state.account.label)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Text(
                stringResource(R.string.accounts_switch),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            state.accounts.forEach { account ->
                DropdownMenuItem(
                    leadingIcon = { AccountAvatar(account.label) },
                    text = { Text(account.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    trailingIcon = { if (account.id == state.account.id) Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.accounts_active)) },
                    onClick = { open = false; actions.switchAccount(account.id) },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(text = { Text(stringResource(R.string.accounts_add)) }, onClick = { open = false; onAdd() })
            DropdownMenuItem(text = { Text(stringResource(R.string.accounts_manage)) }, onClick = { open = false; onManage() })
        }
    }
}

private fun Modifier.clickableRow(onClick: () -> Unit, enabled: Boolean = true): Modifier =
    clickable(enabled = enabled, onClick = onClick)
