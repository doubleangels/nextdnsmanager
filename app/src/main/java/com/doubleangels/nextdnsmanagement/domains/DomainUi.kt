package com.doubleangels.nextdnsmanagement.domains

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.core.api.ListKind
import com.doubleangels.nextdnsmanagement.design.AppTheme
import com.doubleangels.nextdnsmanagement.design.components.MonoText
import com.doubleangels.nextdnsmanagement.design.components.errorMessage
import com.doubleangels.nextdnsmanagement.design.favicon.DomainIcon
import com.doubleangels.nextdnsmanagement.shell.LocalCanEdit
import kotlinx.coroutines.launch

/** Quick actions on one domain. Defaults do nothing, so previews implement none. */
interface DomainActions {
    fun addTo(kind: ListKind, domain: String) {}
    fun allowFor(domain: String) {}
    fun toggleWatch(domain: String) {}
    fun isWatched(domain: String): Boolean = false
}

/**
 * Block and Allow for editors, then "Allow for 15 minutes", Watch and Copy. Viewers get
 * Watch and Copy only, since those stay on this device.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DomainActionButtons(domain: String, actions: DomainActions, modifier: Modifier = Modifier) {
    val canEdit = LocalCanEdit.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var watched by remember(domain) { mutableStateOf(actions.isWatched(domain)) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (canEdit) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { actions.addTo(ListKind.Allowlist, domain) }) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = AppTheme.status.allowed.color, modifier = Modifier.size(ButtonDefaults.IconSize))
                    Text(stringResource(R.string.logs_add_allowlist), Modifier.padding(start = ButtonDefaults.IconSpacing))
                }
                FilledTonalButton(
                    onClick = { actions.addTo(ListKind.Denylist, domain) },
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = AppTheme.status.blocked.container, contentColor = AppTheme.status.blocked.onContainer),
                ) {
                    Icon(Icons.Outlined.Block, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                    Text(stringResource(R.string.logs_add_denylist), Modifier.padding(start = ButtonDefaults.IconSpacing))
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (canEdit) {
                AssistChip(
                    onClick = { actions.allowFor(domain) },
                    label = { Text(stringResource(R.string.domain_allow_for, DomainOps.TEMPORARY.toMinutes())) },
                    leadingIcon = { Icon(Icons.Outlined.Timer, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) },
                )
            }
            FilterChip(
                selected = watched,
                onClick = { actions.toggleWatch(domain); watched = !watched },
                label = { Text(stringResource(R.string.domain_watch)) },
                leadingIcon = { Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) },
            )
            AssistChip(
                onClick = { scope.launch { clipboard.setClipEntry(ClipEntry(android.content.ClipData.newPlainText(domain, domain))) } },
                label = { Text(stringResource(R.string.domain_copy)) },
                leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) },
            )
        }
    }
}

/** A sheet with the domain and its actions, opened from a row of the Overview. */
@Composable
fun DomainSheet(domain: String, actions: DomainActions, onDismiss: () -> Unit, subtitle: String? = null) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DomainIcon(domain, size = 32.dp)
                Column(Modifier.semantics(mergeDescendants = true) { heading() }) {
                    MonoText(domain)
                    if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            DomainActionButtons(domain, actions)
        }
    }
}

@Composable
fun domainOutcomeText(outcome: DomainOutcome): String = when (outcome) {
    is DomainOutcome.Added -> stringResource(if (outcome.kind == ListKind.Allowlist) R.string.logs_added_allowlist else R.string.logs_added_denylist, outcome.domain)
    is DomainOutcome.AlreadyListed -> stringResource(if (outcome.kind == ListKind.Allowlist) R.string.logs_already_allowlist else R.string.logs_already_denylist, outcome.domain)
    is DomainOutcome.AllowedFor -> stringResource(R.string.domain_allowed_for, outcome.domain, minutesText(outcome.minutes))
    is DomainOutcome.Watching -> stringResource(if (outcome.on) R.string.domain_watching else R.string.domain_unwatched, outcome.domain)
    is DomainOutcome.Failed -> errorMessage(outcome.error)
}

/** "15 minutes" in the user's language. */
private fun minutesText(minutes: Long): String =
    android.icu.text.MeasureFormat.getInstance(java.util.Locale.getDefault(), android.icu.text.MeasureFormat.FormatWidth.WIDE)
        .format(android.icu.util.Measure(minutes, android.icu.util.MeasureUnit.MINUTE))
