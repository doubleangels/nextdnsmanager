package com.doubleangels.nextdnsmanagement.shell

import androidx.compose.ui.platform.LocalResources
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.profile.GroupHeading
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import com.doubleangels.nextdnsmanagement.design.components.ListGroup
import com.doubleangels.nextdnsmanagement.design.components.ShapedIcon

/** The Profile destination: one row per part of the profile, each with its own shape and colour. */
@Composable
fun ProfileHub(onOpen: (ProfileSection) -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 840.dp).fillMaxWidth().padding(top = 8.dp, bottom = 24.dp)) {
            var query by rememberSaveable { mutableStateOf("") }
            val resources = LocalResources.current
            val results = remember(query, resources) { searchSettings(query) { resources.getString(it) } }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.hub_search)) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) { Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.hub_search_clear)) }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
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
            // What the profile blocks first, then how devices connect and the profile's own settings.
            listOf(
                R.string.hub_protection to listOf(ProfileSection.Security, ProfileSection.Privacy, ProfileSection.ParentalControl),
                R.string.hub_general to listOf(ProfileSection.Setup, ProfileSection.Settings),
            ).forEach { (heading, sections) ->
                GroupHeading(stringResource(heading))
                ListGroup {
                    sections.forEach { section ->
                        val (container, content) = section.colors()
                        ListItem(
                            supportingContent = { Text(stringResource(section.description)) },
                            leadingContent = { ShapedIcon(section.icon, section.shape, size = 48.dp, container = container, content = content) },
                            trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                            modifier = Modifier.clickable { onOpen(section) },
                        ) { Text(stringResource(section.label), style = MaterialTheme.typography.titleMedium) }
                    }
                }
            }
        }
    }
}

private val ProfileSection.shape: RoundedPolygon
    get() = when (this) {
        ProfileSection.Setup -> MaterialShapes.Sunny
        ProfileSection.Security -> MaterialShapes.Cookie6Sided
        ProfileSection.Privacy -> MaterialShapes.Clover4Leaf
        ProfileSection.ParentalControl -> MaterialShapes.Cookie9Sided
        ProfileSection.Settings -> MaterialShapes.Cookie4Sided
    }

@Composable
private fun ProfileSection.colors(): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    return when (this) {
        ProfileSection.Setup, ProfileSection.ParentalControl -> scheme.primaryContainer to scheme.onPrimaryContainer
        ProfileSection.Security, ProfileSection.Settings -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        ProfileSection.Privacy -> scheme.secondaryContainer to scheme.onSecondaryContainer
    }
}
