package com.doubleangels.nextdnsmanagement.profile

import androidx.compose.material3.ListItemDefaults
import androidx.compose.material.icons.filled.Check
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Badge
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.foundation.layout.Column
import com.doubleangels.nextdnsmanagement.design.components.segmentShape
import com.doubleangels.nextdnsmanagement.design.components.SearchField
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.core.analytics.Section
import com.doubleangels.nextdnsmanagement.design.components.MessageState
import com.doubleangels.nextdnsmanagement.design.components.Skeleton
import com.doubleangels.nextdnsmanagement.design.components.errorMessage

/** How a picker shows one catalog item. */
data class PickerItem(
    val id: String,
    val title: String,
    val supporting: String? = null,
    val searchText: String = title,
    /** A short fact line under [supporting], such as the entry count and last update of a blocklist. */
    val meta: String? = null,
    /** An icon or favicon before the title. */
    val leading: (@Composable () -> Unit)? = null,
)

/**
 * A full-screen picker with search (section 9.3). Each tick adds or removes at
 * once, through the same queue as every other edit. [featured] items, when
 * given, show first under [featuredTitle] while the search is empty.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogPicker(
    title: String,
    searchLabel: String,
    catalog: Section<List<PickerItem>>,
    selected: Set<String>,
    onToggle: (String, Boolean) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    featured: List<PickerItem> = emptyList(),
    featuredTitle: String? = null,
    allTitle: String? = null,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        CatalogPickerContent(title, searchLabel, catalog, selected, onToggle, onRetry, onDismiss, featured, featuredTitle, allTitle)
    }
}

/** The picker's screen, apart so previews can show it: dialogs do not render there. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CatalogPickerContent(
    title: String,
    searchLabel: String,
    catalog: Section<List<PickerItem>>,
    selected: Set<String>,
    onToggle: (String, Boolean) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    featured: List<PickerItem> = emptyList(),
    featuredTitle: String? = null,
    allTitle: String? = null,
) {
    var query by rememberSaveable { mutableStateOf("") }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    // The count of items already added, as a badge beside the title.
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        if (selected.isNotEmpty()) {
                            val added = pluralStringResource(R.plurals.catalog_added_count, selected.size, selected.size)
                            Badge(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.semantics { contentDescription = added },
                            ) { Text("${selected.size}", style = MaterialTheme.typography.labelMedium) }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cancel)) }
                },
                actions = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.done)) } },
            )
        },
    ) { padding ->
        when (catalog) {
            Section.Loading -> Skeleton(Modifier.padding(padding).padding(16.dp).fillMaxWidth(), lines = 8)
            is Section.Failed -> MessageState(
                icon = Icons.Outlined.ErrorOutline,
                title = errorMessage(catalog.error),
                body = "",
                actionLabel = stringResource(R.string.retry),
                onAction = onRetry,
                modifier = Modifier.padding(padding),
            )
            is Section.Ready -> {
                val q = query.trim().lowercase()
                val matches = catalog.value.filter { q.isEmpty() || q in it.searchText.lowercase() || q in it.id }
                val top = if (q.isEmpty()) featured else emptyList()
                LazyColumn(
                    Modifier.padding(padding).fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    item {
                        SearchField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = searchLabel,
                            modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    if (top.isNotEmpty() && featuredTitle != null) {
                        item { GroupHeading(featuredTitle, Modifier.widthIn(max = 840.dp).fillMaxWidth()) }
                        itemsIndexed(top, key = { _, it -> "f:" + it.id }) { i, it -> PickerRow(it, it.id in selected, onToggle, segmentShape(i, top.size)) }
                        allTitle?.let { item { GroupHeading(it, Modifier.widthIn(max = 840.dp).fillMaxWidth()) } }
                    }
                    if (matches.isEmpty()) {
                        item { MessageState(icon = Icons.Outlined.SearchOff, title = stringResource(R.string.lists_no_match), body = "") }
                    }
                    itemsIndexed(matches, key = { _, it -> it.id }) { i, it -> PickerRow(it, it.id in selected, onToggle, segmentShape(i, matches.size)) }
                }
            }
        }
    }
}

/**
 * One catalog item on a segmented tile, with Add or Added at the end. The whole tile
 * toggles too, and TalkBack reads it as one checkbox.
 */
@Composable
private fun PickerRow(item: PickerItem, checked: Boolean, onToggle: (String, Boolean) -> Unit, shape: Shape) {
    ListItem(
        leadingContent = item.leading,
        supportingContent = if (item.supporting == null && item.meta == null) {
            null
        } else {
            {
                Column {
                    item.supporting?.let { Text(it, maxLines = 3, overflow = TextOverflow.Ellipsis) }
                    item.meta?.let {
                        Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
        },
        trailingContent = {
            // Shows the state; the tile handles the tap, so the button adds no second target.
            if (checked) {
                FilledTonalButton(onClick = { onToggle(item.id, false) }, modifier = Modifier.clearAndSetSemantics {}) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                    Text(stringResource(R.string.catalog_added), Modifier.padding(start = ButtonDefaults.IconSpacing))
                }
            } else {
                OutlinedButton(onClick = { onToggle(item.id, true) }, modifier = Modifier.clearAndSetSemantics {}) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                    Text(stringResource(R.string.catalog_add), Modifier.padding(start = ButtonDefaults.IconSpacing))
                }
            }
        },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier
            .widthIn(max = 840.dp)
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(shape)
            .toggleable(value = checked, role = Role.Checkbox) { onToggle(item.id, it) },
    ) { Text(item.title) }
}
