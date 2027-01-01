package com.tweener.alarmee._internal

import android.content.Intent
import com.tweener.alarmee.model.RepeatInterval
import com.tweener.kmpkit.kotlinextensions.toEpochMilliseconds
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.plus

/**
 * One occurrence of an alarm repeating every day, week, month or year.
 *
 * Occurrences are counted on the calendar from the first one, so the alarm keeps its time when clocks change and its day every month: an alarm starting on
 * January 31 repeats on February 28, then on March 31.
 */
internal data class CalendarRepeat(
    private val firstDateTime: LocalDateTime,
    private val timeZone: TimeZone,
    private val months: Int,
    private val days: Int,
    private val occurrence: Int,
    val isExact: Boolean,
) {

    companion object {
        private const val KEY_FIRST_DATE_TIME = "notificationRepeatFirstDateTime"
        private const val KEY_TIME_ZONE = "notificationRepeatTimeZone"
        private const val KEY_MONTHS = "notificationRepeatMonths"
        private const val KEY_DAYS = "notificationRepeatDays"
        private const val KEY_OCCURRENCE = "notificationRepeatOccurrence"
        private const val KEY_IS_EXACT = "notificationRepeatIsExact"

        fun fromIntent(intent: Intent): CalendarRepeat? {
            return CalendarRepeat(
                firstDateTime = LocalDateTime.parse(intent.getStringExtra(KEY_FIRST_DATE_TIME) ?: return null),
                timeZone = TimeZone.of(intent.getStringExtra(KEY_TIME_ZONE) ?: return null),
                months = intent.getIntExtra(KEY_MONTHS, 0),
                days = intent.getIntExtra(KEY_DAYS, 0),
                occurrence = intent.getIntExtra(KEY_OCCURRENCE, 0),
                isExact = intent.getBooleanExtra(KEY_IS_EXACT, false),
            )
        }
    }

    constructor(repeatInterval: RepeatInterval, firstDateTime: LocalDateTime, timeZone: TimeZone, isExact: Boolean) : this(
        firstDateTime = firstDateTime,
        timeZone = timeZone,
        months = when (repeatInterval) {
            is RepeatInterval.Monthly -> 1
            is RepeatInterval.Yearly -> 12
            else -> 0
        },
        days = when (repeatInterval) {
            is RepeatInterval.Daily -> 1
            is RepeatInterval.Weekly -> 7
            else -> 0
        },
        occurrence = 0,
        isExact = isExact,
    )

    val triggerAtMillis: Long
        get() = firstDateTime.date
            .plus(DatePeriod(months = months * occurrence, days = days * occurrence))
            .atTime(firstDateTime.time)
            .toEpochMilliseconds(timeZone = timeZone)

    /**
     * Returns the following occurrence, skipping the ones already missed at [nowMillis].
     */
    fun next(nowMillis: Long): CalendarRepeat {
        var next = copy(occurrence = occurrence + 1)
        while (next.triggerAtMillis <= nowMillis) next = next.copy(occurrence = next.occurrence + 1)
        return next
    }

    /** Returns this occurrence if it is still to come at [nowMillis], or the first one that is. */
    fun firstAfter(nowMillis: Long): CalendarRepeat = if (triggerAtMillis > nowMillis) this else next(nowMillis)

    fun putInto(intent: Intent) {
        intent.putExtra(KEY_FIRST_DATE_TIME, firstDateTime.toString())
        intent.putExtra(KEY_TIME_ZONE, timeZone.id)
        intent.putExtra(KEY_MONTHS, months)
        intent.putExtra(KEY_DAYS, days)
        intent.putExtra(KEY_OCCURRENCE, occurrence)
        intent.putExtra(KEY_IS_EXACT, isExact)
    }
}
