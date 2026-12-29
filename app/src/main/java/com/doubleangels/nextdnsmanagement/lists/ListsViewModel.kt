package com.doubleangels.nextdnsmanagement.lists

import com.doubleangels.nextdnsmanagement.core.lists.ListText
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.doubleangels.nextdnsmanagement.AppGraph
import com.doubleangels.nextdnsmanagement.core.api.ListEntry
import com.doubleangels.nextdnsmanagement.core.api.ListKind
import com.doubleangels.nextdnsmanagement.core.api.NextDnsApi
import com.doubleangels.nextdnsmanagement.core.edit.EditState
import com.doubleangels.nextdnsmanagement.core.edit.EditableResource
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.session.SessionState
import com.doubleangels.nextdnsmanagement.core.validation.DomainName
import com.doubleangels.nextdnsmanagement.core.validation.Validation
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What happened to a domain typed into the add field. */
sealed interface AddOutcome {
    data object Added : AddOutcome
    data class Invalid(val error: ValidationError) : AddOutcome
    data object AlreadyListed : AddOutcome
    /** The domain is on the opposite list. [move] takes it off there and adds it here. */
    data class InOtherList(val other: ListKind) : AddOutcome
    /** No list is loaded yet, or the user cannot edit. */
    data object Unavailable : AddOutcome
}

/** A removal the snackbar can undo. [id] makes two equal removals distinct. */
data class Removal(val id: Long, val kind: ListKind, val entry: ListEntry)

/** What a paste of several domains, or an import, added. [id] makes two equal results distinct. */
data class BulkResult(val id: Long, val kind: ListKind, val added: Int, val alreadyListed: Int, val rejected: Int)

data class ListsUiState(
    val lists: Map<ListKind, EditState<List<ListEntry>>> = ListKind.entries.associateWith { EditState() },
    val removal: Removal? = null,
    val bulk: BulkResult? = null,
) {
    operator fun get(kind: ListKind): EditState<List<ListEntry>> = lists.getValue(kind)
}

/**
 * The denylist and allowlist of the selected profile. Each list sends its
 * edits one at a time and shows them at once (section 6.3). Like the other
 * screens, it starts from nothing on another profile or account and drops
 * everything when the session leaves `Active`.
 */
class ListsViewModel(private val graph: AppGraph) : ViewModel() {

    private data class Key(val account: AccountId, val profile: ProfileId)

    private val mutableState = MutableStateFlow(ListsUiState())
    val state: StateFlow<ListsUiState> = mutableState.asStateFlow()

    private var key: Key? = null
    private var api: NextDnsApi? = null
    private var resources: Map<ListKind, EditableResource<List<ListEntry>>> = emptyMap()
    private val jobs = mutableListOf<Job>()
    private var removalIds = 0L
    private var bulkIds = 0L

    init {
        viewModelScope.launch {
            graph.session.state.collect { if (it !is SessionState.Active) clear() }
        }
    }

    /**
     * Shows [profile]. Called each time the screen starts. The lists are fetched
     * again every time, because the Logs screen and the web dashboard change them too.
     */
    fun show(profile: ProfileId) {
        val context = graph.session.current ?: return
        val next = Key(context.account, profile)
        if (next != key) {
            clear()
            key = next
            val api = NextDnsApi(graph.api, context.apiKey) { graph.session.reportKeyRejected(context.account) }.also { this.api = it }
            resources = ListKind.entries.associateWith { kind ->
                EditableResource(context.scope) { api.list(profile, kind) }.also { resource ->
                    jobs += context.scope.launch {
                        resource.state.collect { s -> mutableState.update { it.copy(lists = it.lists + (kind to s)) } }
                    }
                }
            }
        }
        resources.values.forEach { it.refresh() }
    }

    fun refresh(kind: ListKind) = resources[kind]?.refresh()

    fun add(kind: ListKind, text: String, moving: Boolean = false): AddOutcome {
        val profile = key?.profile ?: return AddOutcome.Unavailable
        val api = api ?: return AddOutcome.Unavailable
        val resource = resources[kind] ?: return AddOutcome.Unavailable
        val domain = when (val parsed = DomainName.parse(text)) {
            is Validation.Invalid -> return AddOutcome.Invalid(parsed.error)
            is Validation.Valid -> parsed.value
        }
        val shown = resource.state.value.shown.valueOrNull ?: return AddOutcome.Unavailable
        if (shown.any { it.domain == domain.ascii }) return AddOutcome.AlreadyListed
        // On both lists, the allowlist wins and the denylist entry does nothing. Say so first.
        val other = if (kind == ListKind.Denylist) ListKind.Allowlist else ListKind.Denylist
        val there = resources[other]?.state?.value?.shown?.valueOrNull?.firstOrNull { it.domain == domain.ascii }
        if (there != null) {
            if (!moving) return AddOutcome.InOtherList(other)
            resources[other]?.edit({ list -> list.filterNot { it.domain == there.domain } }) {
                api.removeEntry(profile, other, there.domain)
            }
        }
        val entry = ListEntry(domain.ascii, active = true)
        // New entries go first, as the dashboard shows them.
        resource.edit({ list -> listOf(entry) + list.filterNot { it.domain == entry.domain } }) {
            api.addEntry(profile, kind, domain, entry.active)
        } ?: return AddOutcome.Unavailable
        return AddOutcome.Added
    }

    /**
     * Adds every domain in [text], from a paste or an imported file, in one request.
     * Domains already listed stay as they are. Null when nothing is loaded or nothing was found.
     */
    fun addAll(kind: ListKind, text: String): BulkResult? {
        val profile = key?.profile ?: return null
        val api = api ?: return null
        val resource = resources[kind] ?: return null
        val shown = resource.state.value.shown.valueOrNull ?: return null
        val parsed = ListText.parse(text)
        if (parsed.domains.isEmpty() && parsed.rejected.isEmpty()) return null
        val existing = shown.map { it.domain }.toSet()
        val fresh = parsed.entries.filterNot { it.domain in existing }
        val result = BulkResult(++bulkIds, kind, fresh.size, parsed.domains.size - fresh.size, parsed.rejected.size)
        if (fresh.isNotEmpty()) {
            val merged = fresh + shown
            resource.edit({ list -> fresh + list.filterNot { e -> fresh.any { it.domain == e.domain } } }) {
                api.replaceList(profile, kind, merged)
            } ?: return null
        }
        mutableState.update { it.copy(bulk = result) }
        return result
    }

    fun bulkShown(id: Long) = mutableState.update { if (it.bulk?.id == id) it.copy(bulk = null) else it }

    /** The list as text, one domain per line, for export. */
    fun exportText(kind: ListKind): String? = resources[kind]?.state?.value?.shown?.valueOrNull?.let(ListText::export)

    fun setActive(kind: ListKind, domain: String, active: Boolean) {
        val profile = key?.profile ?: return
        val api = api ?: return
        resources[kind]?.edit({ list -> list.map { if (it.domain == domain) it.copy(active = active) else it } }) {
            api.setEntryActive(profile, kind, domain, active)
        }
    }

    fun remove(kind: ListKind, entry: ListEntry) {
        val profile = key?.profile ?: return
        val api = api ?: return
        val index = resources[kind]?.state?.value?.shown?.valueOrNull?.indexOfFirst { it.domain == entry.domain } ?: return
        if (index < 0) return
        resources[kind]?.edit({ list -> list.filterNot { it.domain == entry.domain } }) {
            api.removeEntry(profile, kind, entry.domain)
        } ?: return
        mutableState.update { it.copy(removal = Removal(++removalIds, kind, entry)) }
    }

    /** Puts a removed entry back, active or not as it was. */
    fun undo(removal: Removal) {
        val profile = key?.profile ?: return
        val api = api ?: return
        resources[removal.kind]?.edit({ list -> listOf(removal.entry) + list.filterNot { it.domain == removal.entry.domain } }) {
            api.restoreEntry(profile, removal.kind, removal.entry)
        }
        removalShown(removal.id)
    }

    fun removalShown(id: Long) {
        mutableState.update { if (it.removal?.id == id) it.copy(removal = null) else it }
    }

    fun failureShown(kind: ListKind, id: Long) = resources[kind]?.failureShown(id)

    private fun clear() {
        jobs.forEach { it.cancel() }
        jobs.clear()
        resources.values.forEach { it.close() }
        resources = emptyMap()
        key = null
        api = null
        mutableState.value = ListsUiState()
    }

    override fun onCleared() = clear()
}
