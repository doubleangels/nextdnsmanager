package com.doubleangels.nextdnsmanagement.core.model

import com.doubleangels.nextdnsmanagement.core.validation.Validation
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError

/**
 * A time of day on the recreation schedule. The dashboard offers 30-minute steps,
 * and the server stores whatever it is sent, even `25:00:00`, so this is the
 * only place invalid times are stopped.
 */
@JvmInline
public value class RecreationTime private constructor(public val minuteOfDay: Int) : Comparable<RecreationTime> {

    public val wire: String get() = "%02d:%02d:00".format(minuteOfDay / 60, minuteOfDay % 60)

    override fun compareTo(other: RecreationTime): Int = minuteOfDay.compareTo(other.minuteOfDay)
    override fun toString(): String = wire

    public companion object {
        public val MIDNIGHT: RecreationTime = RecreationTime(0)
        private val PATTERN = Regex("([0-9]{2}):([0-9]{2})(?::([0-9]{2}))?")

        /** Accepts `HH:MM` or `HH:MM:SS` on a 30-minute step. */
        public fun parse(input: String): Validation<RecreationTime> {
            val m = PATTERN.matchEntire(input.trim()) ?: return Validation.Invalid(ValidationError.InvalidFormat)
            val h = m.groupValues[1].toInt()
            val min = m.groupValues[2].toInt()
            val sec = m.groupValues[3].ifEmpty { "0" }.toInt()
            if (h > 23 || min > 59 || sec != 0) return Validation.Invalid(ValidationError.InvalidFormat)
            if (min % 30 != 0) return Validation.Invalid(ValidationError.NotAllowedValue)
            return Validation.Valid(RecreationTime(h * 60 + min))
        }

        /** All 48 choices offered in the picker. */
        public val choices: List<RecreationTime> = (0 until 48).map { RecreationTime(it * 30) }
    }
}

/** One day's recreation window. An end of midnight means the end of the day. */
@ConsistentCopyVisibility
public data class RecreationWindow private constructor(val start: RecreationTime, val end: RecreationTime) {
    public companion object {
        public fun of(start: RecreationTime, end: RecreationTime): Validation<RecreationWindow> =
            if (end == RecreationTime.MIDNIGHT || start < end) {
                Validation.Valid(RecreationWindow(start, end))
            } else {
                Validation.Invalid(ValidationError.EndBeforeStart)
            }
    }
}

public enum class Weekday(public val wire: String) {
    Monday("monday"), Tuesday("tuesday"), Wednesday("wednesday"), Thursday("thursday"),
    Friday("friday"), Saturday("saturday"), Sunday("sunday");

    public companion object {
        public fun fromWire(value: String): Weekday? = entries.firstOrNull { it.wire == value }
    }
}
