package com.doubleangels.nextdnsmanagement.lists

import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import java.time.Instant
import com.doubleangels.nextdnsmanagement.core.api.Privacy
import com.doubleangels.nextdnsmanagement.core.api.BlocklistRef
import com.doubleangels.nextdnsmanagement.lists.BlocklistsPane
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
fun ListsPhone() = Themed { ListsScreen(ListKind.Denylist, loaded, NoActions) }

/** Viewers can search but not add, toggle or remove. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp")
@Composable
fun ListsPhoneViewOnlyDark() = Themed(dark = true, canEdit = false) { ListsScreen(ListKind.Allowlist, loaded, NoActions) }

/** A list that failed to load, on a tablet. */
@PreviewTest
@Preview(device = "spec:width=1280dp,height=800dp")
@Composable
fun ListsTabletFailed() = Themed {
    val state = loaded.copy(lists = loaded.lists + (ListKind.Allowlist to EditState(base = Section.Failed(AppError.Offline))))
    ListsScreen(ListKind.Allowlist, state, NoActions)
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

/** The NextDNS blocklists the profile uses, a section of Protection. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp")
@Composable
fun ListsBlocklistsPhone() = Themed { BlocklistsPane(blocklists) }

/** Viewers see the blocklists without remove buttons or the add button. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp")
@Composable
fun ListsBlocklistsViewOnlyDark() = Themed(dark = true, canEdit = false) {
    BlocklistsPane(blocklists)
}

/** An empty list. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=600dp")
@Composable
fun ListsEmpty() = Themed {
    ListsScreen(ListKind.Denylist, ListsUiState(lists = ListKind.entries.associateWith { EditState(base = Section.Ready(emptyList())) }), NoActions)
}

/** 200% font and right to left together (M21). */
@PreviewTest
@Preview(device = "spec:width=411dp,height=891dp", fontScale = 2f, locale = "ar")
@Composable
fun ListsPhoneLargeFontRtl() = Themed { ListsScreen(ListKind.Denylist, loaded, NoActions) }

/** Lists with sample data, for the store screenshots in the shell (M24). */
@Composable
internal fun StoreLists(modifier: Modifier) = ListsScreen(ListKind.Denylist, loaded, NoActions, modifier)

/** The Add Domain sheet's content, with a domain typed. Bottom sheets themselves do not render here. */
@PreviewTest
@Preview(device = "spec:width=411dp,height=520dp")
@Composable
fun ListsAddDomain() = Themed {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.padding(top = 24.dp)) {
            AddDomainForm(ListKind.Denylist, NoActions, onDismiss = {}, autofocus = false, initial = "ads.example.com")
        }
    }
}
