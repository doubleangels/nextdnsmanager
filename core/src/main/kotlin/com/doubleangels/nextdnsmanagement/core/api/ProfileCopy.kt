package com.doubleangels.nextdnsmanagement.core.api

import com.doubleangels.nextdnsmanagement.core.model.ProfileName
import com.doubleangels.nextdnsmanagement.core.session.ProfileSummary
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * A profile configuration reduced to what `POST /profiles` accepts, with the
 * rewrites split out because they must be added one at a time
 * (API_VERIFICATION.md, finding 4). Duplicate and backup import share it.
 */
public data class ProfileCopy(val body: JsonObject, val rewrites: List<PendingRewrite>) {

    /** A rewrite as the source listed it, sent back unchanged. */
    public data class PendingRewrite(val name: String, val content: String)

    public fun named(name: ProfileName): ProfileCopy = copy(body = JsonObject(body + ("name" to JsonPrimitive(name.value))))

    public companion object {
        /** Fields the server sets or refuses on create. */
        private val DROPPED = setOf("id", "fingerprint", "setup", "rewrites", "role", "access")

        /** Writable fields per catalog list. Anything else answers `extraneous`. */
        private val CATALOG_FIELDS = mapOf(
            "privacy" to mapOf("blocklists" to setOf("id"), "natives" to setOf("id")),
            "security" to mapOf("tlds" to setOf("id")),
            "parentalControl" to mapOf("services" to setOf("id", "active", "recreation"), "categories" to setOf("id", "active", "recreation")),
        )

        public fun of(configuration: JsonObject): ProfileCopy {
            val rewrites = (configuration["rewrites"] as? JsonArray).orEmpty().mapNotNull { item ->
                val o = item as? JsonObject ?: return@mapNotNull null
                val name = (o["name"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return@mapNotNull null
                val content = (o["content"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return@mapNotNull null
                PendingRewrite(name, content)
            }
            val body = configuration.filterKeys { it !in DROPPED }.mapValues { (key, value) ->
                val lists = CATALOG_FIELDS[key]
                if (lists == null || value !is JsonObject) value else reduceSection(value, lists)
            }
            return ProfileCopy(JsonObject(body), rewrites)
        }

        private fun reduceSection(section: JsonObject, lists: Map<String, Set<String>>): JsonObject =
            JsonObject(
                section.mapValues { (name, value) ->
                    val keep = lists[name]
                    if (keep == null || value !is JsonArray) {
                        value
                    } else {
                        JsonArray(value.filterIsInstance<JsonObject>().map { item -> JsonObject(item.filterKeys { it in keep }) })
                    }
                },
            )
    }
}

/** A finished duplicate. [rewritesMissing] counts rewrites the API refused, often from the create rate limit (finding 3). */
public data class Duplicated(val profile: ProfileSummary, val rewritesMissing: Int)

/** The parts of a profile that can be copied onto another profile. [key] is the configuration field, null for rewrites. */
public enum class CopySection(public val key: String?) {
    Security("security"),
    Privacy("privacy"),
    ParentalControl("parentalControl"),
    Denylist("denylist"),
    Allowlist("allowlist"),
    Rewrites(null),
    Settings("settings"),
}

/** A finished section copy. [failed] counts the requests the API refused. */
public data class SectionCopyResult(val failed: Int)
