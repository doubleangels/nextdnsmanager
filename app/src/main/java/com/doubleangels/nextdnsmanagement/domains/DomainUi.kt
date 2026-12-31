package com.doubleangels.nextdnsmanagement.domains

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import java.time.Duration
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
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
    fun allowFor(domain: String, duration: Duration = DomainOps.TEMPORARY) {}
    fun toggleWatch(domain: String) {}
    fun isWatched(domain: String): Boolean = false
}

/**
 * Two equal buttons for editors: Block Domain (Allow Domain when it was blocked) and the
 * same for the whole root domain, then "Allow for 15 minutes", Watch and Copy. Viewers get
 * Watch and Copy only, since those stay on this device.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DomainActionButtons(domain: String, actions: DomainActions, modifier: Modifier = Modifier, root: String? = null, blocked: Boolean = false) {
    val canEdit = LocalCanEdit.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var watched by remember(domain) { mutableStateOf(actions.isWatched(domain)) }
    // A blocked query is most often a mistake to allow, anything else something to block.
    val kind = if (blocked) ListKind.Allowlist else ListKind.Denylist
    val role = if (blocked) AppTheme.status.allowed else AppTheme.status.blocked
    val icon = if (blocked) Icons.Outlined.CheckCircle else Icons.Outlined.Block
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (canEdit) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                FilledTonalButton(
                    onClick = { actions.addTo(kind, domain) },
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = role.container, contentColor = role.onContainer),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                ) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                    Text(stringResource(if (blocked) R.string.domain_allow else R.string.domain_block), Modifier.padding(start = ButtonDefaults.IconSpacing), textAlign = TextAlign.Center)
                }
                val wider = root?.takeIf { it != domain }
                if (wider != null) {
                    OutlinedButton(onClick = { actions.addTo(kind, wider) }, modifier = Modifier.weight(1f).fillMaxHeight()) {
                        Text(stringResource(if (blocked) R.string.domain_allow_root else R.string.domain_block_root, wider), textAlign = TextAlign.Center, maxLines = 2)
                    }
                } else {
                    // The other list, for a domain with no wider root.
                    val other = if (blocked) ListKind.Denylist else ListKind.Allowlist
                    OutlinedButton(onClick = { actions.addTo(other, domain) }, modifier = Modifier.weight(1f).fillMaxHeight()) {
                        Text(stringResource(if (blocked) R.string.domain_block else R.string.domain_allow), textAlign = TextAlign.Center)
                    }
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (canEdit) {
                // Allow for a while: 15 minutes at a tap, longer from the menu.
                Box {
                    var choose by remember { mutableStateOf(false) }
                    AssistChip(
                        onClick = { choose = true },
                        label = { Text(stringResource(R.string.domain_allow_for_menu)) },
                        leadingIcon = { Icon(Icons.Outlined.Timer, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) },
                        trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) },
                    )
                    DropdownMenu(expanded = choose, onDismissRequest = { choose = false }) {
                        ALLOW_DURATIONS.forEach { duration ->
                            DropdownMenuItem(
                                text = { Text(durationText(duration)) },
                                onClick = { choose = false; actions.allowFor(domain, duration) },
                            )
                        }
                    }
                }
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

/** The lengths "Allow for" offers. The background check takes the entry off afterwards. */
val ALLOW_DURATIONS: List<Duration> = listOf(Duration.ofMinutes(15), Duration.ofHours(1), Duration.ofHours(8), Duration.ofDays(1))

/** "15 minutes" or "8 hours" in the user's language. */
fun durationText(duration: Duration): String {
    val minutes = duration.toMinutes()
    val measure = if (minutes >= 60 && minutes % 60 == 0L) android.icu.util.Measure(minutes / 60, android.icu.util.MeasureUnit.HOUR)
    else android.icu.util.Measure(minutes, android.icu.util.MeasureUnit.MINUTE)
    return android.icu.text.MeasureFormat.getInstance(java.util.Locale.getDefault(), android.icu.text.MeasureFormat.FormatWidth.WIDE).format(measure)
}

/** A sheet with the domain and its actions, opened from a row of the Overview. */
@Composable
fun DomainSheet(domain: String, actions: DomainActions, onDismiss: () -> Unit, subtitle: String? = null, onDetails: (() -> Unit)? = null) {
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
            if (onDetails != null) {
                androidx.compose.material3.OutlinedButton(onClick = onDetails, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.domain_details))
                }
            }
        }
    }
}

@Composable
fun domainOutcomeText(outcome: DomainOutcome): String = when (outcome) {
    is DomainOutcome.Added -> stringResource(if (outcome.kind == ListKind.Allowlist) R.string.logs_added_allowlist else R.string.logs_added_denylist, outcome.domain)
    is DomainOutcome.AlreadyListed -> stringResource(if (outcome.kind == ListKind.Allowlist) R.string.logs_already_allowlist else R.string.logs_already_denylist, outcome.domain)
    is DomainOutcome.AllowedFor -> stringResource(R.string.domain_allowed_for, outcome.domain, durationText(Duration.ofMinutes(outcome.minutes)))
    is DomainOutcome.Watching -> stringResource(if (outcome.on) R.string.domain_watching else R.string.domain_unwatched, outcome.domain)
    is DomainOutcome.Failed -> errorMessage(outcome.error)
}

