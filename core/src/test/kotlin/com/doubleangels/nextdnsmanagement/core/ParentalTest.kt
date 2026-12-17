package com.doubleangels.nextdnsmanagement.core

import com.doubleangels.nextdnsmanagement.core.api.ParentalControl
import com.doubleangels.nextdnsmanagement.core.api.ParentalItem
import com.doubleangels.nextdnsmanagement.core.api.ParentalKind
import com.doubleangels.nextdnsmanagement.core.api.RecreationSchedule
import com.doubleangels.nextdnsmanagement.core.api.items
import com.doubleangels.nextdnsmanagement.core.api.withDay
import com.doubleangels.nextdnsmanagement.core.api.withItems
import com.doubleangels.nextdnsmanagement.core.api.withRecreation
import com.doubleangels.nextdnsmanagement.core.model.RecreationTime
import com.doubleangels.nextdnsmanagement.core.model.RecreationWindow
import com.doubleangels.nextdnsmanagement.core.model.Weekday
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ParentalTest {
    private fun window(start: String, end: String) =
        RecreationWindow.of(RecreationTime.parse(start).valueOrNull()!!, RecreationTime.parse(end).valueOrNull()!!).valueOrNull()!!

    private val evening = window("18:00", "20:30")

    @Test
    fun settingADayKeepsTheTimezoneOrFillsItAndDropsUnreadableDays() {
        val held = RecreationSchedule(mapOf(Weekday.Monday to evening), "Europe/Amsterdam", setOf(Weekday.Friday))
        val next = held.withDay(Weekday.Tuesday, window("17:00", "00:00"), fallbackTimezone = "America/New_York")
        assertEquals(setOf(Weekday.Monday, Weekday.Tuesday), next.days.keys)
        assertEquals("Europe/Amsterdam", next.timezone)
        assertTrue(next.unreadable.isEmpty())

        val fresh = RecreationSchedule(emptyMap(), null, emptySet()).withDay(Weekday.Sunday, evening, "America/New_York")
        assertEquals("America/New_York", fresh.timezone)
        assertEquals(emptySet<Weekday>(), next.withDay(Weekday.Monday, null, "x").withDay(Weekday.Tuesday, null, "x").days.keys)
    }

    @Test
    fun anEmptyScheduleClearsEveryRecreationFlag() {
        val control = ParentalControl(
            toggles = emptyMap(),
            services = listOf(ParentalItem("tiktok", active = true, recreation = true, website = null)),
            categories = listOf(ParentalItem("gambling", active = false, recreation = true, website = null)),
            recreation = RecreationSchedule(mapOf(Weekday.Monday to evening), "UTC", emptySet()),
        )
        val kept = control.withRecreation(control.recreation.withDay(Weekday.Friday, evening, "UTC"))
        assertTrue(kept.services.single().recreation)
        val cleared = control.withRecreation(control.recreation.withDay(Weekday.Monday, null, "UTC"))
        assertEquals(listOf(false), cleared.services.map { it.recreation })
        assertEquals(listOf(false), cleared.categories.map { it.recreation })
        assertEquals(listOf(true), cleared.services.map { it.active })

        val renamed = control.withItems(ParentalKind.Categories) { list -> list.map { it.copy(active = true) } }
        assertEquals(listOf(true), renamed.items(ParentalKind.Categories).map { it.active })
        assertEquals(control.services, renamed.items(ParentalKind.Services))
    }
}
