package com.doubleangels.nextdnsmanagement.shell

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.design.components.ListGroup

/** A bundled license: what it covers and the file in assets/licenses with its text. */
private data class License(val title: String, val covers: String, val file: String)

private val LICENSES = listOf(
    License("Google Sans Flex", "SIL Open Font License 1.1", "google-sans-flex.txt"),
    License("JetBrains Mono", "SIL Open Font License 1.1", "jetbrains-mono.txt"),
    License("world-atlas · Natural Earth", "ISC", "world-atlas-ISC.txt"),
)

/**
 * The licenses of what the app bundles: its fonts and the world map. Each opens in place
 * to its full text. The libraries' own notices ship in the app's package.
 */
@Composable
fun LicensesScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    LazyColumn(modifier.widthIn(max = 760.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
        item {
            ListGroup {
                LICENSES.forEach { license ->
                    var open by rememberSaveable(license.file) { mutableStateOf(false) }
                    val text = remember(license.file, open) {
                        if (!open) "" else runCatching { context.assets.open("licenses/${license.file}").bufferedReader().use { it.readText() } }.getOrDefault("")
                    }
                    Column(Modifier.fillMaxWidth().animateContentSize()) {
                        ListItem(
                            headlineContent = { Text(license.title) },
                            supportingContent = { Text(license.covers) },
                            trailingContent = { Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null) },
                            modifier = Modifier.clickable(onClickLabel = stringResource(if (open) R.string.licenses_hide else R.string.licenses_show)) { open = !open },
                        )
                        if (open) {
                            Text(
                                text,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
