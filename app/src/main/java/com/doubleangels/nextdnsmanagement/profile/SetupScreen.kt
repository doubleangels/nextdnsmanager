package com.doubleangels.nextdnsmanagement.profile

import androidx.compose.material.icons.outlined.NetworkPing
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Science
import com.doubleangels.nextdnsmanagement.design.components.copyTick
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import com.doubleangels.nextdnsmanagement.design.AppTheme
import androidx.compose.material.icons.outlined.SyncAlt
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.PhoneIphone
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lan
import androidx.compose.material.icons.outlined.Https
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.PhonelinkLock
import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.doubleangels.nextdnsmanagement.AppGraph
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.design.components.ListGroup
import com.doubleangels.nextdnsmanagement.core.api.Setup
import com.doubleangels.nextdnsmanagement.core.edit.EditState
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.DeviceName
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.session.ProfileSummary
import com.doubleangels.nextdnsmanagement.core.setup.HostnameMatch
import com.doubleangels.nextdnsmanagement.core.setup.PrivateDnsStatus
import com.doubleangels.nextdnsmanagement.core.setup.ProfileEndpoints
import com.doubleangels.nextdnsmanagement.core.validation.DomainName
import com.doubleangels.nextdnsmanagement.core.validation.Validation
import com.doubleangels.nextdnsmanagement.design.components.copyText
import com.doubleangels.nextdnsmanagement.design.components.validationMessage
import com.doubleangels.nextdnsmanagement.platform.net.PrivateDnsReading
import com.doubleangels.nextdnsmanagement.shell.LocalCanEdit

interface SetupActions {
    fun refresh() {}
    fun linkCurrentIp(token: String) {}
    fun setDdns(hostname: DomainName?) {}
    fun failureShown(id: Long) {}
}

@Composable
fun SetupRoute(graph: AppGraph, account: AccountId, profile: ProfileSummary, modifier: Modifier = Modifier) {
    val model = viewModel(key = "setup") { ResourceViewModel(graph) { setup(it) } }
    val state by model.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(account, profile.id) {
        model.show(profile.id)
        onStopOrDispose { }
    }
    val reading by graph.privateDns.readings.collectAsStateWithLifecycle(PrivateDnsReading(true, null, false, false))
    val status = PrivateDnsStatus.classify(reading.connected, reading.serverName, reading.active, reading.validated, profile.id)
    val actions = remember(model) {
        object : SetupActions {
            override fun refresh() { model.refresh() }
            override fun linkCurrentIp(token: String) {
                model.edit(apply = { it }, send = { linkCurrentIp(it, token) })
                // Queued after the link, so it shows the new IP.
                model.refresh()
            }
            override fun setDdns(hostname: DomainName?) = model.edit(
                apply = { s -> s.copy(linkedIp = s.linkedIp?.copy(ddns = hostname?.ascii)) },
                send = { setLinkedIpDdns(it, hostname) },
            )
            override fun failureShown(id: Long) { model.failureShown(id) }
        }
    }
    SetupScreen(state, profile.id, status, actions, modifier)
}

@Composable
fun SetupScreen(
    state: EditState<Setup>,
    profile: ProfileId,
    status: PrivateDnsStatus,
    actions: SetupActions,
    modifier: Modifier = Modifier,
) {
    val canEdit = LocalCanEdit.current
    var deviceText by rememberSaveable { mutableStateOf("") }
    val device = deviceText.takeIf { it.isNotBlank() }?.let(DeviceName::parse)
    val endpoints = ProfileEndpoints.of(profile, (device as? Validation.Valid)?.value)
    ResourceContent(state, actions::refresh, actions::failureShown, modifier) { setup ->
        GroupHeading(stringResource(R.string.setup_private_dns), icon = Icons.Outlined.PhonelinkLock)
        PrivateDnsCard(status, endpoints.dotHostname, endpoints.id)
        OutlinedTextField(
            value = deviceText,
            onValueChange = { deviceText = it.take(64) },
            label = { Text(stringResource(R.string.setup_device_name)) },
            supportingText = {
                Text((device as? Validation.Invalid)?.let { validationMessage(it.error) } ?: stringResource(R.string.setup_device_name_help))
            },
            isError = device is Validation.Invalid,
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        PrivateDnsButtons(endpoints.dotHostname)

        GroupHeading(stringResource(R.string.setup_endpoints), icon = Icons.Outlined.Dns)
        Explanation(stringResource(R.string.setup_endpoints_body))
        // The profile ID is hidden until asked for, so a screenshot or a glance over the
        // shoulder does not give it away. Copy always copies the real value.
        var reveal by rememberSaveable { mutableStateOf(false) }
        val mask: (String) -> String = { if (reveal) it else it.replace(endpoints.id, "••••••") }
        ListGroup {
            CopyRow(stringResource(R.string.setup_id), endpoints.id, icon = Icons.Outlined.Badge, shown = mask(endpoints.id), reveal = reveal) { reveal = it }
            endpoints.dotHostname?.let { CopyRow(stringResource(R.string.setup_dot), it, icon = Icons.Outlined.Lock, shown = mask(it)) }
            CopyRow(stringResource(R.string.setup_doh), endpoints.dohUrl, icon = Icons.Outlined.Https, shown = mask(endpoints.dohUrl))
            setup.ipv4.forEach { CopyRow(stringResource(R.string.setup_ipv4), it, icon = Icons.Outlined.Lan) }
            setup.ipv6.forEach { CopyRow(stringResource(R.string.setup_ipv6), it, icon = Icons.Outlined.Lan) }
            setup.dnscrypt?.let { CopyRow(stringResource(R.string.setup_dnscrypt), it, icon = Icons.Outlined.Key) }
        }
        if (setup.ipv6.isNotEmpty()) Explanation(stringResource(R.string.setup_ipv6_body))

        setup.linkedIp?.let { linked ->
            GroupHeading(stringResource(R.string.setup_linked_ip), icon = Icons.Outlined.Router)
            Explanation(stringResource(R.string.setup_linked_ip_body))
            ListGroup {
                linked.servers.forEach { CopyRow(stringResource(R.string.setup_dns_server), it, sensitive = false, icon = Icons.Outlined.Dns) }
                ListItem(
                    leadingContent = { Icon(Icons.Outlined.Public, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                    supportingContent = { Text(linked.ip ?: stringResource(R.string.setup_linked_ip_none)) },
                ) { Text(stringResource(R.string.setup_linked_ip_current)) }
            }
            val token = linked.updateToken
            if (canEdit && token != null) {
                FilledTonalButton(
                    onClick = { actions.linkCurrentIp(token) },
                    enabled = !state.busy,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).sizeIn(minHeight = 48.dp),
                ) { Text(stringResource(R.string.setup_link_ip)) }
                Explanation(stringResource(R.string.setup_link_ip_body))
            }
            DdnsRow(linked.ddns, canEdit, actions::setDdns)
            if (token != null) UpdateUrlRow("https://link-ip.nextdns.io/${profile.value}/$token")
        }

        GroupHeading(stringResource(R.string.setup_test_pages), icon = Icons.Outlined.Science)
        TestPages()

        GroupHeading(stringResource(R.string.setup_guides), icon = Icons.Outlined.Devices)
        Guides(profile)
    }
}

/** NextDNS's two test pages, opened in the browser so they test the browser's own DNS path. */
private data class TestPage(val url: String, val title: Int, val body: Int, val icon: ImageVector)

private val testPages = listOf(
    TestPage("https://test.nextdns.io", R.string.setup_test, R.string.setup_test_body, Icons.Outlined.VerifiedUser),
    TestPage("https://ping.nextdns.io", R.string.setup_ping, R.string.setup_ping_body, Icons.Outlined.NetworkPing),
)

@Composable
private fun TestPages() {
    val uri = LocalUriHandler.current
    ListGroup {
        testPages.forEach { page ->
            ListItem(
                onClick = { uri.openUri(page.url) },
                leadingContent = { Icon(page.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                supportingContent = {
                    Column {
                        Text(stringResource(page.body))
                        Text(page.url.removePrefix("https://"), style = AppTheme.text.mono.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize), color = MaterialTheme.colorScheme.primary)
                    }
                },
                trailingContent = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null) },
            ) { Text(stringResource(page.title)) }
        }
    }
}

private data class StatusText(val icon: ImageVector, val title: Int, val body: Int, val good: Boolean = false, val bad: Boolean = false)

@Composable
private fun PrivateDnsCard(status: PrivateDnsStatus, hostname: String?, id: String) {
    val text = when (status) {
        PrivateDnsStatus.NoNetwork -> StatusText(Icons.Outlined.Info, R.string.setup_status_no_network, R.string.setup_status_no_network_body)
        PrivateDnsStatus.Off -> StatusText(Icons.Outlined.Info, R.string.setup_status_off, R.string.setup_status_off_body)
        PrivateDnsStatus.Automatic -> StatusText(Icons.Outlined.Info, R.string.setup_status_automatic, R.string.setup_status_automatic_body)
        is PrivateDnsStatus.Hostname -> when {
            !status.working -> StatusText(Icons.Outlined.ErrorOutline, R.string.setup_status_failing, R.string.setup_status_failing_body, bad = true)
            status.match == HostnameMatch.ThisProfile ->
                StatusText(Icons.Outlined.CheckCircle, R.string.setup_status_this_profile, R.string.setup_status_this_profile_body, good = true)
            status.match == HostnameMatch.OtherProfile -> StatusText(Icons.Outlined.Info, R.string.setup_status_other_profile, R.string.setup_status_other_profile_body)
            else -> StatusText(Icons.Outlined.Info, R.string.setup_status_other_provider, R.string.setup_status_other_provider_body)
        }
    }
    // The same tints as the Dashboard's protection card: green working here, red failing,
    // amber for anything that leaves this phone unprotected by this profile.
    val roles = AppTheme.status
    val role = when {
        text.bad -> roles.blocked
        text.good -> roles.allowed
        status is PrivateDnsStatus.NoNetwork -> roles.neutral
        else -> roles.warning
    }
    var reveal by rememberSaveable { mutableStateOf(false) }
    Surface(
        color = role.container,
        contentColor = role.onContainer,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(Modifier.padding(20.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(48.dp).clip(CircleShape).background(role.color), contentAlignment = Alignment.Center) {
                Icon(text.icon, contentDescription = null, tint = role.onColor, modifier = Modifier.size(26.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(text.title), style = MaterialTheme.typography.titleMediumEmphasized, modifier = Modifier.semantics { heading() })
                Text(stringResource(text.body), style = MaterialTheme.typography.bodyMedium)
                if (status is PrivateDnsStatus.Hostname) {
                    // The hostname holds the profile ID, so it hides like the endpoints below.
                    val shown = if (reveal) status.hostname else status.hostname.replace(id.lowercase(), "••••••")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(shown, style = AppTheme.text.mono.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        if (shown != status.hostname || reveal) {
                            IconButton(onClick = { reveal = !reveal }) {
                                Icon(
                                    if (reveal) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = stringResource(if (reveal) R.string.setup_hide else R.string.setup_show),
                                )
                            }
                        }
                    }
                }
                if (status is PrivateDnsStatus.Hostname && status.match == HostnameMatch.ThisProfile && hostname != null &&
                    status.hostname != hostname.lowercase() && status.working
                ) {
                    Text(stringResource(R.string.setup_status_device_differs), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun PrivateDnsButtons(hostname: String?) {
    val context = LocalContext.current
    val view = LocalView.current
    val copyLabel = stringResource(R.string.setup_dot)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(horizontal = 16.dp),
    ) {
        FilledTonalButton(
            onClick = { hostname?.let { view.copyTick(); context.copyText(copyLabel, it, sensitive = true) } },
            enabled = hostname != null,
            modifier = Modifier.sizeIn(minHeight = 48.dp),
        ) {
            Icon(Icons.Outlined.ContentCopy, contentDescription = null)
            Text(stringResource(R.string.setup_copy_hostname), Modifier.padding(start = 8.dp))
        }
        OutlinedButton(
            onClick = {
                try {
                    context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
                } catch (_: ActivityNotFoundException) {
                    context.startActivity(Intent(Settings.ACTION_SETTINGS))
                }
            },
            modifier = Modifier.sizeIn(minHeight = 48.dp),
        ) {
            Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null)
            Text(stringResource(R.string.setup_open_settings), Modifier.padding(start = 8.dp))
        }
    }
    Explanation(stringResource(R.string.setup_private_dns_help))
}

@Composable
private fun CopyRow(
    title: String,
    value: String,
    sensitive: Boolean = true,
    icon: ImageVector? = null,
    shown: String = value,
    reveal: Boolean? = null,
    onReveal: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val view = LocalView.current
    val copy = stringResource(R.string.setup_copy, title)
    ListItem(
        leadingContent = icon?.let { { Icon(it, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) } },
        supportingContent = { Text(shown, style = AppTheme.text.mono.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize)) },
        trailingContent = {
            Row {
                if (reveal != null) {
                    IconButton(onClick = { onReveal(!reveal) }) {
                        Icon(
                            if (reveal) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = stringResource(if (reveal) R.string.setup_hide else R.string.setup_show),
                        )
                    }
                }
                IconButton(onClick = { view.copyTick(); context.copyText(title, value, sensitive) }) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = copy)
                }
            }
        },
    ) { Text(title) }
}

@Composable
private fun UpdateUrlRow(url: String) {
    val context = LocalContext.current
    val view = LocalView.current
    var shown by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(R.string.setup_update_url)
    ListItem(
        leadingContent = { Icon(Icons.Outlined.Link, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        supportingContent = {
            Column {
                Text(if (shown) url else "••••••••••••")
                Text(stringResource(R.string.setup_update_url_body))
            }
        },
        trailingContent = {
            Row {
                IconButton(onClick = { shown = !shown }) {
                    Icon(
                        if (shown) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = stringResource(if (shown) R.string.setup_hide else R.string.setup_show),
                    )
                }
                IconButton(onClick = { view.copyTick(); context.copyText(title, url, sensitive = true) }) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = stringResource(R.string.setup_copy, title))
                }
            }
        },
    ) { Text(title) }
}

@Composable
private fun DdnsRow(current: String?, canEdit: Boolean, onSave: (DomainName?) -> Unit) {
    var editing by rememberSaveable { mutableStateOf(false) }
    val display = current?.let { (DomainName.parse(it) as? Validation.Valid)?.value?.unicode ?: it }
    ListItem(
        leadingContent = { Icon(Icons.Outlined.SyncAlt, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        supportingContent = { Text(display ?: stringResource(R.string.setup_ddns_none)) },
        trailingContent = if (canEdit) {
            {
                Row {
                    IconButton(onClick = { editing = true }) {
                        Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.setup_ddns_edit))
                    }
                    if (current != null) {
                        IconButton(onClick = { onSave(null) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.setup_ddns_clear))
                        }
                    }
                }
            }
        } else {
            null
        },
    ) { Text(stringResource(R.string.setup_ddns)) }
    Explanation(stringResource(R.string.setup_ddns_body))
    if (editing) DdnsDialog(display.orEmpty(), onSave = onSave, onDismiss = { editing = false })
}

@Composable
private fun DdnsDialog(initial: String, onSave: (DomainName) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    var tried by rememberSaveable { mutableStateOf(false) }
    val parsed = DomainName.parse(text)
    val error = (parsed as? Validation.Invalid)?.takeIf { tried || text.isNotEmpty() }?.let { validationMessage(it.error) }
    val save = {
        tried = true
        if (parsed is Validation.Valid) {
            onSave(parsed.value)
            onDismiss()
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.setup_ddns)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(300) },
                label = { Text(stringResource(R.string.setup_ddns_hint)) },
                supportingText = error?.let { { Text(it) } },
                isError = error != null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }),
            )
        },
        confirmButton = { TextButton(onClick = save) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private data class Guide(val title: Int, val body: Int, val icon: ImageVector)

private val guides = listOf(
    Guide(R.string.setup_guide_android, R.string.setup_guide_android_body, Icons.Outlined.Android),
    Guide(R.string.setup_guide_apple, R.string.setup_guide_apple_body, Icons.Outlined.PhoneIphone),
    Guide(R.string.setup_guide_windows, R.string.setup_guide_windows_body, Icons.Outlined.DesktopWindows),
    Guide(R.string.setup_guide_router, R.string.setup_guide_router_body, Icons.Outlined.Router),
    Guide(R.string.setup_guide_browser, R.string.setup_guide_browser_body, Icons.Outlined.Language),
)

@Composable
private fun Guides(profile: ProfileId) {
    val uri = LocalUriHandler.current
    ListGroup {
        guides.forEach { guide ->
            ListItem(
                leadingContent = { Icon(guide.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                supportingContent = { Text(stringResource(guide.body)) },
            ) { Text(stringResource(guide.title)) }
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        OutlinedButton(onClick = { uri.openUri("https://my.nextdns.io/${profile.value}/setup") }, modifier = Modifier.sizeIn(minHeight = 48.dp)) {
            Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null)
            Text(stringResource(R.string.setup_all_guides), Modifier.padding(start = 8.dp))
        }
    }
}
