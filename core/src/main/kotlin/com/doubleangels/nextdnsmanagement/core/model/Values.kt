package com.doubleangels.nextdnsmanagement.core.model

import com.doubleangels.nextdnsmanagement.core.text.SafeText
import com.doubleangels.nextdnsmanagement.core.validation.DomainName
import com.doubleangels.nextdnsmanagement.core.validation.IpLiteral
import com.doubleangels.nextdnsmanagement.core.validation.Validation
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull

/** A profile name. The API allows 1 to 255 characters. */
@JvmInline
public value class ProfileName private constructor(public val value: String) {
    override fun toString(): String = value

    public companion object {
        public const val MAX_LENGTH: Int = 255

        public fun parse(input: String): Validation<ProfileName> {
            val text = SafeText.singleLine(input)
            val length = text.codePointCount(0, text.length)
            return when {
                text.isEmpty() -> Validation.Invalid(ValidationError.Empty)
                length > MAX_LENGTH -> Validation.Invalid(ValidationError.TooLong)
                else -> Validation.Valid(ProfileName(text))
            }
        }
    }
}

/** An email address for a sharing invite. Deliberately simple: the server has the final say. */
@JvmInline
public value class InviteEmail private constructor(public val value: String) {
    override fun toString(): String = value

    public companion object {
        public fun parse(input: String): Validation<InviteEmail> {
            val text = SafeText.strip(input).trim()
            if (text.isEmpty()) return Validation.Invalid(ValidationError.Empty)
            if (text.length > 254) return Validation.Invalid(ValidationError.TooLong)
            val at = text.lastIndexOf('@')
            if (at <= 0 || at == text.lastIndex || text.indexOf('@') != at) {
                return Validation.Invalid(ValidationError.InvalidFormat)
            }
            val local = text.substring(0, at)
            if (local.length > 64 || local.any { it.isWhitespace() || it.code < 0x20 || it in "<>()[]\\,;:\"" }) {
                return Validation.Invalid(ValidationError.InvalidCharacters)
            }
            val domain = DomainName.parse(text.substring(at + 1)).valueOrNull()
                ?: return Validation.Invalid(ValidationError.InvalidFormat)
            return Validation.Valid(InviteEmail("$local@${domain.ascii}"))
        }
    }
}

/** A member's role on a shared profile. Unknown roles from the server are kept, not dropped. */
public sealed interface Role {
    public val wire: String

    public data object Owner : Role { override val wire: String = "owner" }
    public data object Editor : Role { override val wire: String = "editor" }
    public data object Viewer : Role { override val wire: String = "viewer" }
    public data class Unknown(override val wire: String) : Role

    /** Owners and editors can change the profile. Anything unknown is treated as read-only. */
    public val canEdit: Boolean get() = this == Owner || this == Editor

    public companion object {
        public fun fromWire(value: String): Role = when (value) {
            "owner" -> Owner
            "editor" -> Editor
            "viewer" -> Viewer
            else -> Unknown(value)
        }

        /** Roles that can be given in an invite. */
        public val invitable: List<Role> = listOf(Editor, Viewer)
    }
}

/**
 * A device name for NextDNS endpoints. In a DoT hostname, spaces become `--`,
 * so "John Router" gives `John--Router-<profile>.dns.nextdns.io`.
 */
@JvmInline
public value class DeviceName private constructor(public val value: String) {
    override fun toString(): String = value

    /** The form used inside a DNS label. */
    public val dnsLabel: String get() = value.replace(" ", "--")

    public companion object {
        private val ALLOWED = Regex("[A-Za-z0-9 -]+")

        public fun parse(input: String): Validation<DeviceName> {
            val text = SafeText.singleLine(input)
            return when {
                text.isEmpty() -> Validation.Invalid(ValidationError.Empty)
                !ALLOWED.matches(text) -> Validation.Invalid(ValidationError.InvalidCharacters)
                text.startsWith("-") || text.endsWith("-") -> Validation.Invalid(ValidationError.InvalidFormat)
                text.replace(" ", "--").length > 50 -> Validation.Invalid(ValidationError.TooLong)
                else -> Validation.Valid(DeviceName(text))
            }
        }
    }
}

/** NextDNS hostnames built by the app, never typed free-form. */
public object Endpoints {
    private const val DOT_SUFFIX = ".dns.nextdns.io"

    /** `<profile>.dns.nextdns.io`, or `<device>-<profile>.dns.nextdns.io` with a device name. */
    public fun dotHostname(profile: ProfileId, device: DeviceName? = null): Validation<String> {
        val label = if (device == null) profile.value else "${device.dnsLabel}-${profile.value}"
        if (label.length > 63) return Validation.Invalid(ValidationError.LabelTooLong)
        return Validation.Valid(label + DOT_SUFFIX)
    }
}

/** A rewrite answer: an IP address or a hostname (CNAME). */
public sealed interface RewriteAnswer {
    public val wire: String

    public data class Ipv4(override val wire: String) : RewriteAnswer
    public data class Ipv6(override val wire: String) : RewriteAnswer
    public data class Hostname(val domain: DomainName) : RewriteAnswer {
        override val wire: String get() = domain.ascii
    }

    public companion object {
        public fun parse(input: String): Validation<RewriteAnswer> {
            val text = SafeText.strip(input).trim()
            if (text.isEmpty()) return Validation.Invalid(ValidationError.Empty)
            if (IpLiteral.isIpv4(text)) return Validation.Valid(Ipv4(text))
            val bare = text.removePrefix("[").removeSuffix("]")
            if (IpLiteral.isIpv6(bare)) return Validation.Valid(Ipv6(bare.lowercase()))
            return when (val domain = DomainName.parse(text, minLabels = 1)) {
                is Validation.Valid -> Validation.Valid(Hostname(domain.value))
                is Validation.Invalid -> domain
            }
        }
    }
}

/** Log retention, limited to the values the API accepts. */
/** Where logs are stored. The API takes these three and refuses others with `enum` (finding 21). */
public enum class LogLocation(public val wire: String) {
    UnitedStates("us"),
    EuropeanUnion("eu"),
    Switzerland("ch"),
    ;

    public companion object {
        public fun fromWire(value: String?): LogLocation? = entries.firstOrNull { it.wire == value }
    }
}

public enum class LogRetention(public val seconds: Long) {
    OneHour(3_600),
    SixHours(21_600),
    OneDay(86_400),
    OneWeek(604_800),
    OneMonth(2_592_000),
    ThreeMonths(7_776_000),
    SixMonths(15_552_000),
    OneYear(31_536_000),
    TwoYears(63_072_000),
    ;

    public companion object {
        public fun fromSeconds(seconds: Long): LogRetention? = entries.firstOrNull { it.seconds == seconds }
    }
}
