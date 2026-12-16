package com.doubleangels.nextdnsmanagement.shell

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/** The Profile destination: one row per part of the profile. */
@Composable
fun ProfileHub(onOpen: (ProfileSection) -> Unit, modifier: Modifier = Modifier) {
    LazyColumn(modifier.fillMaxSize()) {
        items(ProfileSection.entries, key = { it.name }) { section ->
            ListItem(
                headlineContent = { Text(stringResource(section.label)) },
                supportingContent = { Text(stringResource(section.description)) },
                leadingContent = { Icon(section.icon, contentDescription = null) },
                trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                modifier = Modifier.widthIn(max = 840.dp).clickable { onOpen(section) },
            )
        }
    }
}
