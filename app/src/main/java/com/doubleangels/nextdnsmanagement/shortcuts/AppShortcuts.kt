package com.doubleangels.nextdnsmanagement.shortcuts

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.os.PersistableBundle
import com.doubleangels.nextdnsmanagement.MainActivity
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.core.shortcut.ShortcutRoute
import com.doubleangels.nextdnsmanagement.core.shortcut.ShortcutRoutes
import com.doubleangels.nextdnsmanagement.core.vault.IndexView
import com.doubleangels.nextdnsmanagement.shell.Screen

/**
 * Launcher shortcuts (#604): any profile screen can be pinned, and recent ones
 * are offered as dynamic shortcuts. Shortcuts open `MainActivity` with a route
 * that it validates again, after app lock.
 */
class AppShortcuts(private val context: Context) {
    private val manager: ShortcutManager = context.getSystemService(ShortcutManager::class.java)

    val canPin: Boolean get() = manager.isRequestPinShortcutSupported

    /** Asks the launcher to pin [route]. The launcher shows its own confirmation. */
    fun pin(route: ShortcutRoute, profileName: String): Boolean {
        val info = info(route, profileName) ?: return false
        // A profile that was removed and is known again would otherwise stay disabled.
        manager.enableShortcuts(listOf(route.id))
        return try {
            manager.requestPinShortcut(info, null)
        } catch (_: IllegalArgumentException) {
            false
        } catch (_: IllegalStateException) {
            false
        }
    }

    /** Records a visit. With [publish], the screen also becomes a recent shortcut. */
    fun visited(route: ShortcutRoute, profileName: String, publish: Boolean) {
        if (publish) info(route, profileName)?.let(manager::pushDynamicShortcut)
        manager.reportShortcutUsed(route.id)
    }

    /**
     * Brings the launcher in line with the profile index: shortcuts of removed
     * accounts or profiles are disabled with an explanation, renamed profiles get
     * new labels, and recent shortcuts go while names may not show (section 7.2).
     */
    fun cleanup(view: IndexView, publishRecent: Boolean) {
        if (!publishRecent) manager.removeAllDynamicShortcuts()
        val held = (manager.pinnedShortcuts + manager.dynamicShortcuts).filter { it.isEnabled }
        val plan = ShortcutRoutes.cleanup(held.associate { it.id to it.extras?.getString(EXTRA_NAME) }, view)
        if (plan.disable.isNotEmpty()) manager.disableShortcuts(plan.disable, context.getString(R.string.shortcut_disabled))
        val renamed = plan.renamed.mapNotNull { (id, name) -> ShortcutRoutes.fromId(id)?.let { info(it, name) } }
        if (renamed.isNotEmpty()) manager.updateShortcuts(renamed)
    }

    private fun info(route: ShortcutRoute, profileName: String): ShortcutInfo? {
        val screen = Screen.fromDestination(route.destination) ?: return null
        val label = context.getString(R.string.shortcut_label, context.getString(screen.label ?: return null), profileName)
        val intent = Intent(context, MainActivity::class.java)
            .setAction(ACTION_OPEN)
            .putExtra(EXTRA_ACCOUNT, route.account.value)
            .putExtra(EXTRA_PROFILE, route.profile.value)
            .putExtra(EXTRA_DESTINATION, route.destination)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return ShortcutInfo.Builder(context, route.id)
            .setShortLabel(label)
            .setLongLabel(label)
            .setIcon(Icon.createWithResource(context, R.mipmap.ic_launcher))
            .setIntent(intent)
            .setExtras(PersistableBundle().apply { putString(EXTRA_NAME, profileName) })
            .build()
    }

    companion object {
        const val ACTION_OPEN: String = "com.doubleangels.nextdnsmanagement.shortcut.OPEN"
        const val EXTRA_ACCOUNT: String = "account"
        const val EXTRA_PROFILE: String = "profile"
        const val EXTRA_DESTINATION: String = "destination"
        private const val EXTRA_NAME = "profileName"
    }
}
