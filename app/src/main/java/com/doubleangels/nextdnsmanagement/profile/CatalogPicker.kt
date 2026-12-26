package com.doubleangels.nextdnsmanagement.profile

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
        var query by rememberSaveable { mutableStateOf("") }
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
                    LazyColumn(Modifier.padding(padding).fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                        item {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                label = { Text(searchLabel) },
                                singleLine = true,
                                modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth().padding(16.dp),
                            )
                        }
                        if (top.isNotEmpty() && featuredTitle != null) {
                            item { GroupHeading(featuredTitle, Modifier.widthIn(max = 840.dp).fillMaxWidth()) }
                            items(top, key = { "f:" + it.id }) { PickerRow(it, it.id in selected, onToggle) }
                            allTitle?.let { item { GroupHeading(it, Modifier.widthIn(max = 840.dp).fillMaxWidth()) } }
                        }
                        if (matches.isEmpty()) {
                            item { MessageState(icon = Icons.Outlined.SearchOff, title = stringResource(R.string.lists_no_match), body = "") }
                        }
                        items(matches, key = { it.id }) { PickerRow(it, it.id in selected, onToggle) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerRow(item: PickerItem, checked: Boolean, onToggle: (String, Boolean) -> Unit) {
    ListItem(
        supportingContent = if (item.supporting == null && item.meta == null) {
            null
        } else {
            {
                androidx.compose.foundation.layout.Column {
                    item.supporting?.let { Text(it, maxLines = 3, overflow = TextOverflow.Ellipsis) }
                    item.meta?.let {
                        Text(it, style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
        },
        trailingContent = { Checkbox(checked = checked, onCheckedChange = null) },
        modifier = Modifier
            .widthIn(max = 840.dp)
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Checkbox) { onToggle(item.id, it) },
    ) { Text(item.title) }
}
