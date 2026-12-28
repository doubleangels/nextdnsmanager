package com.doubleangels.nextdnsmanagement.shell

import androidx.annotation.StringRes
import com.doubleangels.nextdnsmanagement.R

/** One setting the Profile search can find, and the section that holds it. */
data class SettingEntry(@param:StringRes val title: Int, val section: ProfileSection, @param:StringRes val group: Int? = null)

/** Every setting by its title, so search finds it in the user's language. */
val SETTINGS_INDEX: List<SettingEntry> = buildList {
    fun add(section: ProfileSection, group: Int?, vararg titles: Int) = titles.forEach { add(SettingEntry(it, section, group)) }
    add(
        ProfileSection.Security, R.string.security_group_threats,
        R.string.sec_threatIntelligenceFeeds, R.string.sec_aiThreatDetection, R.string.sec_cryptojacking, R.string.sec_dnsRebinding,
        R.string.sec_dnsDataExfiltration, R.string.sec_dnsPayloadDelivery, R.string.sec_untrustedCertificates,
    )
    add(
        ProfileSection.Security, R.string.security_group_domains,
        R.string.sec_nrd, R.string.sec_newlyActiveDomains, R.string.sec_algorithmicallyGeneratedDomains, R.string.sec_highRiskTlds,
        R.string.sec_parking, R.string.sec_fastFluxNetworks,
    )
    add(
        ProfileSection.Security, R.string.security_group_infrastructure,
        R.string.sec_ddns, R.string.sec_freeHostingDomains, R.string.sec_dataDropServices, R.string.sec_decentralizedWebGateways,
        R.string.sec_residentialHosting, R.string.sec_tunnelingEndpoints,
    )
    add(ProfileSection.Security, R.string.security_group_content, R.string.sec_csam)
    add(ProfileSection.Security, null, R.string.security_tlds)
    add(ProfileSection.Blocklists, null, R.string.privacy_blocklists)
    add(ProfileSection.Denylist, null, R.string.lists_denylist)
    add(ProfileSection.Allowlist, null, R.string.lists_allowlist)
    add(ProfileSection.Privacy, null, R.string.privacy_natives, R.string.privacy_disguisedTrackers, R.string.privacy_allowAffiliate, R.string.privacy_rotatingAdDomains)
    add(
        ProfileSection.ParentalControl, null,
        R.string.parental_safeSearch, R.string.parental_youtubeRestrictedMode, R.string.parental_blockBypass, R.string.parental_services,
        R.string.parental_categories, R.string.parental_recreation,
    )
    add(
        ProfileSection.Settings, R.string.profile_logs,
        R.string.profile_logs_enabled, R.string.profile_logs_retention, R.string.profile_logs_location, R.string.profile_logs_drop_domain,
        R.string.profile_logs_drop_ip, R.string.settings_clear_data,
    )
    add(ProfileSection.Settings, R.string.profile_performance, R.string.settings_ecs, R.string.settings_cache_boost, R.string.settings_cname)
    add(
        ProfileSection.Settings, null,
        R.string.settings_block_page, R.string.settings_certificate, R.string.settings_web3, R.string.settings_bav, R.string.profile_rewrites,
        R.string.settings_sharing, R.string.settings_profile_name, R.string.settings_duplicate, R.string.settings_backup, R.string.settings_restore,
        R.string.settings_delete,
    )
    add(
        ProfileSection.Setup, null,
        R.string.setup_private_dns, R.string.setup_device_name, R.string.setup_linked_ip, R.string.setup_ddns, R.string.setup_dot,
        R.string.setup_doh, R.string.setup_dnscrypt, R.string.setup_ipv4, R.string.setup_ipv6, R.string.setup_test, R.string.setup_guides,
    )
}

/**
 * The entries whose title, group or section contains every word of [query], case and
 * accents ignored. [text] reads a string resource.
 */
fun searchSettings(query: String, text: (Int) -> String): List<SettingEntry> {
    val words = fold(query).split(' ').filter(String::isNotBlank)
    if (words.isEmpty()) return emptyList()
    return SETTINGS_INDEX.filter { entry ->
        val haystack = fold(listOfNotNull(text(entry.title), entry.group?.let(text), text(entry.section.label)).joinToString(" "))
        words.all { it in haystack }
    }
}

private fun fold(value: String): String =
    java.text.Normalizer.normalize(value.lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
