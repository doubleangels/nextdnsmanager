package com.doubleangels.nextdnsmanagement.core.api

import com.doubleangels.nextdnsmanagement.core.model.RecreationWindow
import com.doubleangels.nextdnsmanagement.core.model.Weekday

/**
 * [this] schedule with [day] set to [window], or cleared when [window] is null.
 * The API replaces the whole schedule on every save (API_VERIFICATION.md,
 * finding 16), so a missing timezone is filled with [fallbackTimezone], and
 * days the app could not read are dropped: saving cannot keep them.
 */
public fun RecreationSchedule.withDay(day: Weekday, window: RecreationWindow?, fallbackTimezone: String): RecreationSchedule =
    RecreationSchedule(
        days = if (window == null) days - day else days + (day to window),
        timezone = timezone ?: fallbackTimezone,
        unreadable = emptySet(),
    )

/**
 * [this] with [schedule] in place. An empty schedule also turns off the
 * recreation flag of every service and category, as the API does (finding 17).
 */
public fun ParentalControl.withRecreation(schedule: RecreationSchedule): ParentalControl =
    if (schedule.days.isEmpty()) {
        copy(
            recreation = schedule,
            services = services.map { it.copy(recreation = false) },
            categories = categories.map { it.copy(recreation = false) },
        )
    } else {
        copy(recreation = schedule)
    }

/** Which list a parental control item belongs to. */
public enum class ParentalKind(public val wire: String) { Services("services"), Categories("categories") }

public fun ParentalControl.items(kind: ParentalKind): List<ParentalItem> = when (kind) {
    ParentalKind.Services -> services
    ParentalKind.Categories -> categories
}

/** [this] with [kind]'s items replaced by [change] applied to them. */
public fun ParentalControl.withItems(kind: ParentalKind, change: (List<ParentalItem>) -> List<ParentalItem>): ParentalControl = when (kind) {
    ParentalKind.Services -> copy(services = change(services))
    ParentalKind.Categories -> copy(categories = change(categories))
}
