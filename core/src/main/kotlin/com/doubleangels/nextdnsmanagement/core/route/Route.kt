package com.doubleangels.nextdnsmanagement.core.route

import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.validation.Validation
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError

/** A screen of a profile. The wire names appear in pinned shortcuts, so they never change. */
public enum class Destination(public val wire: String) {
    Overview("overview"),
    Logs("logs"),
    Denylist("denylist"),
    Allowlist("allowlist"),
    Security("security"),
    Privacy("privacy"),
    Parental("parental"),
    Settings("settings"),
    Setup("setup"),
    Sharing("sharing"),
    ;

    public companion object {
        public fun fromWire(value: String): Destination? = entries.firstOrNull { it.wire == value }
    }
}

/** Where a shortcut, widget or the back stack points: one screen of one profile of one account. */
public data class Route(val account: AccountId, val profile: ProfileId, val destination: Destination)

/**
 * The string form of a [Route] for shortcut and widget intents:
 * `v1/<accountId>/<profileId>/<destination>`.
 *
 * Intents can be crafted by other apps, so [decode] is strict and [resolve]
 * checks the result against what is actually stored.
 */
public object RouteCodec {
    private const val VERSION = "v1"
    private const val MAX_LENGTH = 200

    public fun encode(route: Route): String =
        "$VERSION/${route.account.value}/${route.profile.value}/${route.destination.wire}"

    public fun decode(text: String?): Validation<Route> {
        if (text.isNullOrEmpty()) return Validation.Invalid(ValidationError.Empty)
        if (text.length > MAX_LENGTH) return Validation.Invalid(ValidationError.TooLong)
        val parts = text.split('/')
        if (parts.size != 4 || parts[0] != VERSION) return Validation.Invalid(ValidationError.InvalidFormat)
        if (parts.any { it == "." || it == ".." }) return Validation.Invalid(ValidationError.PathTraversal)
        val account = AccountId.parse(parts[1]) as? Validation.Valid
            ?: return Validation.Invalid(ValidationError.InvalidFormat)
        val profile = ProfileId.parse(parts[2]) as? Validation.Valid
            ?: return Validation.Invalid(ValidationError.InvalidFormat)
        // A profile ID with surrounding spaces is not one the app wrote.
        if (profile.value.value != parts[2]) return Validation.Invalid(ValidationError.InvalidFormat)
        // An unknown screen, for example from a newer app version, opens Overview.
        val destination = Destination.fromWire(parts[3]) ?: Destination.Overview
        return Validation.Valid(Route(account.value, profile.value, destination))
    }

    /**
     * Checks a decoded route against the stored accounts and their profiles.
     * Returns the route if both exist, the account's first profile on Overview if
     * only the account exists, and null otherwise, which means "open the default screen".
     */
    public fun resolve(route: Route, known: Map<AccountId, List<ProfileId>>): Route? {
        val profiles = known[route.account] ?: return null
        if (route.profile in profiles) return route
        val first = profiles.firstOrNull() ?: return null
        return Route(route.account, first, Destination.Overview)
    }
}
