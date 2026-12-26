package com.doubleangels.nextdnsmanagement.core.logs

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** A log filter the user named, such as "Kids' tablet, blocked only". */
public data class SavedFilter(val name: String, val filter: LogFilter)

/** Saved filters as JSON, for preferences. Entries that do not parse are dropped. */
public object SavedFilters {
    public const val MAX: Int = 12

    public fun encode(filters: List<SavedFilter>): String = JsonArray(
        filters.take(MAX).map { saved ->
            JsonObject(
                buildMap {
                    put("name", JsonPrimitive(saved.name))
                    put("search", JsonPrimitive(saved.filter.search))
                    put("status", JsonPrimitive(saved.filter.status.name))
                    saved.filter.device?.let { put("device", JsonPrimitive(it)) }
                    put("raw", JsonPrimitive(saved.filter.raw))
                },
            )
        },
    ).toString()

    public fun decode(text: String?): List<SavedFilter> {
        if (text.isNullOrBlank()) return emptyList()
        val array = runCatching { Json.parseToJsonElement(text) as? JsonArray }.getOrNull() ?: return emptyList()
        return array.mapNotNull { element ->
            runCatching {
                val o = element.jsonObject
                val name = o["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (name.isEmpty()) return@runCatching null
                SavedFilter(
                    name = name,
                    filter = LogFilter(
                        search = o["search"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        status = StatusFilter.entries.firstOrNull { it.name == o["status"]?.jsonPrimitive?.contentOrNull } ?: StatusFilter.All,
                        device = o["device"]?.jsonPrimitive?.contentOrNull,
                        raw = o["raw"]?.jsonPrimitive?.booleanOrNull ?: false,
                    ),
                )
            }.getOrNull()
        }.take(MAX)
    }

    /** Adds [saved], replacing one with the same name. */
    public fun upsert(filters: List<SavedFilter>, saved: SavedFilter): List<SavedFilter> =
        (filters.filterNot { it.name.equals(saved.name, ignoreCase = true) } + saved).takeLast(MAX)
}
