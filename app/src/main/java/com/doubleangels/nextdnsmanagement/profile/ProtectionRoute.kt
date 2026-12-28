package com.doubleangels.nextdnsmanagement.profile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.doubleangels.nextdnsmanagement.AppGraph
import com.doubleangels.nextdnsmanagement.core.api.ListKind
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.session.ProfileSummary
import com.doubleangels.nextdnsmanagement.lists.ListsViewModel
import com.doubleangels.nextdnsmanagement.shell.LocalOpenSection
import com.doubleangels.nextdnsmanagement.shell.ProfileSection
import com.doubleangels.nextdnsmanagement.shell.ProtectionHub
import com.doubleangels.nextdnsmanagement.shell.SectionSummary

/**
 * The Protection tab. It loads each section with the same view models the sections use,
 * so a card's summary and the screen it opens show the same, already loaded, data.
 */
@Composable
fun ProtectionRoute(graph: AppGraph, account: AccountId, profile: ProfileSummary, modifier: Modifier = Modifier) {
    val security = viewModel(key = "security") { ResourceViewModel(graph) { security(it) } }
    val privacy = viewModel(key = "privacy") { ResourceViewModel(graph) { privacy(it) } }
    val parental = viewModel(key = "parental") { ResourceViewModel(graph) { parentalControl(it) } }
    val lists = viewModel { ListsViewModel(graph) }
    LifecycleStartEffect(account, profile.id) {
        security.show(profile.id)
        privacy.show(profile.id)
        parental.show(profile.id)
        lists.show(profile.id)
        onStopOrDispose { }
    }
    val securityState by security.state.collectAsStateWithLifecycle()
    val privacyState by privacy.state.collectAsStateWithLifecycle()
    val parentalState by parental.state.collectAsStateWithLifecycle()
    val listsState by lists.state.collectAsStateWithLifecycle()
    val summaries = buildMap {
        securityState.shown.valueOrNull?.let { put(ProfileSection.Security, SectionSummary(it.toggles.count { t -> t.value }, it.toggles.size)) }
        privacyState.shown.valueOrNull?.let {
            put(ProfileSection.Privacy, SectionSummary(it.toggles.count { t -> t.value }, it.toggles.size))
            put(ProfileSection.Blocklists, SectionSummary(it.blocklists.size, it.blocklists.size))
        }
        parentalState.shown.valueOrNull?.let {
            val active = it.services.count { s -> s.active } + it.categories.count { c -> c.active }
            put(ProfileSection.ParentalControl, SectionSummary(active, it.services.size + it.categories.size))
        }
        listsState[ListKind.Denylist].shown.valueOrNull?.let { put(ProfileSection.Denylist, SectionSummary(it.count { e -> e.active }, it.size)) }
        listsState[ListKind.Allowlist].shown.valueOrNull?.let { put(ProfileSection.Allowlist, SectionSummary(it.count { e -> e.active }, it.size)) }
    }
    ProtectionHub(onOpen = LocalOpenSection.current, modifier = modifier, summaries = summaries)
}
