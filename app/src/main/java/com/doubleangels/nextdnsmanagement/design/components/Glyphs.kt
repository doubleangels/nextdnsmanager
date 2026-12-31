package com.doubleangels.nextdnsmanagement.design.components

import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Sailing
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.NoAdultContent
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhoneIphone
import androidx.compose.material.icons.rounded.PlaylistRemove
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TabletAndroid
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.doubleangels.nextdnsmanagement.design.AppTheme
import com.doubleangels.nextdnsmanagement.design.favicon.DomainIcon

/** What kind of device a name or model describes, for its glyph. */
enum class DeviceKind { Iphone, Phone, Tablet, Laptop, Desktop, Tv, Console, Speaker, Watch, Router, Other }

private val kindWords: List<Pair<DeviceKind, List<String>>> = listOf(
    DeviceKind.Watch to listOf("watch", "wear", "fitbit", "garmin"),
    DeviceKind.Iphone to listOf("iphone"),
    DeviceKind.Tablet to listOf("ipad", "tablet", "tab ", "galaxy tab", "fire hd", "kindle"),
    DeviceKind.Tv to listOf(" tv", "tv ", "television", "chromecast", "roku", "fire tv", "firetv", "shield", "bravia", "apple tv", "appletv", "android tv", "webos", "tizen", "living room"),
    DeviceKind.Console to listOf("xbox", "playstation", "ps4", "ps5", "nintendo", "switch", "steam deck", "steamdeck"),
    DeviceKind.Speaker to listOf("homepod", "echo", "alexa", "sonos", "nest audio", "nest mini", "home mini", "speaker"),
    DeviceKind.Router to listOf("router", "gateway", "openwrt", "pfsense", "opnsense", "unifi", "mikrotik", "edgerouter", "fritz", "asus rt"),
    DeviceKind.Laptop to listOf("macbook", "laptop", "notebook", "thinkpad", "chromebook", "surface laptop", "xps", "zenbook"),
    DeviceKind.Desktop to listOf("imac", "mac mini", "mac studio", "mac pro", "desktop", "windows", " pc", "pc ", "linux", "workstation", "server"),
    DeviceKind.Phone to listOf("pixel", "galaxy", "phone", "android", "oneplus", "xiaomi", "redmi", "motorola", "moto ", "nothing", "oppo", "vivo", "huawei", "sony xperia", "xperia"),
)

/** Guesses the device kind from its model first, then its name. Unknown gives [DeviceKind.Other]. */
fun deviceKind(name: String?, model: String? = null): DeviceKind {
    for (text in listOfNotNull(model, name)) {
        val padded = " ${text.lowercase()} "
        kindWords.firstOrNull { (_, words) -> words.any { padded.contains(it) } }?.let { return it.first }
    }
    return DeviceKind.Other
}

fun DeviceKind.icon(): ImageVector = when (this) {
    DeviceKind.Iphone -> Icons.Rounded.PhoneIphone
    DeviceKind.Phone -> Icons.Rounded.PhoneAndroid
    DeviceKind.Tablet -> Icons.Rounded.TabletAndroid
    DeviceKind.Laptop -> Icons.Rounded.Laptop
    DeviceKind.Desktop -> Icons.Rounded.Computer
    DeviceKind.Tv -> Icons.Rounded.Tv
    DeviceKind.Console -> Icons.Rounded.SportsEsports
    DeviceKind.Speaker -> Icons.Rounded.Speaker
    DeviceKind.Watch -> Icons.Rounded.Watch
    DeviceKind.Router -> Icons.Rounded.Router
    DeviceKind.Other -> Icons.Rounded.DevicesOther
}

fun deviceIcon(name: String?, model: String? = null): ImageVector = deviceKind(name, model).icon()

/** The kind of rule behind a log reason, from its ID, for a glyph beside its name. */
fun reasonIcon(id: String): ImageVector {
    val key = id.lowercase()
    return when {
        key.startsWith("denylist") -> Icons.Rounded.Block
        key.startsWith("allowlist") -> Icons.Rounded.Check
        key.startsWith("blocklist") -> Icons.Rounded.PlaylistRemove
        key.startsWith("native") || key.startsWith("disguised") || key.startsWith("privacy") -> Icons.Rounded.VisibilityOff
        key.startsWith("security") || key.startsWith("threat") || key.startsWith("tld") -> Icons.Rounded.GppBad
        key.startsWith("parental") || key.startsWith("service") || key.startsWith("categor") || key.startsWith("safesearch") -> Icons.Rounded.FamilyRestroom
        key.startsWith("rewrite") -> Icons.Rounded.SwapHoriz
        else -> Icons.Rounded.Dns
    }
}

/** Plain DNS travels in the clear, every other protocol NextDNS reports is encrypted. */
fun protocolIcon(encrypted: Boolean): ImageVector = if (encrypted) Icons.Rounded.Lock else Icons.Rounded.LockOpen

/**
 * A domain's favicon with its query status as a small badge on the bottom end corner,
 * ringed in the surface colour so it reads on any icon. Blocked shows a bar, allowed a
 * tick, an error an exclamation mark. A plain resolved query has no badge, so the list's
 * colour stays on what a rule decided.
 */
@Composable
fun DomainStatusIcon(domain: String, status: QueryStatus, error: Boolean = false, rewritten: Boolean = false, size: Dp = 36.dp, ring: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surface) {
    val badge = size * 0.46f
    Box(Modifier.size(size + badge / 4)) {
        DomainIcon(domain, size = size)
        val shown = when {
            error -> QueryStatus.Error
            rewritten -> QueryStatus.Rewritten
            else -> status
        }
        // Resolved queries carry no badge: most rows are those, and the badge marks what stands out.
        val look = when (shown) {
            QueryStatus.Default -> null
            QueryStatus.Blocked -> AppTheme.status.blocked to Icons.Rounded.Block
            QueryStatus.Allowed -> AppTheme.status.allowed to Icons.Rounded.Check
            QueryStatus.Error -> AppTheme.status.warning to Icons.Rounded.PriorityHigh
            else -> statusRole(shown) to statusIcon(shown)
        }
        if (look != null) {
            val (role, icon) = look
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(badge)
                    .border(2.dp, ring, CircleShape)
                    .background(role.color, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = role.onColor, modifier = Modifier.size(badge * 0.62f))
            }
        }
    }
}

/** A native tracking vendor's kind of device: phones, a desktop, TVs or speakers. */
fun nativeIcon(id: String): ImageVector = when (id.lowercase()) {
    "apple" -> Icons.Rounded.PhoneIphone
    "windows" -> Icons.Rounded.DesktopWindows
    "alexa", "sonos" -> Icons.Rounded.Speaker
    "lg", "roku" -> Icons.Rounded.Tv
    else -> Icons.Rounded.PhoneAndroid
}

/** A parental control category's glyph. Unknown categories get the generic one. */
fun categoryIcon(id: String): ImageVector = when (id.lowercase()) {
    "porn" -> Icons.Rounded.NoAdultContent
    "gambling" -> Icons.Rounded.Casino
    "dating" -> Icons.Rounded.FavoriteBorder
    "piracy" -> Icons.Rounded.Sailing
    "social-networks" -> Icons.Rounded.Groups
    "gaming" -> Icons.Rounded.SportsEsports
    "video-streaming" -> Icons.Rounded.Movie
    else -> Icons.Rounded.Category
}
