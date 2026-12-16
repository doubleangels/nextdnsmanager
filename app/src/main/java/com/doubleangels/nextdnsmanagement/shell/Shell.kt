package com.doubleangels.nextdnsmanagement.shell

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.ui.NavDisplay
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.core.session.Profiles
import com.doubleangels.nextdnsmanagement.core.session.SessionState
import com.doubleangels.nextdnsmanagement.design.components.MessageState

/** Everything the window shows, chosen by the session state. */
@Composable
fun AppRoot(state: SessionState, online: Boolean, settings: AppSettingsState, actions: ShellActions) {
    when (state) {
        // The platform splash stays up while the vault is read, so this frame is never seen.
        SessionState.Initializing -> Surface(Modifier.fillMaxSize()) {}
        is SessionState.StorageUnavailable -> StorageScreen(state.failure, actions::signOutAndWipe)
        SessionState.NoAccounts -> OnboardingScreen(actions::addAccount, actions::openUrl)
        is SessionState.Locked -> LockScreen(state.canUnlock, actions::unlock, actions::signOutAndWipe)
        is SessionState.KeyRejected -> KeyRejectedScreen(state.account.label, actions::signOutAndWipe)
        is SessionState.Active -> MainShell(state, online, settings, actions)
    }
}

/**
 * The back stack of top-level destinations: Overview, then at most one other.
 * Back from any destination returns to Overview, and back from Overview leaves the
 * app. It is saved with the instance state, so it survives process death too.
 */
private val BackStackSaver = listSaver<SnapshotStateList<TopLevel>, String>(
    save = { stack -> stack.map { it.name } },
    restore = { names -> names.mapNotNull { name -> TopLevel.entries.firstOrNull { it.name == name } }.toMutableStateList() },
)

private fun List<TopLevel>.toMutableStateList(): SnapshotStateList<TopLevel> =
    mutableStateListOf<TopLevel>().also { it.addAll(ifEmpty { listOf(TopLevel.Overview) }) }

@Composable
fun MainShell(
    state: SessionState.Active,
    online: Boolean,
    settings: AppSettingsState,
    actions: ShellActions,
    initial: TopLevel = TopLevel.Overview,
) {
    val backStack = rememberSaveable(saver = BackStackSaver) {
        listOf(TopLevel.Overview, initial).distinct().toMutableStateList()
    }
    val current = backStack.last()
    NavigationSuiteScaffold(
        navigationSuiteItems = {
            TopLevel.entries.forEach { destination ->
                val selected = destination == current
                item(
                    selected = selected,
                    onClick = {
                        if (!selected) {
                            backStack.clear()
                            backStack.addAll(listOf(TopLevel.Overview, destination).distinct())
                        }
                    },
                    icon = { Icon(if (selected) destination.selectedIcon else destination.icon, contentDescription = null) },
                    label = { Text(stringResource(destination.label), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
            }
        },
    ) {
        NavDisplay(
            backStack = backStack,
            onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) },
            entryProvider = { destination ->
                NavEntry(destination, contentKey = destination.name) {
                    DestinationScaffold(destination, state, online, actions) { modifier ->
                        when (destination) {
                            TopLevel.AppSettings -> AppSettingsScreen(settings, actions, modifier)
                            else -> ProfileContent(destination, state.profiles, actions, modifier)
                        }
                    }
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DestinationScaffold(
    destination: TopLevel,
    state: SessionState.Active,
    online: Boolean,
    actions: ShellActions,
    content: @Composable (Modifier) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(destination.label), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                actions = { if (destination != TopLevel.AppSettings) ProfileSwitcher(state.profiles, actions) },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            AnimatedVisibility(visible = !online) { OfflineBanner() }
            content(Modifier.fillMaxWidth().weight(1f))
        }
    }
}

@Composable
private fun OfflineBanner() {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.offline),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

/** Profile screens are rebuilt in M11 to M15. Until then each one shows a placeholder. */
@Composable
private fun ProfileContent(destination: TopLevel, profiles: Profiles, actions: ShellActions, modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        when (profiles) {
            Profiles.Loading -> CircularProgressIndicator()
            is Profiles.Failed -> MessageState(
                icon = Icons.Outlined.ErrorOutline,
                title = stringResource(R.string.profiles_failed),
                body = "",
                actionLabel = stringResource(R.string.retry),
                onAction = actions::refreshProfiles,
            )
            is Profiles.Ready -> if (profiles.list.isEmpty()) {
                MessageState(icon = Icons.Outlined.CloudOff, title = stringResource(R.string.no_profiles), body = "")
            } else {
                MessageState(
                    icon = destination.icon,
                    title = stringResource(R.string.placeholder_title),
                    body = stringResource(R.string.placeholder_body),
                )
            }
        }
    }
}

@Composable
private fun ProfileSwitcher(profiles: Profiles, actions: ShellActions) {
    when (profiles) {
        Profiles.Loading -> CircularProgressIndicator(Modifier.padding(horizontal = 16.dp).size(24.dp))
        is Profiles.Failed -> Unit
        is Profiles.Ready -> {
            val selected = profiles.selected ?: return
            var open by rememberSaveable { mutableStateOf(false) }
            Box {
                TextButton(onClick = { open = true }, enabled = profiles.list.size > 1) {
                    Text(selected.name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 4.dp))
                    if (profiles.list.size > 1) Icon(Icons.Filled.ArrowDropDown, contentDescription = stringResource(R.string.switch_profile))
                }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    profiles.list.forEach { profile ->
                        DropdownMenuItem(
                            text = { Text(profile.name) },
                            onClick = { open = false; actions.selectProfile(profile.id) },
                            trailingIcon = { if (profile.id == selected.id) Icon(Icons.Filled.Check, contentDescription = null) },
                        )
                    }
                }
            }
        }
    }
}
