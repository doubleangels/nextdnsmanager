package com.doubleangels.nextdnsmanagement.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.doubleangels.nextdnsmanagement.AppGraph
import com.doubleangels.nextdnsmanagement.core.analytics.Section
import com.doubleangels.nextdnsmanagement.core.api.NextDnsApi
import com.doubleangels.nextdnsmanagement.core.edit.EditState
import com.doubleangels.nextdnsmanagement.core.edit.EditableResource
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.net.ApiResult
import com.doubleangels.nextdnsmanagement.core.session.SessionState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * One part of the selected profile (security, privacy, parental control),
 * edited through an [EditableResource]. It is fetched again each time the
 * screen starts, starts from nothing on another profile or account, and
 * drops everything when the session leaves `Active` (section 7.4).
 */
class ResourceViewModel<T>(
    private val graph: AppGraph,
    private val fetch: suspend NextDnsApi.(ProfileId) -> ApiResult<T>,
) : ViewModel() {

    private data class Key(val account: AccountId, val profile: ProfileId)

    private val mutableState = MutableStateFlow(EditState<T>())
    val state: StateFlow<EditState<T>> = mutableState.asStateFlow()

    private var key: Key? = null
    private var api: NextDnsApi? = null
    private var resource: EditableResource<T>? = null
    private var job: Job? = null

    init {
        viewModelScope.launch {
            graph.session.state.collect { if (it !is SessionState.Active) clear() }
        }
        // Back online: retry what failed, instead of leaving an offline error up (D10).
        viewModelScope.launch {
            var wasOnline = true
            graph.connectivity.online.collect { online ->
                if (online && !wasOnline && mutableState.value.base is Section.Failed) refresh()
                wasOnline = online
            }
        }
    }

    fun show(profile: ProfileId) {
        val context = graph.session.current ?: return
        val next = Key(context.account, profile)
        if (next != key) {
            clear()
            key = next
            val api = NextDnsApi(graph.api, context.apiKey) { graph.session.reportKeyRejected(context.account) }.also { this.api = it }
            val resource = EditableResource(context.scope) { api.fetch(profile) }.also { this.resource = it }
            job = context.scope.launch { resource.state.collect { mutableState.value = it } }
        }
        resource?.refresh()
    }

    fun refresh() = resource?.refresh()

    /** Shows [apply] at once and sends [send]. Does nothing before the first value. */
    fun edit(apply: (T) -> T, send: suspend NextDnsApi.(ProfileId) -> ApiResult<*>) {
        val profile = key?.profile ?: return
        val api = api ?: return
        resource?.edit(apply) { api.send(profile) }
    }

    fun failureShown(id: Long) = resource?.failureShown(id)

    private fun clear() {
        job?.cancel()
        job = null
        resource?.close()
        resource = null
        key = null
        api = null
        mutableState.value = EditState()
    }

    override fun onCleared() = clear()
}
