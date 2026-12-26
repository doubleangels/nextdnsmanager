package com.doubleangels.nextdnsmanagement

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ComposeUiFlags
import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.doubleangels.nextdnsmanagement.platform.legacy.LegacyData

open class NextDnsApplication : Application() {

    lateinit var graph: AppGraph
        private set

    private var started = 0

    override fun onCreate() {
        super.onCreate()
        // Compose gives focus to the first focusable element of a new screen. On the lists that is
        // the domain field, which opened the keyboard without a tap. Focus now waits for the user.
        @OptIn(ExperimentalComposeUiApi::class)
        ComposeUiFlags.isInitialFocusOnFocusableAvailable = false
        graph = createGraph()
        graph.telemetry.start()
        graph.notifier.createChannels()
        if (!graph.preferences.legacyDataRemoved) {
            if (LegacyData.remove(this)) graph.preferences.showUpgradeNotice = true
            graph.preferences.legacyDataRemoved = true
        }
        graph.session.start()
        registerActivityLifecycleCallbacks(Foreground())
        // Starts or stops the background check to match the alert settings and widgets.
        runCatching { com.doubleangels.nextdnsmanagement.alerts.Alerts.sync(this, graph) }
    }

    /** UI tests override this to put a fake profile directory in place of the API. */
    protected open fun createGraph(): AppGraph = AppGraph(this)

    /** True while one of the app's activities is started. */
    val inForeground: Boolean get() = started > 0

    /**
     * Drives app lock from the activity lifecycle. `onActivityStarted` runs before the
     * first frame, so returning after the timeout shows the lock screen straight away,
     * never a frame of content (H6). The background time comes from `elapsedRealtime`.
     */
    private inner class Foreground : ActivityLifecycleCallbacks {
        override fun onActivityStarted(activity: Activity) {
            if (started++ == 0 && !graph.authenticating) graph.session.onForeground()
        }

        override fun onActivityStopped(activity: Activity) {
            started--
            if (started == 0 && !activity.isChangingConfigurations && !graph.authenticating) graph.session.onBackground()
        }

        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
        override fun onActivityResumed(activity: Activity) = Unit
        override fun onActivityPaused(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) = Unit
    }
}
