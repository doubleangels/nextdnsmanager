package com.doubleangels.nextdnsmanagement

import com.doubleangels.nextdnsmanagement.shell.LocalConnectionTest
import com.doubleangels.nextdnsmanagement.insights.DeviceRoute
import com.doubleangels.nextdnsmanagement.insights.DomainRoute
import com.doubleangels.nextdnsmanagement.tile.LogsTile
import com.doubleangels.nextdnsmanagement.shell.LocalBehavior
import com.doubleangels.nextdnsmanagement.shell.BehaviorSettings
import com.doubleangels.nextdnsmanagement.alerts.Alerts
import com.doubleangels.nextdnsmanagement.core.alerts.SummaryFrequency
import com.doubleangels.nextdnsmanagement.core.setup.HostnameMatch
import com.doubleangels.nextdnsmanagement.shell.AlertSettings
import androidx.compose.runtime.LaunchedEffect
import androidx.activity.result.contract.ActivityResultContracts
import android.provider.Settings
import android.content.pm.PackageManager
import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.doubleangels.nextdnsmanagement.design.favicon.LocalFavicons
import androidx.compose.runtime.CompositionLocalProvider
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.doubleangels.nextdnsmanagement.core.diagnostics.Diagnostics
import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.ApiKey
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.session.AccountResult
import com.doubleangels.nextdnsmanagement.core.session.LockTimeout
import com.doubleangels.nextdnsmanagement.core.session.Profiles
import com.doubleangels.nextdnsmanagement.core.session.SessionState
import com.doubleangels.nextdnsmanagement.core.setup.PrivateDnsStatus
import com.doubleangels.nextdnsmanagement.core.share.SharedText
import com.doubleangels.nextdnsmanagement.core.shortcut.ShortcutRoute
import com.doubleangels.nextdnsmanagement.core.shortcut.ShortcutRoutes
import com.doubleangels.nextdnsmanagement.core.validation.DomainName
import com.doubleangels.nextdnsmanagement.core.validation.Validation
import com.doubleangels.nextdnsmanagement.design.AppTheme
import com.doubleangels.nextdnsmanagement.shell.DeviceUse
import com.doubleangels.nextdnsmanagement.shell.LocalDeviceUse
import com.doubleangels.nextdnsmanagement.profile.ProtectionRoute
import com.doubleangels.nextdnsmanagement.lists.BlocklistsPane
import com.doubleangels.nextdnsmanagement.lists.rememberBlocklists
import com.doubleangels.nextdnsmanagement.core.api.ListKind
import com.doubleangels.nextdnsmanagement.design.ThemeMode
import com.doubleangels.nextdnsmanagement.design.ThemeSeed
import com.doubleangels.nextdnsmanagement.design.ThemeSettings
import androidx.activity.SystemBarStyle
import android.graphics.Color
import androidx.compose.foundation.isSystemInDarkTheme
import com.doubleangels.nextdnsmanagement.lists.ListsRoute
import com.doubleangels.nextdnsmanagement.logs.LogsRoute
import com.doubleangels.nextdnsmanagement.overview.OverviewRoute
import com.doubleangels.nextdnsmanagement.platform.auth.AuthResult
import com.doubleangels.nextdnsmanagement.platform.locale.AppLocales
import com.doubleangels.nextdnsmanagement.profile.ParentalRoute
import com.doubleangels.nextdnsmanagement.profile.PrivacyRoute
import com.doubleangels.nextdnsmanagement.profile.SecurityRoute
import com.doubleangels.nextdnsmanagement.profile.SettingsRoute
import com.doubleangels.nextdnsmanagement.profile.SetupRoute
import com.doubleangels.nextdnsmanagement.share.ShareDialog
import com.doubleangels.nextdnsmanagement.share.ShareViewModel
import com.doubleangels.nextdnsmanagement.shell.AppRoot
import com.doubleangels.nextdnsmanagement.shell.AppSettingsState
import com.doubleangels.nextdnsmanagement.shell.KeyError
import com.doubleangels.nextdnsmanagement.shell.PlaceholderDestination
import com.doubleangels.nextdnsmanagement.shell.ProfileSection
import com.doubleangels.nextdnsmanagement.shell.Screen
import com.doubleangels.nextdnsmanagement.shell.ShellActions
import com.doubleangels.nextdnsmanagement.shell.TopLevel
import com.doubleangels.nextdnsmanagement.shell.WhatsNewDialog
import com.doubleangels.nextdnsmanagement.shortcuts.AppShortcuts
import com.doubleangels.nextdnsmanagement.widget.ProfileWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity(), ShellActions {

    private val app: NextDnsApplication get() = application as NextDnsApplication
    private val graph: AppGraph get() = app.graph

    /** The open authentication prompt, if any. Only one at a time. */
    private var prompt: CancellationSignal? = null

    /** Set once the lock screen has prompted by itself, so a dismissed prompt is not shown again at once. */
    private var autoPrompted = false

    /** True while the release notes are shown after an update. */
    private var whatsNew by mutableStateOf(false)

    /** Domains from a shared link (D8), until the dialog is dismissed. Null when nothing was shared. */
    private var shared by mutableStateOf<List<DomainName>?>(null)

    /** A profile a widget or shortcut asked to open, until it is opened or found to be unknown. Untrusted. */
    private var linkTarget by mutableStateOf<LinkTarget?>(null)

    /** The screen the shell opens next, once a shortcut's profile is selected. */
    private var navRequest by mutableStateOf<Screen?>(null)

    private var widgetNames by mutableStateOf(false)

    private var look by mutableStateOf(ThemeSettings())
    private var behaviorState by mutableStateOf(BehaviorSettings())

    private var crashReportsOn by mutableStateOf(false)
    private var alertsVersion by mutableIntStateOf(0)

    /** Bumped on resume, so settings that depend on the device (screen lock, language) are read again. */
    private var resumeCount by mutableIntStateOf(0)

    /** Each answer, granted or not, counts as the one time the app asks by itself. */
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        graph.preferences.notificationsAsked = true
        resumeCount++
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Secure until the vault says app lock is off, so nothing leaks before the state is known.
        applySecureWindow(true)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        keepSplashWhileInitializing()
        // A recreated activity has already handled its intent.
        behaviorState = BehaviorSettings(
            launchTab = TopLevel.entries.firstOrNull { it.name == graph.preferences.launchTab } ?: TopLevel.Overview,
            swipeTriage = graph.preferences.swipeTriage,
        )
        if (savedInstanceState == null) readIntent(intent)
        // A fresh start opens on the chosen tab, unless a link or shortcut asked for a screen.
        if (savedInstanceState == null && navRequest == null && behaviorState.launchTab != TopLevel.Overview) {
            navRequest = Screen.Top(behaviorState.launchTab)
        }
        widgetNames = graph.preferences.widgetShowsNames
        look = ThemeSettings(
            mode = ThemeMode.fromName(graph.preferences.themeMode),
            dynamicColor = graph.preferences.dynamicColor,
            pureBlack = graph.preferences.pureBlack,
            seed = ThemeSeed.fromName(graph.preferences.themeSeed),
        )
        crashReportsOn = graph.telemetry.enabled
        checkWhatsNew()

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                graph.session.state.collect { state ->
                    if (state !is SessionState.Initializing) applySecureWindow(graph.session.appLockEnabled)
                    if (state !is SessionState.Locked) autoPrompted = false
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                var wasOnline = true
                graph.connectivity.online.collect { online ->
                    // Back online with no profile list: load it again (D10).
                    val active = graph.session.state.value as? SessionState.Active
                    if (online && !wasOnline && active?.profiles is Profiles.Failed) graph.session.reloadProfiles()
                    wasOnline = online
                }
            }
        }
        lifecycleScope.launch {
            // Runs only once the session is Active, so app lock comes first.
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                snapshotFlow { linkTarget }.filterNotNull().collectLatest { target ->
                    graph.session.state.first { state -> state is SessionState.Active && openLinkTarget(target, state) }
                    if (linkTarget == target) linkTarget = null
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                graph.session.state.collect { state ->
                    if (state is SessionState.Locked && state.canUnlock && !autoPrompted) {
                        autoPrompted = true
                        unlock()
                    }
                }
            }
        }

        setContent {
            val state by graph.session.state.collectAsStateWithLifecycle()
            val online by graph.connectivity.online.collectAsStateWithLifecycle(initialValue = true)
            // Once signed in, ask for notifications a single time. App Settings can ask again later.
            val signedIn = state is SessionState.Active
            LaunchedEffect(signedIn) {
                if (signedIn && !graph.preferences.notificationsAsked && !graph.notifier.allowed) {
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            val settings = remember(state, resumeCount, widgetNames, crashReportsOn, alertsVersion, look) {
                AppSettingsState(
                    appLock = graph.session.appLockEnabled,
                    canUseLock = graph.deviceAuth.canAuthenticate(),
                    timeout = graph.session.lockTimeout,
                    language = graph.locales.current,
                    languages = AppLocales.SUPPORTED,
                    sessionOnly = graph.session.sessionOnly,
                    showUpgradeNotice = graph.preferences.showUpgradeNotice,
                    widgetShowsNames = widgetNames,
                    canPinShortcuts = graph.shortcuts.canPin,
                    crashReportsAvailable = graph.telemetry.available,
                    crashReports = crashReportsOn,
                    notifications = graph.notifier.allowed,
                    theme = look,
                    behavior = behaviorState,
                    alerts = AlertSettings(
                        summary = SummaryFrequency.fromName(graph.preferences.summaryFrequency),
                        privateDns = graph.preferences.privateDnsAlert,
                        watched = graph.preferences.watchedDomains.toList(),
                    ),
                )
            }
            val dark = when (look.mode) {
                ThemeMode.System -> isSystemInDarkTheme()
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
            }
            // System bar icons follow the app's theme, which can differ from the system's.
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            val reading by graph.privateDns.readings.collectAsStateWithLifecycle(null)
            val deviceUse = remember(reading) {
                { id: ProfileId ->
                    reading?.let { r ->
                        val status = PrivateDnsStatus.classify(r.connected, r.serverName, r.active, r.validated, id)
                        if (status is PrivateDnsStatus.Hostname && status.match == HostnameMatch.ThisProfile) {
                            if (status.working) DeviceUse.Working else DeviceUse.Failing
                        } else {
                            null
                        }
                    }
                }
            }
            AppTheme(darkTheme = dark, dynamicColor = look.dynamicColor, pureBlack = look.pureBlack, seed = look.seed) {
                CompositionLocalProvider(
                    LocalFavicons provides graph.favicons,
                    LocalDeviceUse provides deviceUse,
                    LocalBehavior provides behaviorState,
                    LocalConnectionTest provides { com.doubleangels.nextdnsmanagement.core.setup.ConnectionTest.run() },
                ) {
                    AppRoot(
                        state, online, settings, this,
                        request = navRequest,
                        onRequestHandled = { navRequest = null },
                    ) { screen, account, profile, modifier ->
                        when (screen) {
                            Screen.Top(TopLevel.Overview) -> OverviewRoute(graph, account, profile, modifier)
                            Screen.Top(TopLevel.Logs) -> LogsRoute(graph, account, profile, ::reauthenticate, modifier)
                            Screen.Top(TopLevel.Lists) -> ProtectionRoute(graph, account, profile, modifier)
                            Screen.Section(ProfileSection.Blocklists) -> BlocklistsPane(rememberBlocklists(graph, account, profile), modifier)
                            Screen.Section(ProfileSection.Denylist) -> ListsRoute(graph, account, profile, ListKind.Denylist, modifier)
                            Screen.Section(ProfileSection.Allowlist) -> ListsRoute(graph, account, profile, ListKind.Allowlist, modifier)
                            Screen.Section(ProfileSection.Setup) -> SetupRoute(graph, account, profile, modifier)
                            Screen.Section(ProfileSection.Security) -> SecurityRoute(graph, account, profile, modifier)
                            Screen.Section(ProfileSection.Privacy) -> PrivacyRoute(graph, account, profile, modifier)
                            Screen.Section(ProfileSection.ParentalControl) -> ParentalRoute(graph, account, profile, modifier)
                            Screen.Section(ProfileSection.Settings) -> SettingsRoute(graph, account, profile, ::reauthenticate, modifier)
                            is Screen.Domain -> DomainRoute(graph, account, profile, screen.domain, modifier)
                            is Screen.Device -> DeviceRoute(graph, account, profile, screen.id, screen.name, modifier)
                            else -> PlaceholderDestination(screen, account, profile, modifier)
                        }
                    }
                    ShareHost(state)
                    // After unlock, and not on top of a share.
                    if (whatsNew && state is SessionState.Active && shared == null) {
                        WhatsNewDialog { whatsNew = false }
                    }
                }
            }
        }
    }

    /**
     * Release notes show once per version, after an update. A fresh install,
     * or the first run after the legacy app (which has its own explainer),
     * only records the version.
     */
    private fun checkWhatsNew() {
        val seen = graph.preferences.whatsNewSeen
        if (seen in 1 until BuildConfig.VERSION_CODE) whatsNew = true
        if (seen != BuildConfig.VERSION_CODE) graph.preferences.whatsNewSeen = BuildConfig.VERSION_CODE
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readIntent(intent)
    }

    private fun readIntent(intent: Intent?) {
        readShare(intent)
        readLink(intent)
    }

    /**
     * A widget's or shortcut's link. Its parts are only kept as text until checked
     * against the session. A shortcut whose route is malformed opens Overview.
     */
    private fun readLink(intent: Intent?) {
        when (intent?.action) {
            ProfileWidget.ACTION_OPEN -> {
                val account = intent.getStringExtra(ProfileWidget.EXTRA_ACCOUNT) ?: return
                val profile = intent.getStringExtra(ProfileWidget.EXTRA_PROFILE) ?: return
                linkTarget = LinkTarget(account.take(64), profile.take(64), screen = null)
            }
            // The Quick Settings tile: the selected profile's Logs.
            LogsTile.ACTION_OPEN_LOGS -> navRequest = Screen.Top(TopLevel.Logs)
            android.service.quicksettings.TileService.ACTION_QS_TILE_PREFERENCES -> navRequest = Screen.Top(TopLevel.AppSettings)
            AppShortcuts.ACTION_OPEN -> {
                val route = ShortcutRoutes.parse(
                    intent.getStringExtra(AppShortcuts.EXTRA_ACCOUNT),
                    intent.getStringExtra(AppShortcuts.EXTRA_PROFILE),
                    intent.getStringExtra(AppShortcuts.EXTRA_DESTINATION),
                )
                val screen = route?.let { Screen.fromDestination(it.destination) }
                linkTarget = if (route == null || screen == null) null else LinkTarget(route.account.value, route.profile.value, screen)
                if (linkTarget == null) navRequest = OVERVIEW
            }
        }
    }

    /**
     * Switches to the target's account, then selects its profile and opens its
     * screen. Returns true when done. An unknown account or profile opens Overview
     * for a shortcut, and changes nothing for the widget.
     */
    private fun openLinkTarget(target: LinkTarget, state: SessionState.Active): Boolean {
        val fallback = if (target.screen != null) OVERVIEW else null
        if (state.account.id.value != target.account) {
            val known = state.accounts.firstOrNull { it.id.value == target.account }
            if (known == null || !graph.session.switchAccount(known.id)) {
                navRequest = fallback
                return true
            }
            return false
        }
        return when (val profiles = state.profiles) {
            is Profiles.Ready -> {
                val profile = profiles.list.firstOrNull { it.id.value == target.profile }
                if (profile != null && graph.session.selectProfile(profile.id)) navRequest = target.screen else navRequest = fallback
                true
            }
            is Profiles.Failed -> {
                navRequest = fallback
                true
            }
            Profiles.Loading -> false
        }
    }

    private data class LinkTarget(val account: String, val profile: String, val screen: Screen?)

    private companion object {
        val OVERVIEW: Screen = Screen.Top(TopLevel.Overview)
    }

    /** Only plain text sent with `ACTION_SEND` counts. It is untrusted, so it goes through `SharedText`. */
    private fun readShare(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND || intent.type != "text/plain") return
        shared = SharedText.candidates(intent.getStringExtra(Intent.EXTRA_TEXT))
    }

    /** Shows the share dialog once an account is open and a profile is selected, so app lock comes first. */
    @Composable
    private fun ShareHost(state: SessionState) {
        val candidates = shared ?: return
        val selected = ((state as? SessionState.Active)?.profiles as? Profiles.Ready)?.selected ?: return
        val share = viewModel { ShareViewModel(graph) }
        val shareState by share.state.collectAsStateWithLifecycle()
        ShareDialog(
            candidates = candidates,
            profile = selected,
            state = shareState,
            onAdd = { domain, kind -> share.add(selected, domain, kind) },
            onDismiss = {
                shared = null
                share.reset()
            },
        )
    }

    override fun onResume() {
        super.onResume()
        resumeCount++
        // Allows that ended while the key was locked away come off now that the app is open.
        if (graph.preferences.temporaryAllows.isNotEmpty()) Alerts.runOnce(this)
    }

    override fun onStop() {
        super.onStop()
        // Leaving and coming back prompts again by itself.
        if (prompt == null) autoPrompted = false
    }

    /** Holds the platform splash screen until the vault has been read, so no blank or stale frame shows. */
    private fun keepSplashWhileInitializing() {
        val content = findViewById<android.view.View>(android.R.id.content)
        content.viewTreeObserver.addOnPreDrawListener(
            object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    if (graph.session.state.value is SessionState.Initializing) return false
                    content.viewTreeObserver.removeOnPreDrawListener(this)
                    return true
                }
            },
        )
    }

    /** `FLAG_SECURE` and no Recents thumbnail while app lock is on. */
    private fun applySecureWindow(secure: Boolean) {
        if (secure) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        setRecentsScreenshotEnabled(!secure)
    }

    /**
     * Shows the system prompt and runs [onSuccess] after a successful authentication.
     * While it is up, leaving for the PIN screen does not count as leaving the app.
     */
    private fun authenticate(title: Int, subtitle: Int?, onSuccess: () -> Unit) {
        if (prompt != null) return
        graph.authenticating = true
        prompt = graph.deviceAuth.authenticate(this, getString(title), subtitle?.let(::getString)) { result ->
            prompt = null
            graph.authenticating = false
            if (result == AuthResult.Success) {
                onSuccess()
            } else if (!app.inForeground) {
                // The user left while the prompt was up. That counts as leaving the app.
                graph.session.onBackground()
            }
        }
    }

    // ---- ShellActions ----

    override fun unlock() {
        authenticate(R.string.unlock_title, R.string.unlock_description) { graph.session.unlock() }
    }

    override fun signOutAndWipe() {
        val wipe: () -> Unit = { graph.scope.launch { graph.signOutAndWipe() } }
        val state = graph.session.state.value
        // Wiping from the lock screen needs no prompt: it removes the data the lock protects.
        if (graph.session.appLockEnabled && state !is SessionState.Locked && graph.deviceAuth.canAuthenticate()) {
            authenticate(R.string.sign_out_wipe, R.string.app_lock_confirm_action, wipe)
        } else {
            wipe()
        }
    }

    override suspend fun addAccount(input: String): KeyError? {
        val key = parseKey(input) ?: return KeyError.Format
        return graph.session.addAccount(key).toKeyError()
    }

    override suspend fun replaceKey(account: AccountId, input: String, force: Boolean): KeyError? {
        val key = parseKey(input) ?: return KeyError.Format
        return graph.session.replaceKey(account, key, force).toKeyError()
    }

    override suspend fun renameAccount(account: AccountId, label: String): Boolean =
        graph.session.rename(account, label) is AccountResult.Done

    /** Removing an account deletes its key, so with app lock on it asks for authentication first. */
    override fun removeAccount(account: AccountId) {
        val remove: () -> Unit = { graph.scope.launch { graph.session.removeAccount(account) } }
        if (graph.session.appLockEnabled && graph.deviceAuth.canAuthenticate()) {
            authenticate(R.string.accounts_remove, R.string.app_lock_confirm_action, remove)
        } else {
            remove()
        }
    }

    /** Runs [action] after authentication when app lock is on, at once otherwise. For destructive actions (section 7.2). */
    private fun reauthenticate(title: Int, action: () -> Unit) {
        if (graph.session.appLockEnabled && graph.deviceAuth.canAuthenticate()) {
            authenticate(title, R.string.app_lock_confirm_action, action)
        } else {
            action()
        }
    }

    override fun switchAccount(account: AccountId) {
        graph.session.switchAccount(account)
    }

    override fun dismissUpgradeNotice() {
        graph.preferences.showUpgradeNotice = false
        resumeCount++
    }

    private fun parseKey(input: String): ApiKey? = (ApiKey.parse(input) as? Validation.Valid)?.value

    private fun AccountResult.toKeyError(): KeyError? {
        // The session may have switched to session-only storage. Read it again.
        resumeCount++
        return when (this) {
            is AccountResult.Done -> null
            is AccountResult.AlreadyAdded -> KeyError.AlreadyAdded
            is AccountResult.Failed -> when (error) {
                AppError.KeyRejected -> KeyError.Rejected
                is AppError.Invalid -> KeyError.Format
                else -> KeyError.Network
            }
            is AccountResult.StorageFailed, AccountResult.NotReady -> KeyError.Storage
            AccountResult.NoSharedProfiles -> KeyError.NoSharedProfiles
        }
    }

    override fun selectProfile(id: ProfileId) {
        graph.session.selectProfile(id)
    }

    override fun refreshProfiles() {
        // With no background time recorded this only reloads the profiles.
        graph.session.onForeground()
    }

    override fun setAppLock(enabled: Boolean) {
        if (enabled && !graph.deviceAuth.canAuthenticate()) return
        val title = if (enabled) R.string.enable_app_lock_title else R.string.disable_app_lock_title
        val subtitle = if (enabled) R.string.enable_app_lock_subtitle else R.string.disable_app_lock_subtitle
        authenticate(title, subtitle) {
            graph.scope.launch {
                graph.session.setAppLock(enabled)
                // The saved Overview is written only while the lock is off.
                if (enabled) graph.overviewStore.clear()
                resumeCount++
            }
        }
    }

    override fun setLockTimeout(timeout: LockTimeout) {
        graph.setLockTimeout(timeout)
        resumeCount++
    }

    override fun setLanguage(tag: String?) {
        // The system recreates the activity in the new language. The back stack is saved state.
        graph.locales.current = tag
    }

    override fun lockNow() {
        graph.session.lockNow()
    }

    override fun setAppearance(theme: ThemeSettings) {
        graph.preferences.themeMode = theme.mode.name
        graph.preferences.dynamicColor = theme.dynamicColor
        graph.preferences.pureBlack = theme.pureBlack
        graph.preferences.themeSeed = theme.seed.name
        look = theme
    }

    override fun setBehavior(behavior: BehaviorSettings) {
        graph.preferences.launchTab = behavior.launchTab.name
        graph.preferences.swipeTriage = behavior.swipeTriage
        behaviorState = behavior
    }

    override fun setCrashReports(enabled: Boolean) {
        graph.telemetry.setEnabled(enabled)
        crashReportsOn = graph.telemetry.enabled
    }

    override fun shareDiagnostics() {
        val state = graph.session.state.value
        val active = state as? SessionState.Active
        val selected = (active?.profiles as? Profiles.Ready)?.selected
        val reading = graph.privateDns.current()
        val dns = selected?.let { PrivateDnsStatus.classify(reading.connected, reading.serverName, reading.active, reading.validated, it.id) }
        val diagnostics = Diagnostics(
            appVersion = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            androidSdk = Build.VERSION.SDK_INT,
            device = "${Build.MANUFACTURER} ${Build.MODEL}",
            locale = resources.configuration.locales[0].toLanguageTag(),
            accounts = active?.accounts?.size ?: 0,
            damagedAccounts = active?.damaged?.size ?: 0,
            profiles = (active?.profiles as? Profiles.Ready)?.list?.size,
            sessionState = state::class.simpleName.orEmpty(),
            appLock = graph.session.appLockEnabled,
            sessionOnly = graph.session.sessionOnly,
            online = reading.connected,
            privateDns = dns?.describe() ?: "not read, no profile selected",
            crashReports = graph.telemetry.enabled,
            lastCrash = graph.telemetry.lastCrash(),
        )
        val text = diagnostics.render(graph.telemetry.scrubber())
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        startActivity(Intent.createChooser(send, getString(R.string.diagnostics_share)))
    }

    /** The kind of Private DNS setting, without the hostname. */
    private fun PrivateDnsStatus.describe(): String = when (this) {
        PrivateDnsStatus.NoNetwork -> "no network"
        PrivateDnsStatus.Off -> "off"
        PrivateDnsStatus.Automatic -> "automatic"
        is PrivateDnsStatus.Hostname -> "hostname, ${match.name}, ${if (working) "working" else "not working"}"
    }

    override fun setSummary(frequency: SummaryFrequency) {
        graph.preferences.summaryFrequency = frequency.name
        graph.preferences.lastSummaryAt = 0L
        alertsChanged()
    }

    override fun setPrivateDnsAlert(enabled: Boolean) {
        graph.preferences.privateDnsAlert = enabled
        // Start from the current state, so turning it on while Private DNS is off does not alert.
        val reading = graph.privateDns.current()
        val selected = ((graph.session.state.value as? SessionState.Active)?.profiles as? Profiles.Ready)?.selected
        graph.preferences.privateDnsWasOn = selected != null && PrivateDnsStatus.classify(reading.connected, reading.serverName, reading.active, reading.validated, selected.id)
            .let { it is PrivateDnsStatus.Hostname && it.match == HostnameMatch.ThisProfile && it.working }
        alertsChanged()
    }

    override fun unwatch(domain: String) {
        graph.preferences.watchedDomains -= domain
        alertsChanged()
    }

    /** Settings that start or stop the background check changed. */
    fun alertsChanged() {
        alertsVersion++
        Alerts.sync(this, graph)
        if (!graph.notifier.allowed) requestNotifications()
    }

    override fun requestNotifications() {
        val permanentlyRefused = graph.preferences.notificationsAsked &&
            !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (permanentlyRefused || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            // Refused twice, or granted with the app's notifications turned off: only the system settings can change it.
            startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
        } else {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun setWidgetShowsNames(show: Boolean) {
        graph.setWidgetShowsNames(show)
        widgetNames = show
    }

    override fun pinShortcut(screen: Screen) {
        val route = routeOf(screen) ?: return
        if (!graph.shortcuts.pin(route.first, route.second)) {
            Toast.makeText(this, R.string.shortcut_failed, Toast.LENGTH_SHORT).show()
        }
    }

    override fun screenShown(screen: Screen) {
        val route = routeOf(screen) ?: return
        val publish = graph.publishRecentShortcuts()
        lifecycleScope.launch(Dispatchers.IO) { graph.shortcuts.visited(route.first, route.second, publish) }
    }

    /** The route and profile name of [screen] for the selected profile, if it is a profile screen. */
    private fun routeOf(screen: Screen): Pair<ShortcutRoute, String>? {
        val destination = screen.destination ?: return null
        val active = graph.session.state.value as? SessionState.Active ?: return null
        val profile = (active.profiles as? Profiles.Ready)?.selected ?: return null
        return ShortcutRoute(active.account.id, profile.id, destination) to profile.name
    }

    override fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addCategory(Intent.CATEGORY_BROWSABLE))
        } catch (_: ActivityNotFoundException) {
            // No browser. Nothing useful to do.
        }
    }
}
