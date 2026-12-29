package com.doubleangels.nextdnsmanagement.design

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.Wallpapers
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import com.doubleangels.nextdnsmanagement.design.color.ContrastLevel
import com.doubleangels.nextdnsmanagement.design.components.AccountAvatar
import com.doubleangels.nextdnsmanagement.design.components.MessageState
import com.doubleangels.nextdnsmanagement.design.components.MonoText
import com.doubleangels.nextdnsmanagement.design.components.QueryStatus
import com.doubleangels.nextdnsmanagement.design.components.Skeleton
import com.doubleangels.nextdnsmanagement.design.components.StatusLabel
import com.doubleangels.nextdnsmanagement.design.components.SwitchRow
import com.doubleangels.nextdnsmanagement.design.components.WebHandoffCard
import com.doubleangels.nextdnsmanagement.design.ThemeSeed

/** Every shared component on one sheet, rendered once per scheme and accessibility setting. */
@Composable
private fun DesignSheet() {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AccountAvatar("Home network")
                Text("Home network", style = MaterialTheme.typography.titleLarge)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusLabel(QueryStatus.Blocked, "Blocked")
                StatusLabel(QueryStatus.Allowed, "Allowed")
                StatusLabel(QueryStatus.Default, "Default")
            }
            MonoText("xn--bcher-kva.example")
            MonoText("ads.example.com", small = true)
            SwitchRow(title = "Block page", summary = "Show a page instead of failing silently", checked = true, onCheckedChange = {})
            SwitchRow(title = "Cache boost", checked = false, onCheckedChange = {})
            Button(onClick = {}) { Text("Add domain") }
            WebHandoffCard(title = "Billing", body = "Plans and payment are managed on the NextDNS website.", linkLabel = "Open my.nextdns.io", onOpen = {})
            MessageState(icon = Icons.Outlined.CloudOff, title = "You're offline", body = "Changes will load when you reconnect.", actionLabel = "Try again")
            Skeleton(lines = 2)
        }
    }
}

@Composable
private fun Fallback(dark: Boolean, contrast: ContrastLevel, seed: ThemeSeed = ThemeSeed.NetworkBlue, pureBlack: Boolean = false) =
    AppTheme(darkTheme = dark, dynamicColor = false, pureBlack = pureBlack, seed = seed, contrast = contrast, reducedMotion = false) { DesignSheet() }

/** The two other fixed palettes, light and dark. */
@PreviewTest @Preview(widthDp = 411, heightDp = 1000) @Composable
fun SlateLight() = Fallback(false, ContrastLevel.Standard, ThemeSeed.TerminalSlate)

@PreviewTest @Preview(widthDp = 411, heightDp = 1000) @Composable
fun SlateDark() = Fallback(true, ContrastLevel.Standard, ThemeSeed.TerminalSlate)

@PreviewTest @Preview(widthDp = 411, heightDp = 1000) @Composable
fun EmeraldLight() = Fallback(false, ContrastLevel.Standard, ThemeSeed.ShieldEmerald)

@PreviewTest @Preview(widthDp = 411, heightDp = 1000) @Composable
fun EmeraldDark() = Fallback(true, ContrastLevel.Standard, ThemeSeed.ShieldEmerald)

@PreviewTest @Preview(widthDp = 411, heightDp = 1000) @Composable
fun LightStandard() = Fallback(false, ContrastLevel.Standard)

@PreviewTest @Preview(widthDp = 411, heightDp = 1000, uiMode = Configuration.UI_MODE_NIGHT_YES) @Composable
fun DarkStandard() = Fallback(true, ContrastLevel.Standard)

@PreviewTest @Preview(widthDp = 411, heightDp = 1000) @Composable
fun LightMedium() = Fallback(false, ContrastLevel.Medium)

@PreviewTest @Preview(widthDp = 411, heightDp = 1000, uiMode = Configuration.UI_MODE_NIGHT_YES) @Composable
fun DarkMedium() = Fallback(true, ContrastLevel.Medium)

@PreviewTest @Preview(widthDp = 411, heightDp = 1000) @Composable
fun LightHigh() = Fallback(false, ContrastLevel.High)

@PreviewTest @Preview(widthDp = 411, heightDp = 1000, uiMode = Configuration.UI_MODE_NIGHT_YES) @Composable
fun DarkHigh() = Fallback(true, ContrastLevel.High)

@PreviewTest @Preview(widthDp = 411, heightDp = 1000, wallpaper = Wallpapers.GREEN_DOMINATED_EXAMPLE) @Composable
fun DynamicLight() = AppTheme(darkTheme = false, dynamicColor = true, contrast = ContrastLevel.Standard, reducedMotion = false) { DesignSheet() }

@PreviewTest @Preview(widthDp = 411, heightDp = 1000, wallpaper = Wallpapers.RED_DOMINATED_EXAMPLE, uiMode = Configuration.UI_MODE_NIGHT_YES) @Composable
fun DynamicDark() = AppTheme(darkTheme = true, dynamicColor = true, contrast = ContrastLevel.Standard, reducedMotion = false) { DesignSheet() }

@PreviewTest @Preview(widthDp = 411, heightDp = 1600, fontScale = 2f) @Composable
fun FontScale200() = Fallback(false, ContrastLevel.Standard)

@PreviewTest @Preview(widthDp = 411, heightDp = 1000, locale = "ar") @Composable
fun RightToLeft() = Fallback(false, ContrastLevel.Standard)
