package com.doubleangels.nextdnsmanagement.share

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import com.doubleangels.nextdnsmanagement.AppGraph
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.core.api.ListKind
import com.doubleangels.nextdnsmanagement.core.api.NextDnsApi
import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.core.net.ApiResult
import com.doubleangels.nextdnsmanagement.core.session.ProfileSummary
import com.doubleangels.nextdnsmanagement.core.validation.DomainName
import com.doubleangels.nextdnsmanagement.design.components.errorMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Where a shared domain stands (D8). */
sealed interface ShareState {
    data object Choosing : ShareState
    data object Sending : ShareState
    data class Added(val domain: DomainName, val kind: ListKind, val profile: String) : ShareState
    data class Failed(val error: AppError) : ShareState
}

/** Adds a shared domain to a list of the selected profile, in the account's scope. */
class ShareViewModel(private val graph: AppGraph) : ViewModel() {
    private val mutable = MutableStateFlow<ShareState>(ShareState.Choosing)
    val state: StateFlow<ShareState> = mutable.asStateFlow()

    fun add(profile: ProfileSummary, domain: DomainName, kind: ListKind) {
        val context = graph.session.current ?: return
        if (mutable.value == ShareState.Sending) return
        mutable.value = ShareState.Sending
        val api = NextDnsApi(graph.api, context.apiKey, onKeyRejected = { graph.session.reportKeyRejected(context.account) })
        context.scope.launch {
            mutable.value = when (val r = api.addEntry(profile.id, kind, domain)) {
                is ApiResult.Success -> ShareState.Added(domain, kind, profile.name)
                is ApiResult.Failure -> ShareState.Failed(r.error)
            }
        }
    }

    fun reset() {
        mutable.value = ShareState.Choosing
    }
}

/**
 * Asks which domain of a shared link to add, and to which list of [profile].
 * [candidates] come from `SharedText`, so they are already validated.
 */
@Composable
fun ShareDialog(
    candidates: List<DomainName>,
    profile: ProfileSummary,
    state: ShareState,
    onAdd: (DomainName, ListKind) -> Unit,
    onDismiss: () -> Unit,
) {
    var chosen by rememberSaveable { mutableIntStateOf(0) }
    when {
        candidates.isEmpty() -> Message(stringResource(R.string.share_title), stringResource(R.string.share_nothing), onDismiss)
        !profile.role.canEdit -> Message(stringResource(R.string.share_title), stringResource(R.string.share_view_only, profile.name), onDismiss)
        state is ShareState.Added -> Message(
            stringResource(R.string.share_title),
            stringResource(
                if (state.kind == ListKind.Denylist) R.string.share_added_denylist else R.string.share_added_allowlist,
                state.domain.unicode,
                state.profile,
            ),
            onDismiss,
        )
        state is ShareState.Failed -> Message(
            stringResource(R.string.share_title),
            if (state.error is AppError.Rejected && state.error.isDuplicate) {
                stringResource(R.string.share_already_listed)
            } else {
                errorMessage(state.error)
            },
            onDismiss,
        )
        else -> {
            val domain = candidates[chosen.coerceIn(candidates.indices)]
            val sending = state == ShareState.Sending
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.share_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.share_body, profile.name))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            candidates.forEachIndexed { index, candidate ->
                                FilterChip(
                                    selected = index == chosen,
                                    onClick = { chosen = index },
                                    enabled = !sending,
                                    label = { Text(candidate.unicode) },
                                )
                            }
                        }
                        if (domain.isInternationalized) Text(domain.ascii, style = MaterialTheme.typography.bodySmall)
                        Text(stringResource(R.string.share_subdomains), style = MaterialTheme.typography.bodySmall)
                        if (sending) CircularProgressIndicator()
                    }
                },
                confirmButton = {
                    TextButton(onClick = { onAdd(domain, ListKind.Denylist) }, enabled = !sending) { Text(stringResource(R.string.share_block)) }
                },
                dismissButton = {
                    TextButton(onClick = { onAdd(domain, ListKind.Allowlist) }, enabled = !sending) { Text(stringResource(R.string.share_allow)) }
                },
            )
        }
    }
}

@Composable
private fun Message(title: String, body: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.done)) } },
    )
}
