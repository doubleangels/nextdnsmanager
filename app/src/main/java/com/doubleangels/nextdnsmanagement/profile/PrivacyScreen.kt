package com.doubleangels.nextdnsmanagement.profile

import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.doubleangels.nextdnsmanagement.AppGraph
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.design.components.ListGroup
import com.doubleangels.nextdnsmanagement.core.analytics.Section
import com.doubleangels.nextdnsmanagement.core.api.BlocklistRef
import com.doubleangels.nextdnsmanagement.core.api.CatalogItem
import com.doubleangels.nextdnsmanagement.core.api.Privacy
import com.doubleangels.nextdnsmanagement.core.edit.EditState
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.CatalogNames
import com.doubleangels.nextdnsmanagement.core.model.PrivacyToggle
import com.doubleangels.nextdnsmanagement.core.net.ApiResult
import com.doubleangels.nextdnsmanagement.core.session.ProfileSummary
import com.doubleangels.nextdnsmanagement.shell.LocalCanEdit
import java.text.NumberFormat
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The privacy catalogs, loaded when a picker first opens. */
data class PrivacyCatalogs(
    val blocklists: Section<List<BlocklistRef>> = Section.Loading,
    val natives: Section<List<CatalogItem>> = Section.Loading,
)

interface PrivacyActions {
    fun refresh() {}
    fun setToggle(toggle: PrivacyToggle, on: Boolean) {}
    fun setBlocklist(list: BlocklistRef, on: Boolean) {}
    fun setNative(id: String, on: Boolean) {}
    fun loadCatalogs() {}
    fun failureShown(id: Long) {}
}

@Composable
fun PrivacyRoute(graph: AppGraph, account: AccountId, profile: ProfileSummary, modifier: Modifier = Modifier) {
    val model = viewModel(key = "privacy") { ResourceViewModel(graph) { privacy(it) } }
    val state by model.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(account, profile.id) {
        model.show(profile.id)
        onStopOrDispose { }
    }
    val locale = LocalConfiguration.current.locales[0].language
    var catalogs by remember { mutableStateOf(PrivacyCatalogs()) }
    var request by remember { mutableIntStateOf(0) }
    LaunchedEffect(request) {
        if (request == 0) return@LaunchedEffect
        catalogs = PrivacyCatalogs()
        catalogs = PrivacyCatalogs(
            blocklists = graph.catalogs.blocklists(locale).toSection(),
            natives = graph.catalogs.natives().toSection(),
        )
    }
    val actions = remember(model) {
        object : PrivacyActions {
            override fun refresh() { model.refresh() }
            override fun setToggle(toggle: PrivacyToggle, on: Boolean) = model.edit(
                apply = { it.copy(toggles = it.toggles + (toggle.wire to on)) },
                send = { setPrivacy(it, toggle.wire, on) },
            )
            override fun setBlocklist(list: BlocklistRef, on: Boolean) = model.edit(
                apply = { p -> p.copy(blocklists = p.blocklists.filterNot { it.id == list.id } + if (on) listOf(list) else emptyList()) },
                send = { if (on) addBlocklist(it, list.id) else removeBlocklist(it, list.id) },
            )
            override fun setNative(id: String, on: Boolean) = model.edit(
                apply = { p -> p.copy(natives = p.natives.filterNot { it == id } + if (on) listOf(id) else emptyList()) },
                send = { if (on) addNative(it, id) else removeNative(it, id) },
            )
            override fun loadCatalogs() {
                if (catalogs.blocklists !is Section.Ready || catalogs.natives !is Section.Ready) request++
            }
            override fun failureShown(id: Long) { model.failureShown(id) }
        }
    }
    PrivacyScreen(state, catalogs, actions, modifier)
}

internal fun <T> ApiResult<T>.toSection(): Section<T> = when (this) {
    is ApiResult.Success -> Section.Ready(value)
    is ApiResult.Failure -> Section.Failed(error)
}

private enum class PrivacyPicker { Blocklists, Natives }

@Composable
fun PrivacyScreen(state: EditState<Privacy>, catalogs: PrivacyCatalogs, actions: PrivacyActions, modifier: Modifier = Modifier) {
    val canEdit = LocalCanEdit.current
    var picker by rememberSaveable { mutableStateOf<PrivacyPicker?>(null) }
    val numbers = remember { NumberFormat.getIntegerInstance() }
    val dates = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withZone(ZoneId.systemDefault()) }
    ResourceContent(state, actions::refresh, actions::failureShown, modifier) { privacy ->
        GroupHeading(stringResource(R.string.privacy_blocklists), icon = Icons.Outlined.FilterList)
        Explanation(stringResource(if (privacy.blocklists.isEmpty()) R.string.privacy_blocklists_none else R.string.privacy_blocklists_body))
        if (privacy.blocklists.isNotEmpty()) ListGroup {
            privacy.blocklists.forEach { list ->
                val name = CatalogNames.blocklist(list.id, list.name)
                RemovableRow(
                    title = name,
                    supporting = listOfNotNull(
                        list.entries?.let { pluralStringResource(R.plurals.privacy_entries, it.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(), numbers.format(it)) },
                        list.updatedOn?.let { stringResource(R.string.privacy_updated, dates.format(it)) },
                    ).joinToString(" · ").ifEmpty { null },
                    removeLabel = stringResource(R.string.privacy_remove, name),
                    icon = Icons.AutoMirrored.Outlined.List,
                    canEdit = canEdit,
                ) { actions.setBlocklist(list, false) }
            }
        }
        AddButton(stringResource(R.string.privacy_blocklists_add), canEdit) {
            actions.loadCatalogs()
            picker = PrivacyPicker.Blocklists
        }

        GroupHeading(stringResource(R.string.privacy_natives), icon = Icons.Outlined.PhoneAndroid)
        Explanation(stringResource(R.string.privacy_natives_body))
        if (privacy.natives.isNotEmpty()) ListGroup {
            privacy.natives.forEach { id ->
                val name = CatalogNames.native(id)
                RemovableRow(name, null, stringResource(R.string.privacy_remove, name), canEdit, Icons.Outlined.Smartphone) { actions.setNative(id, false) }
            }
        }
        AddButton(stringResource(R.string.privacy_natives_add), canEdit) {
            actions.loadCatalogs()
            picker = PrivacyPicker.Natives
        }

        GroupHeading(stringResource(R.string.privacy_other), icon = Icons.Outlined.Tune)
        ListGroup {
            PrivacyToggle.entries.forEach { toggle ->
                ToggleRow(stringResource(toggle.title), stringResource(toggle.body), privacy.toggles[toggle.wire] == true, canEdit, toggle.icon) {
                    actions.setToggle(toggle, it)
                }
            }
        }

        when (picker) {
            PrivacyPicker.Blocklists -> {
                val byId = (catalogs.blocklists as? Section.Ready)?.value.orEmpty().associateBy { it.id }
                CatalogPicker(
                    title = stringResource(R.string.privacy_blocklists_add),
                    searchLabel = stringResource(R.string.privacy_blocklists_search),
                    catalog = catalogs.blocklists.mapItems { list ->
                        val name = CatalogNames.blocklist(list.id, list.name)
                        PickerItem(list.id, name, supporting = list.description, searchText = "$name ${list.description.orEmpty()}")
                    },
                    selected = privacy.blocklists.map { it.id }.toSet(),
                    onToggle = { id, on -> byId[id]?.let { actions.setBlocklist(it, on) } },
                    onRetry = actions::loadCatalogs,
                    onDismiss = { picker = null },
                )
            }
            PrivacyPicker.Natives -> CatalogPicker(
                title = stringResource(R.string.privacy_natives_add),
                searchLabel = stringResource(R.string.privacy_natives_search),
                catalog = catalogs.natives.mapItems { PickerItem(it.id, CatalogNames.native(it.id)) },
                selected = privacy.natives.toSet(),
                onToggle = actions::setNative,
                onRetry = actions::loadCatalogs,
                onDismiss = { picker = null },
            )
            null -> Unit
        }
    }
}

internal inline fun <T> Section<List<T>>.mapItems(transform: (T) -> PickerItem): Section<List<PickerItem>> = when (this) {
    is Section.Ready -> Section.Ready(value.map(transform))
    is Section.Failed -> this
    Section.Loading -> Section.Loading
}

@Composable
internal fun Explanation(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 32.dp, vertical = 4.dp),
    )
}

@Composable
internal fun RemovableRow(title: String, supporting: String?, removeLabel: String, canEdit: Boolean, icon: ImageVector? = null, onRemove: () -> Unit) {
    ListItem(
        leadingContent = icon?.let { { Icon(it, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) } },
        supportingContent = supporting?.let { { Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis) } },
        trailingContent = if (canEdit) {
            { IconButton(onClick = onRemove) { Icon(Icons.Outlined.Delete, contentDescription = removeLabel) } }
        } else {
            null
        },
    ) { Text(title) }
}

@Composable
internal fun AddButton(label: String, canEdit: Boolean, onClick: () -> Unit) {
    if (!canEdit) return
    FilledTonalButton(onClick = onClick, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).sizeIn(minHeight = 48.dp)) {
        Icon(Icons.Outlined.Add, contentDescription = null)
        Text(label, Modifier.padding(start = 8.dp))
    }
}

private val PrivacyToggle.title: Int
    get() = when (this) {
        PrivacyToggle.DisguisedTrackers -> R.string.privacy_disguisedTrackers
        PrivacyToggle.AllowAffiliate -> R.string.privacy_allowAffiliate
        PrivacyToggle.RotatingAdDomains -> R.string.privacy_rotatingAdDomains
    }

private val PrivacyToggle.body: Int
    get() = when (this) {
        PrivacyToggle.DisguisedTrackers -> R.string.privacy_disguisedTrackers_body
        PrivacyToggle.AllowAffiliate -> R.string.privacy_allowAffiliate_body
        PrivacyToggle.RotatingAdDomains -> R.string.privacy_rotatingAdDomains_body
    }

private val PrivacyToggle.icon: ImageVector
    get() = when (this) {
        PrivacyToggle.DisguisedTrackers -> Icons.Outlined.TrackChanges
        PrivacyToggle.AllowAffiliate -> Icons.Outlined.Sell
        PrivacyToggle.RotatingAdDomains -> Icons.Outlined.Autorenew
    }
