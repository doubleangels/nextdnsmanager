package com.doubleangels.nextdnsmanagement

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.os.CancellationSignal
import android.view.ViewTreeObserver
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.net.toUri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.doubleangels.nextdnsmanagement.core.model.ApiKey
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.core.session.AccountResult
import com.doubleangels.nextdnsmanagement.core.session.LockTimeout
import com.doubleangels.nextdnsmanagement.core.session.SessionState
import com.doubleangels.nextdnsmanagement.core.validation.Validation
import com.doubleangels.nextdnsmanagement.design.AppTheme
import com.doubleangels.nextdnsmanagement.platform.auth.AuthResult
import com.doubleangels.nextdnsmanagement.platform.locale.AppLocales
import com.doubleangels.nextdnsmanagement.shell.AppRoot
import com.doubleangels.nextdnsmanagement.shell.AppSettingsState
import com.doubleangels.nextdnsmanagement.shell.OnboardingError
import com.doubleangels.nextdnsmanagement.shell.ShellActions
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity(), ShellActions {

    private val app: NextDnsApplication get() = application as NextDnsApplication
    private val graph: AppGraph get() = app.graph

    /** The open authentication prompt, if any. Only one at a time. */
    private var prompt: CancellationSignal? = null

    /** Set once the lock screen has prompted by itself, so a dismissed prompt is not shown again at once. */
    private var autoPrompted = false

    /** Bumped on resume, so settings that depend on the device (screen lock, language) are read again. */
    private var resumeCount by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Secure until the vault says app lock is off, so nothing leaks before the state is known.
        applySecureWindow(true)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        keepSplashWhileInitializing()

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                graph.session.state.collect { state ->
                    if (state !is SessionState.Initializing) applySecureWindow(graph.session.appLockEnabled)
                    if (state !is SessionState.Locked) autoPrompted = false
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
            val settings = remember(state, resumeCount) {
                AppSettingsState(
                    appLock = graph.session.appLockEnabled,
                    canUseLock = graph.deviceAuth.canAuthenticate(),
                    timeout = graph.session.lockTimeout,
                    language = graph.locales.current,
                    languages = AppLocales.SUPPORTED,
                )
            }
            AppTheme {
                AppRoot(state, online, settings, this)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeCount++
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

    override suspend fun addAccount(input: String): OnboardingError? {
        val key = when (val parsed = ApiKey.parse(input)) {
            is Validation.Valid -> parsed.value
            is Validation.Invalid -> return OnboardingError.Format
        }
        return when (val result = graph.session.addAccount(key)) {
            is AccountResult.Done, is AccountResult.AlreadyAdded -> null
            is AccountResult.Failed -> if (result.error == AppError.KeyRejected) OnboardingError.Rejected else OnboardingError.Network
            is AccountResult.StorageFailed, AccountResult.NotReady, AccountResult.NoSharedProfiles -> OnboardingError.Storage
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

    override fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addCategory(Intent.CATEGORY_BROWSABLE))
        } catch (_: ActivityNotFoundException) {
            // No browser. Nothing useful to do.
        }
    }
}
