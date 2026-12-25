package com.doubleangels.nextdnsmanagement.core.setup

import com.doubleangels.nextdnsmanagement.core.model.DeviceName
import com.doubleangels.nextdnsmanagement.core.model.Endpoints
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull

/** What the Private DNS setting of the default network says, read from public `LinkProperties` APIs (section 6.5). */
public sealed interface PrivateDnsStatus {
    /** No default network, so there is nothing to read. */
    public data object NoNetwork : PrivateDnsStatus

    /**
     * Not in use. Either the setting is off, or it is Automatic on a network
     * whose DNS server does not offer encryption: Android reports both the same way.
     */
    public data object Off : PrivateDnsStatus

    /** Automatic, encrypting to the network's own DNS server, which is not NextDNS unless that server is. */
    public data object Automatic : PrivateDnsStatus

    /** A hostname is set. [working] is false when the network fails validation through it (#698). */
    public data class Hostname(val hostname: String, val working: Boolean, val match: HostnameMatch) : PrivateDnsStatus

    public companion object {
        private const val SUFFIX = ".dns.nextdns.io"

        /**
         * [serverName] is `LinkProperties.getPrivateDnsServerName()`, set only in
         * hostname mode. [active] is `isPrivateDnsActive()`, and [validated] says
         * whether the network has `NET_CAPABILITY_VALIDATED`.
         */
        public fun classify(
            connected: Boolean,
            serverName: String?,
            active: Boolean,
            validated: Boolean,
            profile: ProfileId,
        ): PrivateDnsStatus {
            if (!connected) return NoNetwork
            val name = serverName?.trim()?.trimEnd('.')?.lowercase()?.takeIf { it.isNotEmpty() }
            return when {
                name != null -> Hostname(name, working = active && validated, match = matchClean(name, profile))
                active -> Automatic
                else -> Off
            }
        }

        /** How a Private DNS hostname relates to [profile]. [name] may carry a trailing dot or capitals. */
        public fun match(name: String, profile: ProfileId): HostnameMatch {
            return matchClean(name.trim().trimEnd('.').lowercase(), profile)
        }

        private fun matchClean(name: String, profile: ProfileId): HostnameMatch {
            if (!name.endsWith(SUFFIX)) return HostnameMatch.NotNextDns
            val label = name.removeSuffix(SUFFIX)
            if ('.' in label || label.isEmpty()) return HostnameMatch.NotNextDns
            val id = profile.value.lowercase()
            return if (label == id || label.endsWith("-$id")) HostnameMatch.ThisProfile else HostnameMatch.OtherProfile
        }
    }
}

/** How a Private DNS hostname relates to the selected profile. */
public enum class HostnameMatch { ThisProfile, OtherProfile, NotNextDns }

/** The ways to reach a profile, built by the app from a validated profile ID and an optional device name. */
public data class ProfileEndpoints(
    val id: String,
    /** DNS-over-TLS and Android Private DNS. Null only when the device name makes the label too long. */
    val dotHostname: String?,
    /** DNS-over-HTTPS. */
    val dohUrl: String,
) {
    public companion object {
        private const val DOH = "https://dns.nextdns.io/"

        /**
         * The device name appears in the logs. In both forms spaces become `--`,
         * which NextDNS shows as spaces again.
         */
        public fun of(profile: ProfileId, device: DeviceName? = null): ProfileEndpoints = ProfileEndpoints(
            id = profile.value,
            dotHostname = Endpoints.dotHostname(profile, device).valueOrNull(),
            dohUrl = DOH + profile.value + (device?.let { "/" + it.dnsLabel } ?: ""),
        )
    }
}
