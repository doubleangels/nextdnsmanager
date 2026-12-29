package com.doubleangels.nextdnsmanagement.lists

import com.doubleangels.nextdnsmanagement.design.components.HighlightBox
import com.doubleangels.nextdnsmanagement.design.components.Highlight
import androidx.compose.ui.platform.LocalResources
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.doubleangels.nextdnsmanagement.AppGraph
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.core.analytics.Section
import com.doubleangels.nextdnsmanagement.core.api.BlocklistRef
import com.doubleangels.nextdnsmanagement.core.api.Privacy
import com.doubleangels.nextdnsmanagement.core.edit.EditState
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.CatalogNames
import com.doubleangels.nextdnsmanagement.core.session.ProfileSummary
import com.doubleangels.nextdnsmanagement.design.components.ListGroup
import com.doubleangels.nextdnsmanagement.profile.AddButton
import com.doubleangels.nextdnsmanagement.profile.CatalogPicker
import com.doubleangels.nextdnsmanagement.profile.Explanation
import com.doubleangels.nextdnsmanagement.profile.PickerItem
import com.doubleangels.nextdnsmanagement.profile.RemovableRow
import com.doubleangels.nextdnsmanagement.profile.ResourceContent
import com.doubleangels.nextdnsmanagement.profile.ResourceViewModel
import com.doubleangels.nextdnsmanagement.profile.mapItems
import com.doubleangels.nextdnsmanagement.profile.toSection
import com.doubleangels.nextdnsmanagement.shell.LocalCanEdit
import java.text.NumberFormat
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

interface BlocklistsActions {
    fun refresh() {}
    fun setBlocklist(list: BlocklistRef, on: Boolean) {}
    fun loadCatalog() {}
    fun failureShown(id: Long) {}
}

/** The NextDNS blocklists of the profile, as the third tab of Lists. They live in the profile's privacy settings. */
data class BlocklistsUi(
    val state: EditState<Privacy> = EditState(),
    val catalog: Section<List<BlocklistRef>> = Section.Loading,
    val actions: BlocklistsActions = object : BlocklistsActions {},
)

@Composable
fun rememberBlocklists(graph: AppGraph, account: AccountId, profile: ProfileSummary): BlocklistsUi {
    val model = viewModel(key = "blocklists") { ResourceViewModel(graph) { privacy(it) } }
    val state by model.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(account, profile.id) {
        model.show(profile.id)
        onStopOrDispose { }
    }
    val locale = LocalConfiguration.current.locales[0].language
    var catalog by remember { mutableStateOf<Section<List<BlocklistRef>>>(Section.Loading) }
    var request by remember { mutableIntStateOf(0) }
    LaunchedEffect(request) {
        if (request == 0) return@LaunchedEffect
        catalog = Section.Loading
        catalog = graph.catalogs.blocklists(locale).toSection()
    }
    val actions = remember(model) {
        object : BlocklistsActions {
            override fun refresh() { model.refresh() }
            override fun setBlocklist(list: BlocklistRef, on: Boolean) = model.edit(
                apply = { p -> p.copy(blocklists = p.blocklists.filterNot { it.id == list.id } + if (on) listOf(list) else emptyList()) },
                send = { if (on) addBlocklist(it, list.id) else removeBlocklist(it, list.id) },
            )
            override fun loadCatalog() {
                if (catalog !is Section.Ready) request++
            }
            override fun failureShown(id: Long) { model.failureShown(id) }
        }
    }
    return BlocklistsUi(state, catalog, actions)
}

@Composable
fun BlocklistsPane(ui: BlocklistsUi, modifier: Modifier = Modifier, pickerOpen: Boolean = false) {
    val canEdit = LocalCanEdit.current
    val actions = ui.actions
    var picking by rememberSaveable { mutableStateOf(pickerOpen) }
    val numbers = remember { NumberFormat.getIntegerInstance() }
    val dates = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withZone(ZoneId.systemDefault()) }
    ResourceContent(ui.state, actions::refresh, actions::failureShown, modifier) { privacy ->
        Explanation(stringResource(if (privacy.blocklists.isEmpty()) R.string.privacy_blocklists_none else R.string.privacy_blocklists_body))
        if (privacy.blocklists.isNotEmpty()) ListGroup {
            privacy.blocklists.forEach { list ->
                val name = CatalogNames.blocklist(list.id, list.name)
                HighlightBox(list.id) { RemovableRow(
                    title = name,
                    supporting = listOfNotNull(
                        list.entries?.let { pluralStringResource(R.plurals.privacy_entries, it.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(), numbers.format(it)) },
                        list.updatedOn?.let { stringResource(R.string.privacy_updated, dates.format(it)) },
                    ).joinToString(" · ").ifEmpty { null },
                    removeLabel = stringResource(R.string.privacy_remove, name),
                    icon = Icons.AutoMirrored.Outlined.List,
                    canEdit = canEdit,
                    onRestore = { actions.setBlocklist(list, true) },
                ) { actions.setBlocklist(list, false) } }
            }
        }
        AddButton(stringResource(R.string.privacy_blocklists_add), canEdit) {
            actions.loadCatalog()
            picking = true
        }
        if (picking) {
            val byId = (ui.catalog as? Section.Ready)?.value.orEmpty().associateBy { it.id }
            val resources = LocalResources.current
            CatalogPicker(
                title = stringResource(R.string.privacy_blocklists_add),
                searchLabel = stringResource(R.string.privacy_blocklists_search),
                catalog = ui.catalog.mapItems { list ->
                    val name = CatalogNames.blocklist(list.id, list.name)
                    // Size and freshness help pick between lists that look alike.
                    val meta = listOfNotNull(
                        list.entries?.let { resources.getQuantityString(R.plurals.privacy_entries, it.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(), numbers.format(it)) },
                        list.updatedOn?.let { resources.getString(R.string.privacy_updated, dates.format(it)) },
                    ).joinToString(" · ").ifEmpty { null }
                    PickerItem(list.id, name, supporting = list.description, searchText = "$name ${list.description.orEmpty()}", meta = meta)
                },
                selected = privacy.blocklists.map { it.id }.toSet(),
                onToggle = { id, on -> byId[id]?.let { actions.setBlocklist(it, on) } },
                onRetry = actions::loadCatalog,
                onDismiss = { picking = false },
            )
        }
    }
}
