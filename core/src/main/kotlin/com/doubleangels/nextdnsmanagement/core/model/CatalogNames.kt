package com.doubleangels.nextdnsmanagement.core.model

/**
 * Display names for catalog IDs that the API sends without a name. These are
 * brand names, so they are not translated. IDs added to a catalog later fall
 * back to a readable form of the ID, such as `new-service` to `New Service`.
 */
public object CatalogNames {
    private val natives = mapOf(
        "apple" to "Apple",
        "samsung" to "Samsung",
        "windows" to "Windows",
        "xiaomi" to "Xiaomi",
        "alexa" to "Amazon Alexa",
        "lg" to "LG",
        "huawei" to "Huawei",
        "roku" to "Roku",
        "sonos" to "Sonos",
    )

    private val services = mapOf(
        "tiktok" to "TikTok", "twitter" to "X (Twitter)", "instagram" to "Instagram", "tinder" to "Tinder",
        "snapchat" to "Snapchat", "reddit" to "Reddit", "facebook" to "Facebook", "youtube" to "YouTube",
        "telegram" to "Telegram", "roblox" to "Roblox", "tumblr" to "Tumblr", "twitch" to "Twitch",
        "discord" to "Discord", "vk" to "VK", "9gag" to "9GAG", "fortnite" to "Fortnite",
        "dailymotion" to "Dailymotion", "leagueoflegends" to "League of Legends", "pinterest" to "Pinterest",
        "bereal" to "BeReal", "minecraft" to "Minecraft", "messenger" to "Messenger", "vimeo" to "Vimeo",
        "mastodon" to "Mastodon", "xboxlive" to "Xbox Live", "netflix" to "Netflix", "imgur" to "Imgur",
        "steam" to "Steam", "hulu" to "Hulu", "blizzard" to "Blizzard", "playstation-network" to "PlayStation Network",
        "skype" to "Skype", "primevideo" to "Prime Video", "signal" to "Signal", "hbomax" to "HBO Max",
        "disneyplus" to "Disney+", "google-chat" to "Google Chat", "ebay" to "eBay", "spotify" to "Spotify",
        "whatsapp" to "WhatsApp", "amazon" to "Amazon", "chatgpt" to "ChatGPT", "zoom" to "Zoom",
    )

    // The catalog sends no name for NextDNS's own lists. The first is the name analytics uses for it.
    private val blocklists = mapOf(
        "nextdns-recommended" to "NextDNS Ads & Trackers Blocklist",
        "nextdns-youtube" to "NextDNS YouTube",
        "nextdns-reddit" to "NextDNS Reddit",
    )

    // Where each service lives, for its icon. Most are the ID with .com.
    private val serviceDomains = mapOf(
        "twitter" to "x.com", "telegram" to "telegram.org", "twitch" to "twitch.tv", "minecraft" to "minecraft.net",
        "mastodon" to "joinmastodon.org", "xboxlive" to "xbox.com", "steam" to "steampowered.com",
        "playstation-network" to "playstation.com", "signal" to "signal.org", "hbomax" to "max.com",
        "google-chat" to "chat.google.com", "zoom" to "zoom.us",
    )

    public fun native(id: String): String = natives[id] ?: readable(id)

    /** The site of a parental control service, for its icon: `steam` gives `steampowered.com`. */
    public fun serviceDomain(id: String): String = serviceDomains[id] ?: "${id.replace("-", "")}.com"

    public fun service(id: String): String = services[id] ?: readable(id)

    /** [name] is the catalog's own name, used when it has one. */
    public fun blocklist(id: String, name: String?): String = name?.takeIf { it.isNotBlank() } ?: blocklists[id] ?: readable(id)

    /** `playstation-network` to `Playstation Network`. */
    public fun readable(id: String): String =
        id.split('-', '_').filter { it.isNotEmpty() }.joinToString(" ") { part -> part.replaceFirstChar { it.uppercaseChar() } }.ifEmpty { id }
}
