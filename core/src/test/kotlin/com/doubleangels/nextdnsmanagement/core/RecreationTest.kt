package com.doubleangels.nextdnsmanagement.core

import com.doubleangels.nextdnsmanagement.core.model.RecreationTime
import com.doubleangels.nextdnsmanagement.core.model.RecreationWindow
import com.doubleangels.nextdnsmanagement.core.model.Weekday
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import org.junit.Assert.assertEquals
import org.junit.Test

class RecreationTest {

    private fun t(s: String) = RecreationTime.parse(s).valueOrNull()!!

    @Test
    fun times() {
        val cases = listOf(
            "18:00:00" to null, "18:30" to null, "00:00:00" to null, "23:30:00" to null,
            "25:00:00" to ValidationError.InvalidFormat, // stored by the server in M0.2
            "24:00:00" to ValidationError.InvalidFormat,
            "12:60:00" to ValidationError.InvalidFormat,
            "12:00:30" to ValidationError.InvalidFormat,
            "12:15:00" to ValidationError.NotAllowedValue,
            "1:00" to ValidationError.InvalidFormat,
            "noon" to ValidationError.InvalidFormat,
            "" to ValidationError.InvalidFormat,
        )
        for ((input, expected) in cases) assertResult(input, RecreationTime.parse(input), expected)
        assertEquals("18:30:00", t("18:30").wire)
        assertEquals(48, RecreationTime.choices.size)
        assertEquals("23:30:00", RecreationTime.choices.last().wire)
    }

    @Test
    fun windows() {
        assertResult("normal", RecreationWindow.of(t("18:00"), t("20:30")), null)
        assertResult("until midnight", RecreationWindow.of(t("21:00"), t("00:00")), null)
        assertResult("same", RecreationWindow.of(t("18:00"), t("18:00")), ValidationError.EndBeforeStart)
        assertResult("reversed", RecreationWindow.of(t("20:00"), t("18:00")), ValidationError.EndBeforeStart)
    }

    @Test
    fun weekdays() {
        assertEquals(Weekday.Monday, Weekday.fromWire("monday"))
        assertEquals(null, Weekday.fromWire("Monday"))
    }
}
