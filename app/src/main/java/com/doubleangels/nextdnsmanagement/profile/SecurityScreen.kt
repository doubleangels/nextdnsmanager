package com.doubleangels.nextdnsmanagement.profile

import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.NoEncryption
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.VpnLock
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.SyncAlt
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material.icons.outlined.LocalParking
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material.icons.outlined.FiberNew
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Lan
import androidx.compose.material.icons.outlined.CurrencyBitcoin
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.FamilyRestroom
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.GppMaybe
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.doubleangels.nextdnsmanagement.AppGraph
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.design.components.ListGroup
import com.doubleangels.nextdnsmanagement.core.analytics.Section
import com.doubleangels.nextdnsmanagement.core.api.Security
import com.doubleangels.nextdnsmanagement.core.api.Tld
import com.doubleangels.nextdnsmanagement.core.edit.EditState
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.SecurityGroup
import com.doubleangels.nextdnsmanagement.core.model.SecurityToggle
import com.doubleangels.nextdnsmanagement.core.net.ApiResult
import com.doubleangels.nextdnsmanagement.core.session.ProfileSummary
import com.doubleangels.nextdnsmanagement.shell.LocalCanEdit
import java.net.IDN

interface SecurityActions {
    fun refresh() {}
    fun setToggle(toggle: SecurityToggle, on: Boolean) {}
    fun setTld(tld: String, blocked: Boolean) {}
    fun loadTlds() {}
    fun failureShown(id: Long) {}
}

@Composable
fun SecurityRoute(graph: AppGraph, account: AccountId, profile: ProfileSummary, modifier: Modifier = Modifier) {
    val model = viewModel(key = "security") { ResourceViewModel(graph) { security(it) } }
    val state by model.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(account, profile.id) {
        model.show(profile.id)
        onStopOrDispose { }
    }
    var catalog by remember { mutableStateOf<Section<List<Tld>>>(Section.Loading) }
    var catalogRequest by remember { mutableIntStateOf(0) }
    LaunchedEffect(catalogRequest) {
        if (catalogRequest == 0) return@LaunchedEffect
        catalog = Section.Loading
        catalog = when (val result = graph.catalogs.tlds()) {
            is ApiResult.Success -> Section.Ready(result.value)
            is ApiResult.Failure -> Section.Failed(result.error)
        }
    }
    val actions = remember(model) {
        object : SecurityActions {
            override fun refresh() { model.refresh() }
            override fun setToggle(toggle: SecurityToggle, on: Boolean) = model.edit(
                apply = { it.copy(toggles = it.toggles + (toggle.wire to on)) },
                send = { setSecurity(it, toggle.wire, on) },
            )
            override fun setTld(tld: String, blocked: Boolean) = model.edit(
                apply = { s -> s.copy(tlds = if (blocked) s.tlds.filterNot { it == tld } + tld else s.tlds.filterNot { it == tld }) },
                send = { if (blocked) addTld(it, tld) else removeTld(it, tld) },
            )
            override fun loadTlds() {
                if (catalog !is Section.Ready) catalogRequest++
            }
            override fun failureShown(id: Long) { model.failureShown(id) }
        }
    }
    SecurityScreen(state, catalog, actions, modifier)
}

@Composable
fun SecurityScreen(state: EditState<Security>, catalog: Section<List<Tld>>, actions: SecurityActions, modifier: Modifier = Modifier, pickerOpen: Boolean = false) {
    val canEdit = LocalCanEdit.current
    var picking by rememberSaveable { mutableStateOf(pickerOpen) }
    ResourceContent(state, actions::refresh, actions::failureShown, modifier) { security ->
        SecurityGroup.entries.forEach { group ->
            GroupHeading(stringResource(group.label), icon = group.icon)
            ListGroup {
                SecurityToggle.entries.filter { it.group == group }.forEach { toggle ->
                    ToggleRow(
                        title = stringResource(toggle.title),
                        summary = stringResource(toggle.body),
                        checked = security.toggles[toggle.wire] == true,
                        canEdit = canEdit,
                        icon = toggle.icon,
                    ) { actions.setToggle(toggle, it) }
                }
            }
        }
        BlockedTlds(security.tlds, canEdit, onRemove = { actions.setTld(it, blocked = false) }) {
            actions.loadTlds()
            picking = true
        }
        if (picking) {
            val items = when (catalog) {
                is Section.Ready -> Section.Ready(catalog.value.map { it.toItem() })
                is Section.Failed -> catalog
                Section.Loading -> Section.Loading
            }
            val abused = (catalog as? Section.Ready)?.value.orEmpty().filter { it.spamhausScore > 0 }.sortedByDescending { it.spamhausScore }
            CatalogPicker(
                title = stringResource(R.string.security_tlds_add),
                searchLabel = stringResource(R.string.security_tlds_search),
                catalog = items,
                selected = security.tlds.toSet(),
                onToggle = actions::setTld,
                onRetry = actions::loadTlds,
                onDismiss = { picking = false },
                featured = abused.map { it.toItem() },
                featuredTitle = stringResource(R.string.security_tlds_spamhaus),
                allTitle = stringResource(R.string.security_tlds_all),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BlockedTlds(tlds: List<String>, canEdit: Boolean, onRemove: (String) -> Unit, onAdd: () -> Unit) {
    GroupHeading(stringResource(R.string.security_tlds), icon = Icons.Outlined.Public)
    Text(
        stringResource(if (tlds.isEmpty()) R.string.security_tlds_none else R.string.security_tlds_body),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        tlds.forEach { tld ->
            val label = stringResource(R.string.security_tld_remove, displayTld(tld))
            InputChip(
                selected = false,
                onClick = { if (canEdit) onRemove(tld) },
                enabled = canEdit,
                label = { Text(".${displayTld(tld)}") },
                trailingIcon = if (canEdit) ({ Icon(Icons.Filled.Close, contentDescription = label) }) else null,
            )
        }
    }
    if (canEdit) {
        FilledTonalButton(onClick = onAdd, modifier = Modifier.padding(horizontal = 16.dp).sizeIn(minHeight = 48.dp)) {
            Icon(Icons.Outlined.Add, contentDescription = null)
            Text(stringResource(R.string.security_tlds_add), Modifier.padding(start = 8.dp))
        }
    }
}

private fun Tld.toItem(): PickerItem {
    val shown = displayTld(id)
    return PickerItem(id, ".$shown", supporting = if (shown != id) ".$id" else null, searchText = shown)
}

private fun displayTld(id: String): String = if (!id.startsWith("xn--")) {
    id
} else {
    try {
        IDN.toUnicode(id)
    } catch (_: IllegalArgumentException) {
        id
    }
}

private val SecurityGroup.label: Int
    @StringRes get() = when (this) {
        SecurityGroup.Threats -> R.string.security_group_threats
        SecurityGroup.Domains -> R.string.security_group_domains
        SecurityGroup.Infrastructure -> R.string.security_group_infrastructure
        SecurityGroup.Content -> R.string.security_group_content
    }

private val SecurityToggle.title: Int
    @StringRes get() = when (this) {
        SecurityToggle.ThreatIntelligenceFeeds -> R.string.sec_threatIntelligenceFeeds
        SecurityToggle.AiThreatDetection -> R.string.sec_aiThreatDetection
        SecurityToggle.Cryptojacking -> R.string.sec_cryptojacking
        SecurityToggle.DnsRebinding -> R.string.sec_dnsRebinding
        SecurityToggle.DnsDataExfiltration -> R.string.sec_dnsDataExfiltration
        SecurityToggle.DnsPayloadDelivery -> R.string.sec_dnsPayloadDelivery
        SecurityToggle.NewlyRegisteredDomains -> R.string.sec_nrd
        SecurityToggle.NewlyActiveDomains -> R.string.sec_newlyActiveDomains
        SecurityToggle.AlgorithmicallyGeneratedDomains -> R.string.sec_algorithmicallyGeneratedDomains
        SecurityToggle.ParkedDomains -> R.string.sec_parking
        SecurityToggle.HighRiskTlds -> R.string.sec_highRiskTlds
        SecurityToggle.DynamicDns -> R.string.sec_ddns
        SecurityToggle.FreeHostingDomains -> R.string.sec_freeHostingDomains
        SecurityToggle.TunnelingEndpoints -> R.string.sec_tunnelingEndpoints
        SecurityToggle.DataDropServices -> R.string.sec_dataDropServices
        SecurityToggle.ResidentialHosting -> R.string.sec_residentialHosting
        SecurityToggle.UntrustedCertificates -> R.string.sec_untrustedCertificates
        SecurityToggle.FastFluxNetworks -> R.string.sec_fastFluxNetworks
        SecurityToggle.DecentralizedWebGateways -> R.string.sec_decentralizedWebGateways
        SecurityToggle.Csam -> R.string.sec_csam
    }

private val SecurityToggle.body: Int
    @StringRes get() = when (this) {
        SecurityToggle.ThreatIntelligenceFeeds -> R.string.sec_threatIntelligenceFeeds_body
        SecurityToggle.AiThreatDetection -> R.string.sec_aiThreatDetection_body
        SecurityToggle.Cryptojacking -> R.string.sec_cryptojacking_body
        SecurityToggle.DnsRebinding -> R.string.sec_dnsRebinding_body
        SecurityToggle.DnsDataExfiltration -> R.string.sec_dnsDataExfiltration_body
        SecurityToggle.DnsPayloadDelivery -> R.string.sec_dnsPayloadDelivery_body
        SecurityToggle.NewlyRegisteredDomains -> R.string.sec_nrd_body
        SecurityToggle.NewlyActiveDomains -> R.string.sec_newlyActiveDomains_body
        SecurityToggle.AlgorithmicallyGeneratedDomains -> R.string.sec_algorithmicallyGeneratedDomains_body
        SecurityToggle.ParkedDomains -> R.string.sec_parking_body
        SecurityToggle.HighRiskTlds -> R.string.sec_highRiskTlds_body
        SecurityToggle.DynamicDns -> R.string.sec_ddns_body
        SecurityToggle.FreeHostingDomains -> R.string.sec_freeHostingDomains_body
        SecurityToggle.TunnelingEndpoints -> R.string.sec_tunnelingEndpoints_body
        SecurityToggle.DataDropServices -> R.string.sec_dataDropServices_body
        SecurityToggle.ResidentialHosting -> R.string.sec_residentialHosting_body
        SecurityToggle.UntrustedCertificates -> R.string.sec_untrustedCertificates_body
        SecurityToggle.FastFluxNetworks -> R.string.sec_fastFluxNetworks_body
        SecurityToggle.DecentralizedWebGateways -> R.string.sec_decentralizedWebGateways_body
        SecurityToggle.Csam -> R.string.sec_csam_body
    }

private val SecurityGroup.icon: ImageVector
    get() = when (this) {
        SecurityGroup.Threats -> Icons.Outlined.GppMaybe
        SecurityGroup.Domains -> Icons.Outlined.Dns
        SecurityGroup.Infrastructure -> Icons.Outlined.Hub
        SecurityGroup.Content -> Icons.Outlined.FamilyRestroom
    }

private val SecurityToggle.icon: ImageVector
    get() = when (this) {
        SecurityToggle.ThreatIntelligenceFeeds -> Icons.Outlined.Shield
        SecurityToggle.AiThreatDetection -> Icons.Outlined.AutoAwesome
        SecurityToggle.Cryptojacking -> Icons.Outlined.CurrencyBitcoin
        SecurityToggle.DnsRebinding -> Icons.Outlined.Lan
        SecurityToggle.DnsDataExfiltration -> Icons.Outlined.CloudUpload
        SecurityToggle.DnsPayloadDelivery -> Icons.Outlined.CloudDownload
        SecurityToggle.NewlyRegisteredDomains -> Icons.Outlined.FiberNew
        SecurityToggle.NewlyActiveDomains -> Icons.Outlined.Update
        SecurityToggle.AlgorithmicallyGeneratedDomains -> Icons.Outlined.Shuffle
        SecurityToggle.ParkedDomains -> Icons.Outlined.LocalParking
        SecurityToggle.HighRiskTlds -> Icons.Outlined.Warning
        SecurityToggle.DynamicDns -> Icons.Outlined.SyncAlt
        SecurityToggle.FreeHostingDomains -> Icons.Outlined.Storage
        SecurityToggle.TunnelingEndpoints -> Icons.Outlined.VpnLock
        SecurityToggle.DataDropServices -> Icons.Outlined.Inventory2
        SecurityToggle.ResidentialHosting -> Icons.Outlined.Home
        SecurityToggle.UntrustedCertificates -> Icons.Outlined.NoEncryption
        SecurityToggle.FastFluxNetworks -> Icons.Outlined.Speed
        SecurityToggle.DecentralizedWebGateways -> Icons.Outlined.Language
        SecurityToggle.Csam -> Icons.Outlined.ChildCare
    }
