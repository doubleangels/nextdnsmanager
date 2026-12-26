package com.doubleangels.nextdnsmanagement.onboarding

import com.doubleangels.nextdnsmanagement.design.components.ShapedIcon
import androidx.compose.material3.MaterialShapes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.accounts.KeyForm
import com.doubleangels.nextdnsmanagement.shell.ACCOUNT_URL
import com.doubleangels.nextdnsmanagement.shell.GateLayout
import com.doubleangels.nextdnsmanagement.shell.ShellActions

/**
 * Shown once to users of the legacy app (section 10.1): what changed, why a key
 * is needed, where to find it, how it is stored, and which settings reset.
 */
@Composable
fun UpgradeScreen(onContinue: () -> Unit) {
    GateLayout {
        Text(
            stringResource(R.string.upgrade_title),
            style = MaterialTheme.typography.headlineMediumEmphasized,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(stringResource(R.string.upgrade_body), textAlign = TextAlign.Center)
        UpgradePoint(Icons.Outlined.Key, stringResource(R.string.upgrade_key_title), stringResource(R.string.upgrade_key_body))
        UpgradePoint(Icons.Outlined.Lock, stringResource(R.string.upgrade_storage_title), stringResource(R.string.upgrade_storage_body))
        UpgradePoint(Icons.Outlined.RestartAlt, stringResource(R.string.upgrade_reset_title), stringResource(R.string.upgrade_reset_body))
        Button(onClick = onContinue, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.upgrade_continue)) }
    }
}

@Composable
private fun UpgradePoint(icon: ImageVector, title: String, body: String) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp).semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(body, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** The first sign-in. Also explains session-only mode when secure storage does not work. */
@Composable
fun OnboardingScreen(actions: ShellActions, sessionOnly: Boolean) {
    GateLayout {
        ShapedIcon(Icons.Outlined.Key, MaterialShapes.Cookie9Sided, size = 112.dp)
        Text(
            stringResource(R.string.onboarding_title),
            style = MaterialTheme.typography.headlineMediumEmphasized,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(stringResource(R.string.onboarding_body), textAlign = TextAlign.Center)
        if (sessionOnly) SessionOnlyNotice()
        KeyForm(
            submitLabel = stringResource(R.string.onboarding_continue),
            onSubmit = { key, _ -> actions.addAccount(key) },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedButton(onClick = { actions.openUrl(ACCOUNT_URL) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.onboarding_find_key))
        }
        Text(
            stringResource(R.string.disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun SessionOnlyNotice(modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(stringResource(R.string.session_only), modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
    }
}
