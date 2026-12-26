package com.doubleangels.nextdnsmanagement.shell

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.doubleangels.nextdnsmanagement.BuildConfig
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.core.session.LockTimeout
import com.doubleangels.nextdnsmanagement.design.components.ConfirmDialog
import com.doubleangels.nextdnsmanagement.design.components.SwitchRow
import com.doubleangels.nextdnsmanagement.platform.locale.AppLocales

private enum class SettingsDialog { Timeout, Language, Wipe, WhatsNew }

@Composable
fun AppSettingsScreen(
    state: AppSettingsState,
    actions: ShellActions,
    onManageAccounts: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var dialog by rememberSaveable { mutableStateOf<SettingsDialog?>(null) }
    Column(modifier.verticalScroll(rememberScrollState())) {
        SectionHeader(stringResource(R.string.settings_security_privacy))
        SwitchRow(
            title = stringResource(R.string.app_lock),
            checked = state.appLock,
            onCheckedChange = actions::setAppLock,
            summary = stringResource(if (state.canUseLock || state.appLock) R.string.app_lock_instructions else R.string.lock_needs_screen_lock),
            enabled = state.canUseLock || state.appLock,
        )
        ListItem(
            headlineContent = { Text(stringResource(R.string.lock_timeout)) },
            supportingContent = { Text(stringResource(state.timeout.label())) },
            modifier = Modifier.clickable(enabled = state.appLock) { dialog = SettingsDialog.Timeout },
        )
        ListItem(
            headlineContent = { Text(stringResource(R.string.lock_now)) },
            modifier = Modifier.clickable(enabled = state.appLock, onClick = actions::lockNow),
        )
        SwitchRow(
            title = stringResource(R.string.widget_show_names),
            checked = state.widgetShowsNames,
            onCheckedChange = actions::setWidgetShowsNames,
            summary = stringResource(R.string.widget_show_names_summary),
            enabled = state.appLock,
        )

        SectionHeader(stringResource(R.string.language))
        ListItem(
            headlineContent = { Text(stringResource(R.string.language)) },
            supportingContent = { Text(state.language?.let(AppLocales::displayName) ?: stringResource(R.string.language_system)) },
            modifier = Modifier.clickable { dialog = SettingsDialog.Language },
        )

        SectionHeader(stringResource(R.string.accounts))
        ListItem(
            headlineContent = { Text(stringResource(R.string.accounts_manage)) },
            modifier = Modifier.clickable(onClick = onManageAccounts),
        )
        ListItem(
            headlineContent = { Text(stringResource(R.string.sign_out_wipe)) },
            supportingContent = { Text(stringResource(R.string.sign_out_wipe_confirm)) },
            modifier = Modifier.clickable { dialog = SettingsDialog.Wipe },
        )

        SectionHeader(stringResource(R.string.diagnostics))
        if (state.crashReportsAvailable) {
            SwitchRow(
                title = stringResource(R.string.crash_reports),
                checked = state.crashReports,
                onCheckedChange = actions::setCrashReports,
                summary = stringResource(R.string.crash_reports_summary),
            )
        }
        ListItem(
            headlineContent = { Text(stringResource(R.string.diagnostics_share)) },
            supportingContent = { Text(stringResource(R.string.diagnostics_share_summary)) },
            modifier = Modifier.clickable(onClick = actions::shareDiagnostics),
        )

        SectionHeader(stringResource(R.string.settings_about))
        ListItem(
            headlineContent = { Text(stringResource(R.string.version)) },
            supportingContent = { Text(BuildConfig.VERSION_NAME) },
        )
        ListItem(
            headlineContent = { Text(stringResource(R.string.whats_new)) },
            modifier = Modifier.clickable { dialog = SettingsDialog.WhatsNew },
        )
    }

    when (dialog) {
        SettingsDialog.Timeout -> ChoiceDialog(
            title = stringResource(R.string.lock_timeout),
            options = LockTimeout.entries,
            selected = state.timeout,
            label = { stringResource(it.label()) },
            onSelect = { actions.setLockTimeout(it); dialog = null },
            onDismiss = { dialog = null },
        )
        SettingsDialog.Language -> ChoiceDialog(
            title = stringResource(R.string.language),
            options = listOf<String?>(null) + state.languages,
            selected = state.language,
            label = { tag -> tag?.let(AppLocales::displayName) ?: stringResource(R.string.language_system) },
            onSelect = { actions.setLanguage(it); dialog = null },
            onDismiss = { dialog = null },
        )
        SettingsDialog.Wipe -> ConfirmDialog(
            title = stringResource(R.string.sign_out_wipe),
            text = stringResource(R.string.sign_out_wipe_confirm),
            confirmVerb = stringResource(R.string.sign_out_wipe),
            dismissLabel = stringResource(R.string.cancel),
            onConfirm = { dialog = null; actions.signOutAndWipe() },
            onDismiss = { dialog = null },
        )
        SettingsDialog.WhatsNew -> WhatsNewDialog { dialog = null }
        null -> Unit
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp)
            .semantics { heading() },
    )
}

/** A single-choice list in a dialog. Each row is one 48 dp radio target. */
@Composable
private fun <T> ChoiceDialog(
    title: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn(Modifier.selectableGroup()) {
                items(options) { option ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(selected = option == selected, role = Role.RadioButton) { onSelect(option) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = option == selected, onClick = null)
                        Text(label(option), Modifier.padding(start = 16.dp))
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
