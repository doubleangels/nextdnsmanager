package com.doubleangels.nextdnsmanagement.widget

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import com.doubleangels.nextdnsmanagement.NextDnsApplication
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.core.vault.VaultResult
import com.doubleangels.nextdnsmanagement.core.widget.WidgetRows
import com.doubleangels.nextdnsmanagement.design.components.copyText
import kotlinx.coroutines.launch

/**
 * Handles widget taps with no UI of its own. Not exported: only the app's own
 * pending intents reach it. Their extras are still checked against the profile
 * index, so a stale widget never copies a profile that is gone.
 */
class WidgetActionActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        when (intent?.action) {
            ProfileWidget.ACTION_COPY -> copyHostname(intent)
            ACTION_SETTINGS -> openNetworkSettings(this)
        }
        finish()
    }

    private fun copyHostname(intent: Intent) {
        val graph = (application as NextDnsApplication).graph
        val view = (graph.vault.readIndex() as? VaultResult.Ok)?.value
        val hostname = view?.let {
            WidgetRows.hostnameFor(it, intent.getStringExtra(ProfileWidget.EXTRA_ACCOUNT), intent.getStringExtra(ProfileWidget.EXTRA_PROFILE))
        }
        if (hostname == null) {
            Toast.makeText(this, if (view == null) R.string.widget_unavailable else R.string.widget_profile_gone, Toast.LENGTH_SHORT).show()
            graph.scope.launch { ProfileWidget.updateAll(applicationContext, graph) }
            return
        }
        copyText(getString(R.string.setup_dot), hostname, sensitive = true)
        openNetworkSettings(this)
    }

    companion object {
        const val ACTION_SETTINGS: String = "com.doubleangels.nextdnsmanagement.widget.SETTINGS"

        /** Android has no public screen for Private DNS alone, so this opens Network and internet. */
        fun openNetworkSettings(context: Context) {
            try {
                context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: ActivityNotFoundException) {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }
}
