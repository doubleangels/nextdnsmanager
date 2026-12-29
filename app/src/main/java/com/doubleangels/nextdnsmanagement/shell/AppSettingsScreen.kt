package com.doubleangels.nextdnsmanagement.shell

import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.runtime.remember
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.Swipe
import androidx.compose.material.icons.outlined.Home
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.filled.Check
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.AnimatedVisibility
import com.doubleangels.nextdnsmanagement.core.alerts.SummaryFrequency
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.outlined.Fingerprint
import com.doubleangels.nextdnsmanagement.design.components.ListGroup
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Icon
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.annotation.StringRes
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.doubleangels.nextdnsmanagement.BuildConfig
import androidx.compose.foundation.layout.Arrangement
import com.doubleangels.nextdnsmanagement.R
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import com.doubleangels.nextdnsmanagement.design.ThemeMode
import com.doubleangels.nextdnsmanagement.design.ThemeSeed
import com.doubleangels.nextdnsmanagement.design.ThemeSettings
import com.doubleangels.nextdnsmanagement.core.session.LockTimeout
import com.doubleangels.nextdnsmanagement.design.components.ConfirmDialog
import com.doubleangels.nextdnsmanagement.design.components.SwitchRow
import com.doubleangels.nextdnsmanagement.platform.locale.AppLocales

private enum class SettingsDialog { Timeout, Language, Wipe, WhatsNew, Summary }

@Composable
fun AppSettingsScreen(
    state: AppSettingsState,
    actions: ShellActions,
    onManageAccounts: () -> Unit,
    modifier: Modifier = Modifier,
    profileName: String? = null,
    onOpenSection: (ProfileSection) -> Unit = {},
    onLicenses: () -> Unit = {},
) {
    var dialog by rememberSaveable { mutableStateOf<SettingsDialog?>(null) }
    Box(modifier.verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 840.dp).fillMaxWidth().padding(bottom = 24.dp)) {
            // The selected profile's own settings first, then the app's.
            if (profileName != null) {
                SectionHeader(stringResource(R.string.settings_profile_named, profileName))
                ListGroup {
                    SectionCard(ProfileSection.Setup, null, onOpenSection)
                    SectionCard(ProfileSection.Settings, null, onOpenSection)
                }
            }

            SectionHeader(stringResource(R.string.appearance))
            AppearanceGroup(state.theme, actions::setAppearance)

            SectionHeader(stringResource(R.string.behavior))
            BehaviorGroup(state.behavior, actions::setBehavior)

            SectionHeader(stringResource(R.string.settings_security_privacy))
            ListGroup {
                SwitchRow(
                    title = stringResource(R.string.app_lock),
                    checked = state.appLock,
                    onCheckedChange = actions::setAppLock,
                    summary = stringResource(if (state.canUseLock || state.appLock) R.string.app_lock_instructions else R.string.lock_needs_screen_lock),
                    enabled = state.canUseLock || state.appLock,
                    icon = Icons.Outlined.Fingerprint,
                )
                ListItem(
                    leadingContent = { RowIcon(Icons.Outlined.Timer) },
                    supportingContent = { Text(stringResource(state.timeout.label())) },
                    modifier = Modifier.clickable(enabled = state.appLock) { dialog = SettingsDialog.Timeout },
                ) { Text(stringResource(R.string.lock_timeout)) }
                ListItem(
                    leadingContent = { RowIcon(Icons.Outlined.Lock) },
                    modifier = Modifier.clickable(enabled = state.appLock, onClick = actions::lockNow),
                ) { Text(stringResource(R.string.lock_now)) }
                SwitchRow(
                    title = stringResource(R.string.widget_show_names),
                    checked = state.widgetShowsNames,
                    onCheckedChange = actions::setWidgetShowsNames,
                    summary = stringResource(R.string.widget_show_names_summary),
                    enabled = state.appLock,
                    icon = Icons.Outlined.Widgets,
                )
            }

            SectionHeader(stringResource(R.string.language))
            ListGroup {
                ListItem(
                    leadingContent = { RowIcon(Icons.Outlined.Translate) },
                    supportingContent = { Text(state.language?.let(AppLocales::displayName) ?: stringResource(R.string.language_system)) },
                    modifier = Modifier.clickable { dialog = SettingsDialog.Language },
                ) { Text(stringResource(R.string.language)) }
            }

            SectionHeader(stringResource(R.string.accounts))
            ListGroup {
                ListItem(
                    leadingContent = { RowIcon(Icons.Outlined.ManageAccounts) },
                    modifier = Modifier.clickable(onClick = onManageAccounts),
                ) { Text(stringResource(R.string.accounts_manage)) }
                ListItem(
                    leadingContent = { RowIcon(Icons.AutoMirrored.Outlined.Logout, MaterialTheme.colorScheme.error) },
                    supportingContent = { Text(stringResource(R.string.sign_out_wipe_confirm)) },
                    modifier = Modifier.clickable { dialog = SettingsDialog.Wipe },
                ) { Text(stringResource(R.string.sign_out_wipe), color = MaterialTheme.colorScheme.error) }
            }

            SectionHeader(stringResource(R.string.notifications))
            ListGroup {
                ListItem(
                    leadingContent = { RowIcon(if (state.notifications) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff) },
                    supportingContent = { Text(stringResource(if (state.notifications) R.string.notifications_on else R.string.notifications_off)) },
                    modifier = if (state.notifications) Modifier else Modifier.clickable(onClick = actions::requestNotifications),
                ) { Text(stringResource(R.string.notifications)) }
            }

            SectionHeader(stringResource(R.string.alerts))
            AlertsGroup(state, actions, onSummary = { dialog = SettingsDialog.Summary })

            SectionHeader(stringResource(R.string.diagnostics))
            ListGroup {
                if (state.crashReportsAvailable) {
                    SwitchRow(
                        title = stringResource(R.string.crash_reports),
                        checked = state.crashReports,
                        onCheckedChange = actions::setCrashReports,
                        summary = stringResource(R.string.crash_reports_summary),
                        icon = Icons.Outlined.BugReport,
                    )
                }
                ListItem(
                    leadingContent = { RowIcon(Icons.Outlined.Share) },
                    supportingContent = { Text(stringResource(R.string.diagnostics_share_summary)) },
                    modifier = Modifier.clickable(onClick = actions::shareDiagnostics),
                ) { Text(stringResource(R.string.diagnostics_share)) }
            }

            SectionHeader(stringResource(R.string.settings_about))
            ListGroup {
                ListItem(
                    leadingContent = { RowIcon(Icons.Outlined.Info) },
                    supportingContent = { Text(BuildConfig.VERSION_NAME) },
                ) { Text(stringResource(R.string.version)) }
                ListItem(
                    leadingContent = { RowIcon(Icons.Outlined.NewReleases) },
                    modifier = Modifier.clickable { dialog = SettingsDialog.WhatsNew },
                ) { Text(stringResource(R.string.whats_new)) }
                LinkRow(R.string.logs_privacy_policy, R.string.privacy_policy_url, Icons.Outlined.Policy)
                LinkRow(R.string.about_source_code, R.string.github_url, Icons.Outlined.Code)
                LinkRow(R.string.about_report_issue, R.string.github_issues_url, Icons.Outlined.BugReport)
                LinkRow(R.string.about_report_translation, R.string.tally_incorrect_translation_url, Icons.Outlined.Translate)
                LinkRow(R.string.about_donate, R.string.donation_url, Icons.Outlined.FavoriteBorder)
                ListItem(
                    leadingContent = { RowIcon(Icons.Outlined.Gavel) },
                    modifier = Modifier.clickable(onClick = onLicenses),
                ) { Text(stringResource(R.string.licenses)) }
            }
            Text(
                stringResource(R.string.disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 32.dp, vertical = 16.dp),
            )
        }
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
        SettingsDialog.Summary -> ChoiceDialog(
            title = stringResource(R.string.alerts_summary),
            options = SummaryFrequency.entries,
            selected = state.alerts.summary,
            label = { stringResource(it.label()) },
            onSelect = { actions.setSummary(it); dialog = null },
            onDismiss = { dialog = null },
        )
        null -> Unit
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmallEmphasized,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(start = 32.dp, end = 32.dp, top = 28.dp, bottom = 8.dp)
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

/** Opens a fixed https link of the project in the browser. */
@Composable
private fun LinkRow(@StringRes label: Int, @StringRes url: Int, icon: ImageVector) {
    val uri = LocalUriHandler.current
    val target = stringResource(url)
    ListItem(
        leadingContent = { RowIcon(icon) },
        trailingContent = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp)) },
        modifier = Modifier.clickable(role = Role.Button) { uri.openUri(target) },
    ) { Text(stringResource(label)) }
}

@Composable
private fun RowIcon(icon: ImageVector, tint: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Icon(icon, contentDescription = null, tint = tint)
}

@StringRes
private fun SummaryFrequency.label(): Int = when (this) {
    SummaryFrequency.Off -> R.string.alerts_summary_off
    SummaryFrequency.Daily -> R.string.alerts_summary_daily
    SummaryFrequency.Weekly -> R.string.alerts_summary_weekly
}

/** Light or dark, wallpaper colours or the app's own, and black for OLED screens. */
@Composable
private fun AppearanceGroup(theme: ThemeSettings, onChange: (ThemeSettings) -> Unit) {
    ListGroup {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.theme), style = MaterialTheme.typography.bodyLarge)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                val modes = ThemeMode.entries
                modes.forEachIndexed { i, mode ->
                    SegmentedButton(
                        selected = theme.mode == mode,
                        onClick = { onChange(theme.copy(mode = mode)) },
                        shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                    ) {
                        Text(
                            stringResource(
                                when (mode) {
                                    ThemeMode.System -> R.string.theme_system
                                    ThemeMode.Light -> R.string.theme_light
                                    ThemeMode.Dark -> R.string.theme_dark
                                },
                            ),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        SwitchRow(
            title = stringResource(R.string.dynamic_color),
            checked = theme.dynamicColor,
            onCheckedChange = { onChange(theme.copy(dynamicColor = it)) },
            summary = stringResource(R.string.dynamic_color_summary),
            icon = Icons.Outlined.Palette,
        )
        // Fixed palettes, for when the wallpaper's colours are not wanted.
        AnimatedVisibility(visible = !theme.dynamicColor) { SeedPicker(theme.seed) { onChange(theme.copy(seed = it)) } }
        SwitchRow(
            title = stringResource(R.string.pure_black),
            checked = theme.pureBlack,
            onCheckedChange = { onChange(theme.copy(pureBlack = it)) },
            summary = stringResource(R.string.pure_black_summary),
            enabled = theme.mode != ThemeMode.Light,
            icon = Icons.Outlined.Contrast,
        )
    }
}

/** The tab the app opens on, and swipe-to-triage in Logs. */
@Composable
private fun BehaviorGroup(behavior: BehaviorSettings, onChange: (BehaviorSettings) -> Unit) {
    ListGroup {
        var open by remember { mutableStateOf(false) }
        ListItem(
            headlineContent = { Text(stringResource(R.string.launch_tab)) },
            supportingContent = { Text(stringResource(behavior.launchTab.label)) },
            leadingContent = { RowIcon(Icons.Outlined.Home) },
            trailingContent = {
                Box {
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                        TopLevel.entries.forEach { tab ->
                            DropdownMenuItem(
                                text = { Text(stringResource(tab.label)) },
                                leadingIcon = { Icon(tab.icon, contentDescription = null) },
                                trailingIcon = { if (tab == behavior.launchTab) Icon(Icons.Filled.Check, contentDescription = null) },
                                onClick = { open = false; onChange(behavior.copy(launchTab = tab)) },
                            )
                        }
                    }
                }
            },
            modifier = Modifier.clickable { open = true },
        )
        SwitchRow(
            title = stringResource(R.string.swipe_triage),
            checked = behavior.swipeTriage,
            onCheckedChange = { onChange(behavior.copy(swipeTriage = it)) },
            summary = stringResource(R.string.swipe_triage_summary),
            icon = Icons.Outlined.Swipe,
        )
    }
}

/** Three swatches, each a filled circle with its name under it, and a check on the one in use. */
@Composable
private fun SeedPicker(selected: ThemeSeed, onSelect: (ThemeSeed) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(stringResource(R.string.seed_title), style = MaterialTheme.typography.bodyLarge)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).selectableGroup(),
        ) {
            ThemeSeed.entries.forEach { seed ->
                val on = seed == selected
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(MaterialTheme.shapes.medium)
                        .selectable(selected = on, role = Role.RadioButton) { onSelect(seed) }
                        .padding(vertical = 8.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(seed.seed)
                            .then(if (on) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier),
                    ) {
                        if (on) Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White)
                    }
                    Text(
                        stringResource(seed.label),
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AlertsGroup(state: AppSettingsState, actions: ShellActions, onSummary: () -> Unit) {
    ListGroup {
        ListItem(
            leadingContent = { RowIcon(Icons.Outlined.Insights) },
            supportingContent = { Text(stringResource(state.alerts.summary.label())) },
            modifier = Modifier.clickable(onClick = onSummary),
        ) { Text(stringResource(R.string.alerts_summary)) }
        SwitchRow(
            title = stringResource(R.string.alerts_private_dns),
            checked = state.alerts.privateDns,
            onCheckedChange = actions::setPrivateDnsAlert,
            summary = stringResource(R.string.alerts_private_dns_summary),
            icon = Icons.Outlined.Dns,
        )
        if (state.alerts.watched.isEmpty()) {
            ListItem(
                leadingContent = { RowIcon(Icons.Outlined.Visibility) },
                supportingContent = { Text(stringResource(R.string.alerts_watched_empty)) },
            ) { Text(stringResource(R.string.alerts_watched)) }
        } else {
            state.alerts.watched.forEach { domain ->
                ListItem(
                    leadingContent = { RowIcon(Icons.Outlined.Visibility) },
                    supportingContent = { Text(stringResource(R.string.alerts_watched)) },
                    trailingContent = {
                        IconButton(onClick = { actions.unwatch(domain) }) {
                            Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.alerts_unwatch, domain))
                        }
                    },
                ) { Text(domain) }
            }
        }
        if (state.appLock) {
            ListItem(
                leadingContent = { RowIcon(Icons.Outlined.Info) },
            ) { Text(stringResource(R.string.alerts_need_unlock), style = MaterialTheme.typography.bodyMedium) }
        }
    }
}
