package com.doubleangels.nextdnsmanagement.tile

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.doubleangels.nextdnsmanagement.MainActivity
import com.doubleangels.nextdnsmanagement.NextDnsApplication
import com.doubleangels.nextdnsmanagement.R

/**
 * A Quick Settings tile: on when this phone's Private DNS uses NextDNS and works, off
 * otherwise, with the state in words under the label. A tap opens the live Logs, the
 * fastest way to see what a misbehaving app is being blocked on.
 */
class LogsTile : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val tile = qsTile ?: return
        val reading = (application as NextDnsApplication).graph.privateDns.current()
        val nextdns = reading.serverName?.lowercase()?.let { it == NEXTDNS_HOST || it.endsWith(".$NEXTDNS_HOST") } == true
        val protected = nextdns && reading.active && reading.validated
        tile.state = if (protected) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.tile_label)
        tile.subtitle = getString(
            when {
                !reading.connected -> R.string.tile_offline
                protected -> R.string.tile_protected
                nextdns -> R.string.tile_failing
                else -> R.string.tile_not_protected
            },
        )
        tile.icon = Icon.createWithResource(this, R.drawable.ic_widget_shield)
        tile.updateTile()
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java)
            .setAction(ACTION_OPEN_LOGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(intent)
        }
    }

    companion object {
        const val ACTION_OPEN_LOGS = "com.doubleangels.nextdnsmanagement.action.OPEN_LOGS"
        private const val NEXTDNS_HOST = "dns.nextdns.io"
    }
}
