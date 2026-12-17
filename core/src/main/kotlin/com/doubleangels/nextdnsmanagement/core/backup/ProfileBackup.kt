package com.doubleangels.nextdnsmanagement.core.backup

import com.doubleangels.nextdnsmanagement.core.api.ProfileCopy
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * The profile backup file (D11): the reduced configuration of finding 4 with
 * its rewrites, in a small envelope. It holds no setup data, so no linked IP
 * update token, and no logs.
 */
public object ProfileBackup {
    public const val FORMAT: String = "nextdns-manager-profile"
    public const val VERSION: Int = 1
    public const val MIME: String = "application/json"

    /** Larger files are refused before parsing. Real profiles are far smaller. */
    public const val MAX_BYTES: Int = 1024 * 1024

    private val json = Json { prettyPrint = true }

    public sealed interface Problem {
        public data object TooLarge : Problem
        public data object NotJson : Problem
        public data object NotABackup : Problem
        public data class NewerVersion(val version: Int) : Problem
    }

    public sealed interface Decoded {
        public data class Ok(val copy: ProfileCopy, val name: String?) : Decoded
        public data class Failed(val problem: Problem) : Decoded
    }

    public fun encode(copy: ProfileCopy): String = json.encodeToString(
        JsonObject.serializer(),
        buildJsonObject {
            put("format", FORMAT)
            put("version", VERSION)
            put("profile", copy.body)
            put(
                "rewrites",
                buildJsonArray {
                    copy.rewrites.forEach { r -> add(buildJsonObject { put("name", r.name); put("content", r.content) }) }
                },
            )
        },
    )

    public fun decode(bytes: ByteArray): Decoded {
        if (bytes.size > MAX_BYTES) return Decoded.Failed(Problem.TooLarge)
        val root = try {
            Json.parseToJsonElement(bytes.decodeToString()) as? JsonObject
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } ?: return Decoded.Failed(Problem.NotJson)
        if ((root["format"] as? JsonPrimitive)?.content != FORMAT) return Decoded.Failed(Problem.NotABackup)
        val version = (root["version"] as? JsonPrimitive)?.content?.toIntOrNull() ?: return Decoded.Failed(Problem.NotABackup)
        if (version > VERSION) return Decoded.Failed(Problem.NewerVersion(version))
        val profile = root["profile"] as? JsonObject ?: return Decoded.Failed(Problem.NotABackup)
        val rewrites = root["rewrites"] as? JsonArray ?: JsonArray(emptyList())
        // Run it through the same reduction as a live profile, so a hand-edited file
        // cannot carry fields the API refuses or the app never sends.
        val copy = ProfileCopy.of(JsonObject(profile + ("rewrites" to rewrites)))
        val name = (profile["name"] as? JsonPrimitive)?.takeIf { it.isString }?.content
        return Decoded.Ok(copy, name)
    }
}
