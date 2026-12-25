package com.doubleangels.nextdnsmanagement.platform.net

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** The raw Private DNS facts of the default network. `PrivateDnsStatus.classify` in `:core` turns them into a state. */
public data class PrivateDnsReading(
    val connected: Boolean,
    val serverName: String?,
    val active: Boolean,
    val validated: Boolean,
)

/**
 * Reads Private DNS from public `LinkProperties` APIs, with no permission
 * (section 6.5). The app never changes the setting (D13).
 */
public class PrivateDns(context: Context) {
    private val manager = context.getSystemService(ConnectivityManager::class.java)

    /** The current reading, then a new one each time the default network or its DNS changes. */
    public val readings: Flow<PrivateDnsReading> = callbackFlow {
        trySend(read(manager.activeNetwork))
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
                trySend(read(network, linkProperties = linkProperties))
            }

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                trySend(read(network, capabilities = capabilities))
            }

            override fun onLost(network: Network) {
                trySend(NONE)
            }
        }
        manager.registerDefaultNetworkCallback(callback)
        awaitClose { manager.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()

    /** One reading now, for the widget, which runs while the app is closed. */
    public fun current(): PrivateDnsReading = read(manager.activeNetwork)

    private fun read(
        network: Network?,
        linkProperties: LinkProperties? = network?.let(manager::getLinkProperties),
        capabilities: NetworkCapabilities? = network?.let(manager::getNetworkCapabilities),
    ): PrivateDnsReading {
        if (network == null || linkProperties == null) return NONE
        return PrivateDnsReading(
            connected = true,
            serverName = linkProperties.privateDnsServerName,
            active = linkProperties.isPrivateDnsActive,
            validated = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true,
        )
    }

    private companion object {
        val NONE = PrivateDnsReading(connected = false, serverName = null, active = false, validated = false)
    }
}
