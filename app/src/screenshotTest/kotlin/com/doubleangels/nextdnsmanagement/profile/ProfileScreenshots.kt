package com.doubleangels.nextdnsmanagement.profile

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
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
import com.doubleangels.nextdnsmanagement.core.edit.EditState
import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.core.model.RecreationTime
import com.doubleangels.nextdnsmanagement.core.model.RecreationWindow
import com.doubleangels.nextdnsmanagement.core.model.Weekday
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import com.doubleangels.nextdnsmanagement.design.AppTheme
import com.doubleangels.nextdnsmanagement.design.color.ContrastLevel
import com.doubleangels.nextdnsmanagement.shell.LocalCanEdit
import com.doubleangels.nextdnsmanagement.shell.ProfileHub
import java.time.Instant

@Composable
private fun Themed(dark: Boolean = false, canEdit: Boolean = true, content: @Composable () -> Unit) =
    AppTheme(darkTheme = dark, dynamicColor = false, contrast = ContrastLevel.Standard, reducedMotion = false) {
        CompositionLocalProvider(LocalCanEdit provides canEdit) { Surface { content() } }
    }

private object NoSecurity : SecurityActions
private object NoPrivacy : PrivacyActions
private object NoParental : ParentalActions

@PreviewTest
@Preview(device = "spec:width=411dp,height=600dp")
@Composable
fun ProfileHubPhone() = Themed { ProfileHub(onOpen = {}) }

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
