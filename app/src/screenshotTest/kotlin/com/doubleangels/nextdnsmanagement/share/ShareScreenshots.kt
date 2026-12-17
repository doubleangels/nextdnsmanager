package com.doubleangels.nextdnsmanagement.share

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.doubleangels.nextdnsmanagement.core.api.ListKind
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.model.Role
import com.doubleangels.nextdnsmanagement.core.session.ProfileSummary
import com.doubleangels.nextdnsmanagement.core.share.SharedText
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import com.doubleangels.nextdnsmanagement.design.AppTheme
import com.doubleangels.nextdnsmanagement.design.color.ContrastLevel
import com.doubleangels.nextdnsmanagement.shell.WhatsNewDialog

@Composable
private fun Themed(dark: Boolean = false, content: @Composable () -> Unit) =
    AppTheme(darkTheme = dark, dynamicColor = false, contrast = ContrastLevel.Standard, reducedMotion = false) { Surface { content() } }

private val home = ProfileSummary(ProfileId.parse("abc123").valueOrNull()!!, "Home", Role.Owner)
private val shared = SharedText.candidates("https://ads.cdn.example.com/banner.js")

@PreviewTest
@Preview(device = "spec:width=411dp,height=700dp")
@Composable
fun ShareChoosing() = Themed { ShareDialog(shared, home, ShareState.Choosing, { _, _ -> }, {}) }

@PreviewTest
@Preview(device = "spec:width=411dp,height=700dp")
@Composable
fun ShareAddedDark() = Themed(dark = true) {
    ShareDialog(shared, home, ShareState.Added(shared.last(), ListKind.Denylist, "Home"), { _, _ -> }, {})
}

@PreviewTest
@Preview(device = "spec:width=411dp,height=700dp")
@Composable
fun WhatsNew() = Themed { WhatsNewDialog {} }
