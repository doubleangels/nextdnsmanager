package com.doubleangels.nextdnsmanagement.shell

import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.ListItemDefaults
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.design.components.ListGroup
import com.doubleangels.nextdnsmanagement.design.components.SearchField
import com.doubleangels.nextdnsmanagement.design.AppTheme
import com.doubleangels.nextdnsmanagement.design.components.ShapedIcon
import com.doubleangels.nextdnsmanagement.profile.GroupHeading

/** The live state a hub card shows. Null while it loads, and the card shows its description. */
data class SectionSummary(val on: Int, val total: Int)

/** The sections of the Protection tab, in the order the hub lists them. */
val protectionSections: List<ProfileSection> = listOf(
    ProfileSection.Security,
    ProfileSection.Privacy,
    ProfileSection.Blocklists,
    ProfileSection.ParentalControl,
    ProfileSection.Denylist,
    ProfileSection.Allowlist,
)

/**
 * The Protection tab: a search over every setting, then one card per section with its
 * live state, such as "9 of 12 on" or "4 blocklists", so most questions need no tap.
 */
@Composable
fun ProtectionHub(
    onOpen: (ProfileSection) -> Unit,
    modifier: Modifier = Modifier,
    summaries: Map<ProfileSection, SectionSummary> = emptyMap(),
) {
    Box(modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 840.dp).fillMaxWidth().padding(top = 8.dp, bottom = 24.dp)) {
            var query by rememberSaveable { mutableStateOf("") }
            val resources = LocalResources.current
            val results = remember(query, resources) { searchSettings(query) { resources.getString(it) } }
            SearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(R.string.hub_search),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            if (query.isNotBlank()) {
                if (results.isEmpty()) {
                    Text(
                        stringResource(R.string.hub_search_none),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                    )
                } else {
                    ListGroup {
                        results.forEach { entry ->
                            ListItem(
                                supportingContent = {
                                    Text(listOfNotNull(stringResource(entry.section.label), entry.group?.let { stringResource(it) }).joinToString(" › "))
                                },
                                leadingContent = { Icon(entry.section.icon, contentDescription = null) },
                                trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                                modifier = Modifier.clickable { onOpen(entry.section) },
                            ) { Text(stringResource(entry.title)) }
                        }
                    }
                }
                return@Column
            }
            listOf(
                R.string.hub_filters to protectionSections.take(4),
                R.string.hub_lists to protectionSections.drop(4),
            ).forEach { (heading, sections) ->
                GroupHeading(stringResource(heading))
                ListGroup {
                    sections.forEach { section -> SectionCard(section, summaries[section], onOpen) }
                }
            }
        }
    }
}

/** A section row for hubs: a 40dp tonal icon, the title, and the live state or a description. */
@Composable
fun SectionCard(section: ProfileSection, summary: SectionSummary?, onOpen: (ProfileSection) -> Unit) {
    val (container, content) = section.colors()
    // Beside an open section on wide screens, its card shows as selected.
    val selected = LocalSelectedSection.current == section
    ListItem(
        colors = if (selected) ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.secondaryContainer) else ListItemDefaults.colors(),
        supportingContent = { Text(summary?.let { summaryText(section, it) } ?: stringResource(section.description)) },
        leadingContent = { ShapedIcon(section.icon, section.shape, size = 40.dp, container = container, content = content) },
        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
        modifier = Modifier.selectable(selected = selected, role = Role.Tab) { onOpen(section) },
    ) { Text(stringResource(section.label), style = MaterialTheme.typography.titleMedium) }
}

@Composable
private fun summaryText(section: ProfileSection, summary: SectionSummary): String = when (section) {
    ProfileSection.Blocklists -> pluralStringResource(R.plurals.hub_blocklists, summary.on, summary.on)
    ProfileSection.Denylist, ProfileSection.Allowlist -> pluralStringResource(R.plurals.hub_domains, summary.total, summary.total)
    ProfileSection.ParentalControl -> pluralStringResource(R.plurals.hub_blocked_items, summary.on, summary.on)
    else -> stringResource(R.string.hub_on_of, summary.on, summary.total)
}

private val ProfileSection.shape: RoundedPolygon
    get() = when (this) {
        ProfileSection.Setup -> MaterialShapes.Sunny
        ProfileSection.Security -> MaterialShapes.Cookie6Sided
        ProfileSection.Privacy -> MaterialShapes.Clover4Leaf
        ProfileSection.Blocklists -> MaterialShapes.Square
        ProfileSection.ParentalControl -> MaterialShapes.Cookie9Sided
        ProfileSection.Settings -> MaterialShapes.Cookie4Sided
        ProfileSection.Denylist, ProfileSection.Allowlist -> MaterialShapes.Circle
    }

@Composable
private fun ProfileSection.colors(): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    return when (this) {
        ProfileSection.Setup, ProfileSection.ParentalControl -> scheme.primaryContainer to scheme.onPrimaryContainer
        ProfileSection.Security, ProfileSection.Settings -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        ProfileSection.Privacy, ProfileSection.Blocklists -> scheme.secondaryContainer to scheme.onSecondaryContainer
        ProfileSection.Denylist -> AppTheme.status.blocked.let { it.container to it.onContainer }
        ProfileSection.Allowlist -> AppTheme.status.allowed.let { it.container to it.onContainer }
    }
}
