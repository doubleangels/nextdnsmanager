package com.doubleangels.nextdnsmanagement.diagnostics

import android.content.Context
import com.doubleangels.nextdnsmanagement.BuildConfig
import com.doubleangels.nextdnsmanagement.core.diagnostics.CrashRecorder
import com.doubleangels.nextdnsmanagement.core.diagnostics.Scrubber
import com.doubleangels.nextdnsmanagement.platform.prefs.AppPreferences
import io.sentry.Sentry
import io.sentry.SentryEvent
import io.sentry.android.core.SentryAndroid
import java.io.File

/**
 * Crash reporting, off until the user turns it on (section 7.1). Sentry's
 * content providers are removed from the manifest, so nothing starts and
 * nothing is sent before opt-in. Every event goes through [Scrubber] and keeps
 * only the exception, the stack trace and the app and OS versions. No query, domain,
 * profile, device or account data is ever attached: there are no breadcrumbs, no
 * screenshots, no session replay, no performance tracing and no user.
 */
class Telemetry(context: Context, private val preferences: AppPreferences, private val known: () -> Collection<String>) {
    private val appContext = context.applicationContext
    private val crashFile = File(appContext.noBackupFilesDir, CRASH_FILE)

    /** False for builds without a DSN. Then the setting is hidden. */
    val available: Boolean get() = BuildConfig.SENTRY_DSN.isNotEmpty()

    val enabled: Boolean get() = available && preferences.crashReports

    /** Installs the crash recorder, and Sentry if the user opted in. Call once, at process start. */
    fun start() {
        Thread.setDefaultUncaughtExceptionHandler(
            CrashRecorder(Thread.getDefaultUncaughtExceptionHandler(), ::scrubber) { crashFile.writeText(it) },
        )
        if (enabled) startSentry()
    }

    fun setEnabled(on: Boolean) {
        preferences.crashReports = on
        if (on && available) startSentry() else Sentry.close()
    }

    /** The scrubbed stack trace of the last crash, kept on this device for the diagnostics export. */
    fun lastCrash(): String? = crashFile.takeIf { it.isFile }?.runCatching { readText() }?.getOrNull()

    /** Part of "sign out and wipe". */
    fun wipe() {
        crashFile.delete()
        setEnabled(false)
    }

    fun scrubber(): Scrubber = Scrubber(runCatching(known).getOrDefault(emptyList()))

    private fun startSentry() {
        if (Sentry.isEnabled()) return
        SentryAndroid.init(appContext) { options ->
            options.dsn = BuildConfig.SENTRY_DSN
            options.release = "${BuildConfig.APPLICATION_ID}@${BuildConfig.VERSION_NAME}+${BuildConfig.VERSION_CODE}"
            options.isEnableAutoSessionTracking = false
            options.maxBreadcrumbs = 0
            options.isAttachScreenshot = false
            options.isAttachViewHierarchy = false
            options.isAttachThreads = false
            options.isEnableRootCheck = false
            options.isEnableActivityLifecycleBreadcrumbs = false
            options.isEnableAppLifecycleBreadcrumbs = false
            options.isEnableAppComponentBreadcrumbs = false
            options.isEnableSystemEventBreadcrumbs = false
            options.isEnableNetworkEventBreadcrumbs = false
            options.isEnableUserInteractionBreadcrumbs = false
            options.isEnableUserInteractionTracing = false
            options.isEnableAutoActivityLifecycleTracing = false
            options.isEnableActivityLifecycleTracingAutoFinish = false
            options.isEnableFramesTracking = false
            options.isCollectAdditionalContext = false
            options.isEnableScopeSync = false
            options.tracesSampleRate = null
            // Off by default today. Set so that a future SDK default cannot turn them on.
            options.isSendDefaultPii = false
            options.profilesSampleRate = null
            options.sessionReplay.sessionSampleRate = 0.0
            options.sessionReplay.onErrorSampleRate = 0.0
            options.logs.isEnabled = false
            options.isEnableAppStartProfiling = false
            options.setBeforeSend { event, _ -> scrub(event) }
        }
    }

    /** Visible for tests. */
    internal fun scrub(event: SentryEvent): SentryEvent {
        val scrubber = scrubber()
        event.message?.let { message ->
            message.formatted = message.formatted?.let(scrubber::scrub)
            message.message = message.message?.let(scrubber::scrub)
            message.params = null
        }
        event.exceptions?.forEach { it.value = it.value?.let(scrubber::scrub) }
        event.breadcrumbs = null
        event.request = null
        event.user = null
        event.serverName = null
        event.tags = null
        event.extras = null
        // Only the app and OS versions and the runtime stay: no device model, locale, time zone or
        // permissions, so a report says what broke and nothing about who it happened to.
        event.contexts.remove("device")
        event.contexts.remove("culture")
        event.contexts.app?.let { app ->
            app.permissions = null
            app.viewNames = null
            app.deviceAppHash = null
        }
        event.environment = null
        event.threads?.forEach { it.name = null }
        return event
    }

    private companion object {
        const val CRASH_FILE = "last_crash.txt"
    }
}
