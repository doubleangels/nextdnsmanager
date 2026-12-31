package com.doubleangels.nextdnsmanagement.shell

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView

/**
 * Who wants the window secure: app lock for the whole app, and each screen that shows or
 * takes an API key. Secure means `FLAG_SECURE` (no screenshots, screen recording or Recents
 * thumbnail). Key screens also drop touches that pass through another app's overlay, so a
 * tapjacking overlay cannot press their buttons. That filter stays off elsewhere, where it
 * would only break screen dimmers.
 */
object SecureWindow {
    private var appLock = true
    private var keyScreens = 0

    fun setAppLock(activity: Activity, on: Boolean) {
        appLock = on
        apply(activity)
    }

    internal fun enter(activity: Activity) {
        keyScreens++
        apply(activity)
    }

    internal fun leave(activity: Activity) {
        keyScreens = (keyScreens - 1).coerceAtLeast(0)
        apply(activity)
    }

    private fun apply(activity: Activity) {
        val secure = appLock || keyScreens > 0
        if (secure) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        activity.setRecentsScreenshotEnabled(!secure)
        activity.window.decorView.filterTouchesWhenObscured = keyScreens > 0
    }
}

/** Keeps the window secure while this screen shows. For screens that show or take an API key. */
@Composable
fun SecureScreen() {
    val view = LocalView.current
    DisposableEffect(view) {
        val activity = view.context.findActivity()
        activity?.let(SecureWindow::enter)
        onDispose { activity?.let(SecureWindow::leave) }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
