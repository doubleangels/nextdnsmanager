package com.doubleangels.nextdnsmanagement.lists

import java.time.Instant
import com.doubleangels.nextdnsmanagement.core.api.Privacy
import com.doubleangels.nextdnsmanagement.core.api.BlocklistRef
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.doubleangels.nextdnsmanagement.core.analytics.Section
import com.doubleangels.nextdnsmanagement.core.api.ListEntry
import com.doubleangels.nextdnsmanagement.core.api.ListKind
import com.doubleangels.nextdnsmanagement.core.edit.EditState
import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.design.AppTheme
import com.doubleangels.nextdnsmanagement.design.color.ContrastLevel
import com.doubleangels.nextdnsmanagement.shell.LocalCanEdit

private object NoActions : ListsActions

private val denylist = listOf(
    ListEntry("doubleclick.net", true),
    ListEntry("app-measurement.com", true),
    ListEntry("xn--bcher-kva.example", true),
    ListEntry("ads.example.com", false),
    ListEntry("telemetry.example.org", true),
)
private val allowlist = listOf(ListEntry("connectivitycheck.gstatic.com", true), ListEntry("cdn.example.net", false))

private val loaded = ListsUiState(
    lists = mapOf(
        ListKind.Denylist to EditState(base = Section.Ready(denylist)),
        ListKind.Allowlist to EditState(base = Section.Ready(allowlist)),
    ),
)

@Composable
private fun Themed(dark: Boolean = false, canEdit: Boolean = true, content: @Composable () -> Unit) =
    AppTheme(darkTheme = dark, dynamicColor = false, contrast = ContrastLevel.Standard, reducedMotion = false) {
        CompositionLocalProvider(LocalCanEdit provides canEdit) { Surface { content() } }
    }

/** A phone shows one list at a time, with Unicode entries shown readable and in ASCII. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp")
@Composable
fun ListsPhone() = Themed { ListsScreen(loaded, NoActions, initialTab = ListsTab.Denylist) }

/** Viewers can search but not add, toggle or remove. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp")
@Composable
fun ListsPhoneViewOnlyDark() = Themed(dark = true, canEdit = false) { ListsScreen(loaded, NoActions, initialTab = ListsTab.Allowlist) }

/** Wide windows show both lists side by side. One failed to load. */
@PreviewTest
@Preview(device = "spec:width=1280dp,height=800dp")
@Composable
fun ListsTabletOneFailed() = Themed {
    val state = loaded.copy(lists = loaded.lists + (ListKind.Allowlist to EditState(base = Section.Failed(AppError.Offline))))
    ListsScreen(state, NoActions, blocklists = blocklists)
}

private val blocklists = BlocklistsUi(
    state = EditState(
        base = Section.Ready(
            Privacy(
                toggles = emptyMap(),
                blocklists = listOf(
                    BlocklistRef("nextdns-recommended", null, null, 92_001, Instant.parse("2026-12-13T21:00:17Z"), null),
                    BlocklistRef("oisd", "OISD", null, 250_000, null, null),
                    BlocklistRef("hagezi-pro", "HaGeZi - Multi PRO", null, 160_412, Instant.parse("2026-12-20T08:00:00Z"), null),
                ),
                natives = emptyList(),
            ),
        ),
    ),
)

/** The NextDNS blocklists the profile uses, as the third tab. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp")
@Composable
fun ListsBlocklistsPhone() = Themed { ListsScreen(loaded, NoActions, initialTab = ListsTab.Blocklists, blocklists = blocklists) }

/** Viewers see the blocklists without remove buttons or the add button. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp")
@Composable
fun ListsBlocklistsViewOnlyDark() = Themed(dark = true, canEdit = false) {
    ListsScreen(loaded, NoActions, initialTab = ListsTab.Blocklists, blocklists = blocklists)
}

/** An empty list. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=600dp")
@Composable
fun ListsEmpty() = Themed {
    ListsScreen(ListsUiState(lists = ListKind.entries.associateWith { EditState(base = Section.Ready(emptyList())) }), NoActions, initialTab = ListsTab.Denylist)
}

/** 200% font and right to left together (M21). */
@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp", fontScale = 2f, locale = "ar")
@Composable
fun ListsPhoneLargeFontRtl() = Themed { ListsScreen(loaded, NoActions, initialTab = ListsTab.Denylist) }

/** Lists with sample data, for the store screenshots in the shell (M24). */
@Composable
internal fun StoreLists(modifier: Modifier) = ListsScreen(loaded, NoActions, modifier, initialTab = ListsTab.Denylist)
