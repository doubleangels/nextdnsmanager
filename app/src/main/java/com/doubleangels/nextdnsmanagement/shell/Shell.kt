package com.doubleangels.nextdnsmanagement.shell

import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.ContentCopy
import com.doubleangels.nextdnsmanagement.design.components.copyTick
import com.doubleangels.nextdnsmanagement.design.components.copyText
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalContext
import com.doubleangels.nextdnsmanagement.core.logs.LogFilter
import androidx.window.core.layout.WindowSizeClass
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.contentColorFor
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.AddToHomeScreen
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.ui.NavDisplay
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.logs.LogsRequest
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.ListItem
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.design.AppTheme
import com.doubleangels.nextdnsmanagement.design.components.ListGroup
import com.doubleangels.nextdnsmanagement.accounts.AccountSwitcher
import com.doubleangels.nextdnsmanagement.accounts.AddAccountScreen
import com.doubleangels.nextdnsmanagement.accounts.ManageAccountsScreen
import com.doubleangels.nextdnsmanagement.accounts.ReplaceKeyScreen
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.session.ProfileSummary
import com.doubleangels.nextdnsmanagement.core.session.Profiles
import com.doubleangels.nextdnsmanagement.core.session.SessionState
import com.doubleangels.nextdnsmanagement.design.components.MessageState
import com.doubleangels.nextdnsmanagement.design.components.errorMessage
import com.doubleangels.nextdnsmanagement.onboarding.OnboardingScreen
import com.doubleangels.nextdnsmanagement.onboarding.SessionOnlyNotice
import com.doubleangels.nextdnsmanagement.onboarding.UpgradeScreen

/**
 * Whether the selected profile can be changed. False for viewers and for roles
 * the app does not know. Editing controls in M11 to M15 read it and stay disabled.
 */
val LocalCanEdit = compositionLocalOf { true }

/** The section open beside the Protection hub on wide screens, so the hub can mark it. */
val LocalSelectedSection = staticCompositionLocalOf<ProfileSection?> { null }

/** Opens a profile section from inside a destination, such as the Profile tab of Filtering. */
val LocalOpenSection = staticCompositionLocalOf<(ProfileSection) -> Unit> { {} }

/** Opens Logs searched for a domain. */
val LocalOpenLogs = staticCompositionLocalOf<(String) -> Unit> { {} }

/** Opens Logs with a whole filter, such as Blocked queries of one device. */
val LocalOpenLogsFiltered = staticCompositionLocalOf<(LogFilter) -> Unit> { {} }

/** A tap on the tab that is already open, for its screen to scroll back to the top. */
object Reselect {
    val events = kotlinx.coroutines.flow.MutableSharedFlow<TopLevel>(extraBufferCapacity = 1)
}

/** Opens the details of a domain: its traffic, devices, rules and actions. */
val LocalOpenDomain = staticCompositionLocalOf<(String) -> Unit> { {} }

/** Opens the details of a device, by its NextDNS ID and the name to show meanwhile. */
val LocalOpenDevice = staticCompositionLocalOf<(id: String, name: String?) -> Unit> { { _, _ -> } }

/** Whether this device's Private DNS points at a profile, and works. Null when unknown. */
enum class DeviceUse { Working, Failing }

/** Runs NextDNS's connection test from this device. Previews and tests get nothing. */
val LocalConnectionTest = staticCompositionLocalOf<suspend () -> com.doubleangels.nextdnsmanagement.core.setup.ConnectionReport?> { { null } }

/** The device's use of each profile, for the profile pill's dot. */
val LocalDeviceUse = staticCompositionLocalOf<(ProfileId) -> DeviceUse?> { { null } }

/**
 * Draws a profile destination once the selected profile is known. The activity
 * supplies the real screens. Previews and tests use [PlaceholderDestination].
 */
typealias ProfileDestination = @Composable (screen: Screen, account: AccountId, profile: ProfileSummary, modifier: Modifier) -> Unit

/** Profile screens not yet rebuilt (M13 to M15) show this. */
val PlaceholderDestination: ProfileDestination = { screen, _, _, modifier ->
    Box(modifier, contentAlignment = Alignment.Center) {
        MessageState(
            icon = if (screen is Screen.Section) screen.section.icon else screen.top.icon,
            title = stringResource(R.string.placeholder_title),
            body = stringResource(R.string.placeholder_body),
        )
    }
}

/** Everything the window shows, chosen by the session state. */
@Composable
fun AppRoot(
    state: SessionState,
    online: Boolean,
    settings: AppSettingsState,
    actions: ShellActions,
    /** A screen a shortcut asked for, opened once the shell shows. */
    request: Screen? = null,
    onRequestHandled: () -> Unit = {},
    destination: ProfileDestination = PlaceholderDestination,
) {
    when (state) {
        // The platform splash stays up while the vault is read, so this frame is never seen.
        SessionState.Initializing -> Surface(Modifier.fillMaxSize()) {}
        is SessionState.StorageUnavailable -> StorageScreen(state.failure, actions::signOutAndWipe)
        SessionState.NoAccounts -> if (settings.showUpgradeNotice) {
            UpgradeScreen(actions::dismissUpgradeNotice)
        } else {
            OnboardingScreen(actions, settings.sessionOnly)
        }
        is SessionState.Locked -> LockScreen(state.canUnlock, actions::unlock, actions::signOutAndWipe)
        is SessionState.KeyRejected -> KeyRejectedScreen(state, actions)
        is SessionState.Active -> MainShell(
            state, online, settings, actions,
            destination = destination,
            request = request,
            onRequestHandled = onRequestHandled,
        )
    }
}

/**
 * The back stack: Overview, then the selected top-level destination, then any
 * account screens opened from it. Back from a destination returns to Overview,
 * and back from Overview leaves the app. It is saved with the instance state, so
 * it survives configuration changes and process death.
 */
private val BackStackSaver = listSaver<SnapshotStateList<Screen>, String>(
    save = { stack -> stack.map(Screen::encode) },
    restore = { saved -> stackOf(saved.mapNotNull(Screen::decode)) },
)

private val OVERVIEW: Screen = Screen.Top(TopLevel.Overview)

private fun stackOf(screens: List<Screen>): SnapshotStateList<Screen> =
    mutableStateListOf<Screen>().also { it.addAll(screens.ifEmpty { listOf(OVERVIEW) }) }

@Composable
fun MainShell(
    state: SessionState.Active,
    online: Boolean,
    settings: AppSettingsState,
    actions: ShellActions,
    initial: List<Screen> = listOf(OVERVIEW),
    destination: ProfileDestination = PlaceholderDestination,
    request: Screen? = null,
    onRequestHandled: () -> Unit = {},
) {
    val backStack = rememberSaveable(saver = BackStackSaver) { stackOf(initial) }
    val current = backStack.last()

    fun open(screen: Screen) {
        if (screen is Screen.Top) {
            backStack.clear()
            backStack.addAll(listOf(OVERVIEW, screen).distinct())
        } else {
            backStack.add(screen)
        }
    }

    // A shortcut's screen replaces the stack, so back leads to Overview and then out.
    LaunchedEffect(request) {
        if (request == null) return@LaunchedEffect
        backStack.clear()
        backStack.addAll(listOf(OVERVIEW, Screen.Top(request.top), request).distinct())
        onRequestHandled()
    }
    val selectedId = (state.profiles as? Profiles.Ready)?.selected?.id
    LaunchedEffect(current, selectedId) {
        if (selectedId != null) actions.screenShown(current)
    }

    fun back() {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            TopLevel.entries.forEach { destination ->
                val selected = destination == current.top
                item(
                    selected = selected,
                    // Tapping the open tab again takes its list back to the top.
                    onClick = { if (current != Screen.Top(destination)) open(Screen.Top(destination)) else Reselect.events.tryEmit(destination) },
                    icon = { Icon(if (selected) destination.selectedIcon else destination.icon, contentDescription = null) },
                    label = { Text(stringResource(destination.label), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
            }
        },
    ) {
        // NavDisplay keeps each entry's content lambda for as long as the entry lives, so
        // values captured directly would go stale: an account switch would leave the old
        // account on screen. Entries read the latest values through these instead.
        val latestState by rememberUpdatedState(state)
        val latestOnline by rememberUpdatedState(online)
        val latestSettings by rememberUpdatedState(settings)
        val latestActions by rememberUpdatedState(actions)
        val latestDestination by rememberUpdatedState(destination)
        NavDisplay(
            backStack = backStack,
            onBack = { back() },
            // Tab switches fade through. Drilling into a screen and back slides a short
            // distance along the reading direction, as Material's shared axis does.
            transitionSpec = {
                if (backStack.last() is Screen.Top) fadeThrough() else sharedAxis(forward = true)
            },
            popTransitionSpec = { sharedAxis(forward = false) },
            entryProvider = { screen ->
                NavEntry(screen, contentKey = Screen.encode(screen)) {
                    ScreenContent(screen, latestState, latestOnline, latestSettings, latestActions, latestDestination, open = ::open, back = ::back) {
                        backStack.clear()
                        backStack.add(OVERVIEW)
                    }
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScreenContent(
    screen: Screen,
    state: SessionState.Active,
    online: Boolean,
    settings: AppSettingsState,
    actions: ShellActions,
    destination: ProfileDestination,
    open: (Screen) -> Unit,
    back: () -> Unit,
    home: () -> Unit,
) {
    val profileScreen = screen.showsProfile
    val role = state.role
    val canEdit = role?.canEdit ?: true
    val title = when (screen) {
        is Screen.Top -> stringResource(screen.top.label)
        Screen.ManageAccounts -> stringResource(R.string.accounts_manage)
        Screen.AddAccount -> stringResource(R.string.accounts_add)
        is Screen.ReplaceKey -> stringResource(R.string.accounts_replace_key)
        is Screen.Section -> stringResource(screen.section.label)
        is Screen.Domain -> stringResource(R.string.domain_details)
        is Screen.Device -> screen.name ?: stringResource(R.string.device_details)
        Screen.Licenses -> stringResource(R.string.licenses)
    }
    // Large, expressive titles that collapse into a compact bar as the content scrolls.
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    if (screen !is Screen.Top) {
                        IconButton(onClick = back) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.navigate_back))
                        }
                    }
                },
                actions = {
                    if (profileScreen || screen == Screen.Top(TopLevel.AppSettings)) {
                        AccountSwitcher(state, actions, onAdd = { open(Screen.AddAccount) }, onManage = { open(Screen.ManageAccounts) })
                        ProfilePill(state.profiles, actions, onNew = { open(Screen.Section(ProfileSection.Settings)) })
                        if (settings.canPinShortcuts && (state.profiles as? Profiles.Ready)?.selected != null) {
                            OverflowMenu(onPin = { actions.pinShortcut(screen) })
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            AnimatedVisibility(visible = !online) { Banner(stringResource(R.string.offline), Icons.Outlined.CloudOff, AppTheme.status.warning.container, AppTheme.status.warning.onContainer) }
            if (settings.sessionOnly) SessionOnlyNotice(Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            if (profileScreen && !canEdit) Banner(stringResource(R.string.view_only), Icons.Outlined.Visibility, MaterialTheme.colorScheme.surfaceContainerHighest)
            // Screens keep 16dp of their own. Wider windows add to it, for the spec's
            // 24dp margins on medium widths and 32dp on expanded ones.
            val size = currentWindowAdaptiveInfo().windowSizeClass
            val extra = when {
                size.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND) -> 16.dp
                size.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND) -> 8.dp
                else -> 0.dp
            }
            val modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = extra)
            CompositionLocalProvider(
                LocalCanEdit provides canEdit,
                LocalOpenSection provides { open(Screen.Section(it)) },
                LocalOpenLogs provides { query ->
                    LogsRequest.search.value = query
                    open(Screen.Top(TopLevel.Logs))
                },
                LocalOpenLogsFiltered provides { filter ->
                    LogsRequest.filter.value = filter
                    open(Screen.Top(TopLevel.Logs))
                },
                LocalOpenDomain provides { open(Screen.Domain(it)) },
                LocalOpenDevice provides { id, name -> open(Screen.Device(id, name)) },
            ) {
                when (screen) {
                    is Screen.Top -> when (screen.top) {
                        TopLevel.AppSettings -> AppSettingsScreen(
                            settings,
                            actions,
                            onManageAccounts = { open(Screen.ManageAccounts) },
                            modifier,
                            profileName = (state.profiles as? Profiles.Ready)?.selected?.name,
                            onOpenSection = { open(Screen.Section(it)) },
                            onLicenses = { open(Screen.Licenses) },
                        )
                        TopLevel.Lists -> ProtectionPanes(null, state, actions, destination, modifier, open = open, back = back)
                        else -> ProfileContent(screen, state, actions, destination, modifier)
                    }
                    is Screen.Domain, is Screen.Device -> ProfileContent(screen, state, actions, destination, modifier)
                    Screen.Licenses -> LicensesScreen(modifier)
                    is Screen.Section -> if (screen.section.top == TopLevel.Lists) {
                        ProtectionPanes(screen.section, state, actions, destination, modifier, open = open, back = back)
                    } else {
                        ProfileContent(screen, state, actions, destination, modifier)
                    }
                    Screen.ManageAccounts -> ManageAccountsScreen(
                        state,
                        actions,
                        onAdd = { open(Screen.AddAccount) },
                        onReplaceKey = { open(Screen.ReplaceKey(it)) },
                        modifier = modifier,
                    )
                    Screen.AddAccount -> AddAccountScreen(actions, onDone = home, modifier = modifier)
                    is Screen.ReplaceKey -> {
                        val account = state.accounts.firstOrNull { it.id == screen.account }
                        if (account == null) {
                            // The account was removed meanwhile, for example from another screen.
                            LaunchedEffect(Unit) { back() }
                        } else {
                            ReplaceKeyScreen(account, actions, onDone = back, modifier = modifier)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverflowMenu(onPin: () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more_options))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.shortcut_add)) },
                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.AddToHomeScreen, contentDescription = null) },
                onClick = {
                    expanded = false
                    onPin()
                },
            )
        }
    }
}

@Composable
private fun Banner(text: String, icon: ImageVector, color: Color, contentColor: Color = contentColorFor(color)) {
    Surface(color = color, contentColor = contentColor, shape = CircleShape, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        // An icon with the text, so the state never rests on the colour alone.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/**
 * Protection on wide screens: the hub at 36% beside the open section at 64%, so moving
 * between sections is one tap. Opening another section replaces the one beside the hub.
 * Narrow screens show one or the other, as before.
 */
@Composable
private fun ProtectionPanes(
    section: ProfileSection?,
    state: SessionState.Active,
    actions: ShellActions,
    destination: ProfileDestination,
    modifier: Modifier,
    open: (Screen) -> Unit,
    back: () -> Unit,
) {
    val hub = Screen.Top(TopLevel.Lists)
    // The guide's expanded breakpoint is the window's width, not the pane's, the same
    // signal that turns the navigation bar into a rail.
    val wide = currentWindowAdaptiveInfo().windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)
    Box(modifier) {
        when {
            !wide && section == null -> ProfileContent(hub, state, actions, destination, Modifier.fillMaxSize())
            !wide -> ProfileContent(Screen.Section(section!!), state, actions, destination, Modifier.fillMaxSize())
            else -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CompositionLocalProvider(
                    LocalSelectedSection provides section,
                    LocalOpenSection provides { next ->
                        if (next.top != TopLevel.Lists) {
                            open(Screen.Section(next))
                        } else if (next != section) {
                            if (section != null) back()
                            open(Screen.Section(next))
                        }
                    },
                ) {
                    ProfileContent(hub, state, actions, destination, Modifier.weight(0.36f).fillMaxHeight())
                }
                Box(Modifier.weight(0.64f).fillMaxHeight()) {
                    if (section == null) {
                        MessageState(icon = Icons.Outlined.TouchApp, title = stringResource(R.string.hub_pick), body = "")
                    } else {
                        ProfileContent(Screen.Section(section), state, actions, destination, Modifier.fillMaxSize())
                    }
                }
            }
        }
    }
}

/** Waits for the profiles, then hands the selected one to [destination]. */
@Composable
private fun ProfileContent(screen: Screen, state: SessionState.Active, actions: ShellActions, destination: ProfileDestination, modifier: Modifier) {
    when (val profiles = state.profiles) {
        Profiles.Loading -> Box(modifier, contentAlignment = Alignment.Center) { LoadingIndicator() }
        is Profiles.Failed -> Box(modifier, contentAlignment = Alignment.Center) {
            MessageState(
                icon = Icons.Outlined.ErrorOutline,
                title = stringResource(R.string.profiles_failed),
                body = errorMessage(profiles.error),
                actionLabel = stringResource(R.string.retry),
                onAction = actions::refreshProfiles,
            )
        }
        is Profiles.Ready -> {
            val selected = profiles.selected
            if (selected == null) {
                Box(modifier, contentAlignment = Alignment.Center) {
                    MessageState(icon = Icons.Outlined.CloudOff, title = stringResource(R.string.no_profiles), body = "")
                }
            } else {
                destination(screen, state.account.id, selected, modifier)
            }
        }
    }
}

/**
 * The profile pill: a status dot, the profile's name and a chevron. The dot is green
 * when this device uses the profile, amber when it should but DNS fails, and hollow
 * otherwise. Tapping opens a sheet to switch profiles.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfilePill(profiles: Profiles, actions: ShellActions, onNew: () -> Unit = {}) {
    val context = LocalContext.current
    val view = LocalView.current
    when (profiles) {
        Profiles.Loading -> CircularProgressIndicator(Modifier.padding(horizontal = 16.dp).size(24.dp))
        is Profiles.Failed -> Unit
        is Profiles.Ready -> {
            val selected = profiles.selected ?: return
            var open by rememberSaveable { mutableStateOf(false) }
            val use = LocalDeviceUse.current
            val switchable = profiles.list.size > 1
            val description = stringResource(R.string.switch_profile)
            Surface(
                onClick = { open = true },
                enabled = switchable,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .widthIn(max = 200.dp)
                    .semantics { if (switchable) onClick(label = description) { open = true; true } },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(min = 40.dp).padding(start = 12.dp, end = if (switchable) 8.dp else 14.dp),
                ) {
                    StatusDot(use(selected.id))
                    if (!selected.role.canEdit) Icon(Icons.Outlined.Visibility, contentDescription = stringResource(R.string.view_only), Modifier.size(16.dp))
                    Text(selected.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (switchable) Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, Modifier.size(20.dp))
                }
            }
            if (open) {
                ModalBottomSheet(onDismissRequest = { open = false }, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Text(
                        stringResource(R.string.profiles),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp).semantics { heading() },
                    )
                    Column(Modifier.padding(bottom = 24.dp)) {
                        ListGroup {
                            profiles.list.forEach { profile ->
                                val state = use(profile.id)
                                ListItem(
                                    leadingContent = { StatusDot(state, diameter = 12.dp) },
                                    supportingContent = when {
                                        state == DeviceUse.Working -> ({ Text(stringResource(R.string.profile_used_here)) })
                                        state == DeviceUse.Failing -> ({ Text(stringResource(R.string.profile_failing_here)) })
                                        !profile.role.canEdit -> ({ Text(stringResource(R.string.view_only)) })
                                        else -> null
                                    },
                                    trailingContent = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            // The ID, for support and for other devices, one tap to copy.
                                            IconButton(onClick = { view.copyTick(); context.copyText(profile.name, profile.id.value, sensitive = true) }) {
                                                Icon(Icons.Outlined.ContentCopy, contentDescription = stringResource(R.string.profile_copy_id, profile.name))
                                            }
                                            if (profile.id == selected.id) Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.profile_selected))
                                        }
                                    },
                                    modifier = Modifier.clickable {
                                        open = false
                                        actions.selectProfile(profile.id)
                                    },
                                ) {
                                    Column {
                                        Text(profile.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(profile.id.value, style = AppTheme.text.monoSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                    }
                                }
                            }
                        }
                        FilledTonalButton(
                            onClick = { open = false; onNew() },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth(),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                            Text(stringResource(R.string.profile_new), Modifier.padding(start = ButtonDefaults.IconSpacing))
                        }
                    }
                }
            }
        }
    }
}

/** A dot that pairs colour with shape: filled when in use, a ring when not. */
@Composable
private fun StatusDot(use: DeviceUse?, modifier: Modifier = Modifier, diameter: Dp = 10.dp) {
    val status = AppTheme.status
    val outline = MaterialTheme.colorScheme.outline
    Canvas(modifier.size(diameter)) {
        when (use) {
            DeviceUse.Working -> drawCircle(status.allowed.color)
            DeviceUse.Failing -> drawCircle(status.warning.color)
            null -> drawCircle(outline, radius = size.minDimension / 2 - 1.dp.toPx(), style = Stroke(1.5.dp.toPx()))
        }
    }
}

private fun fadeThrough(): ContentTransform =
    (fadeIn(tween(210, delayMillis = 90)) + scaleIn(tween(210, delayMillis = 90), initialScale = 0.96f)) togetherWith
        fadeOut(tween(90))

private fun sharedAxis(forward: Boolean): ContentTransform {
    val sign = if (forward) 1 else -1
    return (slideInHorizontally(tween(300)) { sign * it / 8 } + fadeIn(tween(210, delayMillis = 90))) togetherWith
        (slideOutHorizontally(tween(300)) { -sign * it / 8 } + fadeOut(tween(90)))
}
