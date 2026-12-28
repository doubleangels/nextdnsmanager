package com.doubleangels.nextdnsmanagement.profile

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.doubleangels.nextdnsmanagement.core.analytics.Section
import com.doubleangels.nextdnsmanagement.core.api.BlocklistRef
import com.doubleangels.nextdnsmanagement.core.api.ParentalControl
import com.doubleangels.nextdnsmanagement.core.api.ParentalItem
import com.doubleangels.nextdnsmanagement.core.api.Privacy
import com.doubleangels.nextdnsmanagement.core.api.RecreationSchedule
import com.doubleangels.nextdnsmanagement.core.api.Security
import com.doubleangels.nextdnsmanagement.core.api.LinkedIp
import com.doubleangels.nextdnsmanagement.core.api.Setup
import com.doubleangels.nextdnsmanagement.core.api.LogSettings
import com.doubleangels.nextdnsmanagement.core.api.Member
import com.doubleangels.nextdnsmanagement.core.api.Performance
import com.doubleangels.nextdnsmanagement.core.api.Rewrite
import com.doubleangels.nextdnsmanagement.core.api.Settings
import com.doubleangels.nextdnsmanagement.core.model.Role
import com.doubleangels.nextdnsmanagement.core.session.ProfileSummary
import com.doubleangels.nextdnsmanagement.platform.cert.CertificateStatus
import com.doubleangels.nextdnsmanagement.core.edit.EditState
import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.model.RecreationTime
import com.doubleangels.nextdnsmanagement.core.setup.HostnameMatch
import com.doubleangels.nextdnsmanagement.core.setup.PrivateDnsStatus
import com.doubleangels.nextdnsmanagement.core.model.RecreationWindow
import com.doubleangels.nextdnsmanagement.core.model.Weekday
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import com.doubleangels.nextdnsmanagement.design.AppTheme
import com.doubleangels.nextdnsmanagement.design.color.ContrastLevel
import com.doubleangels.nextdnsmanagement.shell.LocalCanEdit
import com.doubleangels.nextdnsmanagement.shell.ProtectionHub
import com.doubleangels.nextdnsmanagement.shell.ProfileSection
import com.doubleangels.nextdnsmanagement.shell.SectionSummary
import java.time.Instant

@Composable
private fun Themed(dark: Boolean = false, canEdit: Boolean = true, content: @Composable () -> Unit) =
    AppTheme(darkTheme = dark, dynamicColor = false, contrast = ContrastLevel.Standard, reducedMotion = false) {
        CompositionLocalProvider(LocalCanEdit provides canEdit) { Surface { content() } }
    }

private object NoSecurity : SecurityActions
private object NoPrivacy : PrivacyActions
private object NoParental : ParentalActions
private object NoSetup : SetupActions
private object NoSettings : SettingsActions

@PreviewTest
@Preview(device = "spec:width=411dp,height=600dp")
@Composable
fun ProfileHubPhone() = Themed { ProtectionHub(onOpen = {}, summaries = hubSummaries) }

private val hubSummaries = mapOf(
    ProfileSection.Security to SectionSummary(9, 12),
    ProfileSection.Privacy to SectionSummary(2, 3),
    ProfileSection.Blocklists to SectionSummary(4, 4),
    ProfileSection.ParentalControl to SectionSummary(3, 5),
    ProfileSection.Denylist to SectionSummary(12, 14),
    ProfileSection.Allowlist to SectionSummary(3, 3),
)

private val security = Security(
    toggles = mapOf("threatIntelligenceFeeds" to true, "aiThreatDetection" to true, "cryptojacking" to true, "dnsRebinding" to true, "nrd" to true, "csam" to true),
    tlds = listOf("zip", "mov", "xn--nqv7f"),
)

/** Tall enough for every switch and the blocked TLDs. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=2600dp")
@Composable
fun SecurityPhone() = Themed { SecurityScreen(EditState(base = Section.Ready(security)), Section.Loading, NoSecurity) }

@PreviewTest
@Preview(device = "spec:width=1280dp,height=800dp")
@Composable
fun SecurityFailedTablet() = Themed { SecurityScreen(EditState(base = Section.Failed(AppError.Offline)), Section.Loading, NoSecurity) }

private val privacy = Privacy(
    toggles = mapOf("disguisedTrackers" to true, "allowAffiliate" to true),
    blocklists = listOf(
        BlocklistRef("nextdns-recommended", null, null, 92_001, Instant.parse("2026-12-13T21:00:17Z"), null),
        BlocklistRef("oisd", "OISD", null, 250_000, null, null),
    ),
    natives = listOf("apple", "samsung"),
)

@PreviewTest
@Preview(device = "spec:width=411dp,height=1100dp")
@Composable
fun PrivacyPhoneViewOnlyDark() = Themed(dark = true, canEdit = false) { PrivacyScreen(EditState(base = Section.Ready(privacy)), PrivacyCatalogs(), NoPrivacy) }

private fun time(text: String) = RecreationTime.parse(text).valueOrNull()!!

private val parental = ParentalControl(
    toggles = mapOf("safeSearch" to true, "blockBypass" to true),
    services = listOf(ParentalItem("tiktok", active = true, recreation = true, website = null), ParentalItem("roblox", active = false, recreation = false, website = null)),
    categories = listOf(ParentalItem("gambling", active = true, recreation = false, website = null)),
    recreation = RecreationSchedule(
        days = mapOf(
            Weekday.Friday to RecreationWindow.of(time("18:00"), time("21:30")).valueOrNull()!!,
            Weekday.Saturday to RecreationWindow.of(time("10:00"), RecreationTime.MIDNIGHT).valueOrNull()!!,
        ),
        timezone = "Europe/Amsterdam",
        unreadable = setOf(Weekday.Sunday),
    ),
)

@PreviewTest
@Preview(device = "spec:width=411dp,height=2000dp")
@Composable
fun ParentalPhone() = Themed { ParentalScreen(EditState(base = Section.Ready(parental)), ParentalCatalogs(), NoParental) }

private val profileId = ProfileId.parse("abc123").valueOrNull()!!

private val setup = Setup(
    ipv4 = emptyList(),
    ipv6 = listOf("2a07:a8c0::ab:c123", "2a07:a8c1::ab:c123"),
    linkedIp = LinkedIp(
        servers = listOf("192.0.2.19", "198.51.100.19"),
        ip = "203.0.113.7",
        ddns = "home.example.org",
        updateToken = "0123456789abcdef",
    ),
    dnscrypt = "sdns://AgEAAAAAAAAAAAAOZG5zLm5leHRkbnMuaW8HL2FiYzEyMw",
)

/** Tall enough for every section down to the guides. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=2600dp")
@Composable
fun SetupPhone() = Themed {
    val status = PrivateDnsStatus.Hostname("abc123.dns.nextdns.io", working = true, match = HostnameMatch.ThisProfile)
    SetupScreen(EditState(base = Section.Ready(setup)), profileId, status, NoSetup)
}

/** The "set but not working" state (#698), for a viewer, who cannot link an IP or edit DDNS. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=1400dp")
@Composable
fun SetupFailingViewOnlyDark() = Themed(dark = true, canEdit = false) {
    val status = PrivateDnsStatus.Hostname("abc123.dns.nextdns.io", working = false, match = HostnameMatch.ThisProfile)
    SetupScreen(EditState(base = Section.Ready(setup.copy(linkedIp = setup.linkedIp?.copy(ip = null, ddns = null)))), profileId, status, NoSetup)
}

@PreviewTest
@Preview(device = "spec:width=1280dp,height=800dp")
@Composable
fun SetupAutomaticTablet() = Themed { SetupScreen(EditState(base = Section.Ready(setup)), profileId, PrivateDnsStatus.Automatic, NoSetup) }

private val profileSettings = ProfileSettings(
    settings = Settings(
        logs = LogSettings(enabled = true, dropIp = false, dropDomain = false, retentionSeconds = 7_776_000, location = "eu"),
        blockPage = true,
        performance = Performance(ecs = true, cacheBoost = true, cnameFlattening = true),
        toggles = mapOf("bav" to false, "web3" to true, "csam" to false),
    ),
    rewrites = listOf(Rewrite("r1", "nas.home.arpa", "A", "192.168.1.10"), Rewrite("r2", "xn--bcher-kva.example", "CNAME", "books.example")),
    members = listOf(Member("alex@example.com", "editor", pending = false), Member("sam@example.com", "viewer", pending = true)),
)

/** An owner sees sharing and delete. Tall enough for every group. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=2600dp")
@Composable
fun SettingsOwnerPhone() = Themed {
    SettingsScreen(
        EditState(base = Section.Ready(profileSettings)),
        ProfileSummary(profileId, "Home", Role.Owner),
        CertificateStatus.NotInstalled,
        OpsState(),
        NoSettings,
    )
}

/** A viewer: no sharing, values as text, and leaving goes to the website. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=1900dp")
@Composable
fun SettingsViewerDark() = Themed(dark = true, canEdit = false) {
    SettingsScreen(
        EditState(base = Section.Ready(profileSettings.copy(members = null))),
        ProfileSummary(profileId, "School", Role.Viewer),
        CertificateStatus.Installed,
        OpsState(),
        NoSettings,
    )
}

@PreviewTest
@Preview(device = "spec:width=1280dp,height=800dp")
@Composable
fun SettingsLoggingOffTablet() = Themed {
    val off = profileSettings.copy(settings = profileSettings.settings.copy(logs = profileSettings.settings.logs.copy(enabled = false), blockPage = false))
    SettingsScreen(EditState(base = Section.Ready(off)), ProfileSummary(profileId, "Home", Role.Editor), CertificateStatus.Unknown, OpsState(), NoSettings)
}

/** 200% font (M21). */
@PreviewTest
@Preview(device = "spec:width=411dp,height=1400dp", fontScale = 2f)
@Composable
fun ProfileHubLargeFont() = Themed { ProtectionHub(onOpen = {}) }

/** German has the longest strings (M23): long compound words wrap instead of clipping. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=2200dp", locale = "de")
@Composable
fun SecurityPhoneGerman() = Themed { SecurityScreen(EditState(base = Section.Ready(security)), Section.Loading, NoSecurity) }

/** German settings (M23). */
@PreviewTest
@Preview(device = "spec:width=411dp,height=2750dp", locale = "de")
@Composable
fun SettingsOwnerPhoneGerman() = Themed {
    SettingsScreen(
        EditState(base = Section.Ready(profileSettings)),
        ProfileSummary(profileId, "Home", Role.Owner),
        CertificateStatus.NotInstalled,
        OpsState(),
        NoSettings,
    )
}

/** Finnish setup (M23), the other locale with very long words. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=2500dp", locale = "fi")
@Composable
fun SetupPhoneFinnish() = Themed {
    val status = PrivateDnsStatus.Hostname("abc123.dns.nextdns.io", working = true, match = HostnameMatch.ThisProfile)
    SetupScreen(EditState(base = Section.Ready(setup)), profileId, status, NoSetup)
}

/** Profile sections with sample data, for the store screenshots in the shell (M24). */
@Composable
internal fun StoreSecurity(modifier: Modifier) =
    SecurityScreen(EditState(base = Section.Ready(security)), Section.Loading, NoSecurity, modifier)

@Composable
internal fun StoreSetup(modifier: Modifier) = SetupScreen(
    EditState(base = Section.Ready(setup)),
    profileId,
    PrivateDnsStatus.Hostname("abc123.dns.nextdns.io", working = true, match = HostnameMatch.ThisProfile),
    NoSetup,
    modifier,
)

@Composable
internal fun StoreParental(modifier: Modifier) =
    ParentalScreen(EditState(base = Section.Ready(parental)), ParentalCatalogs(), NoParental, modifier)

@Composable
internal fun StorePrivacy(modifier: Modifier) =
    PrivacyScreen(EditState(base = Section.Ready(privacy)), PrivacyCatalogs(), NoPrivacy, modifier)

/** The catalog picker's screen, with two lists added. Dialogs themselves do not render here. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp")
@Composable
fun CatalogPickerPhone() = Themed {
    val items = listOf(
        PickerItem("nextdns-recommended", "NextDNS Ads & Trackers Blocklist", "Blocks ads and trackers across apps and sites.", meta = "92,001 entries"),
        PickerItem("oisd", "OISD", "A broad list that rarely breaks sites.", meta = "250,000 entries"),
        PickerItem("hagezi-pro", "HaGeZi - Multi PRO", "Balanced protection against ads, tracking and malware.", meta = "160,412 entries"),
        PickerItem("adguard", "AdGuard DNS filter", "Ads and trackers, tuned for DNS.", meta = "58,200 entries"),
    )
    CatalogPickerContent(
        title = "Add Blocklists",
        searchLabel = "Search blocklists",
        catalog = Section.Ready(items),
        selected = setOf("nextdns-recommended", "oisd"),
        onToggle = { _, _ -> },
        onRetry = {},
        onDismiss = {},
    )
}
