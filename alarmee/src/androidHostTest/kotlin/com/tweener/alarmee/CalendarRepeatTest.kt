package com.tweener.alarmee

import com.tweener.alarmee._internal.CalendarRepeat
import com.tweener.alarmee.model.RepeatInterval
import com.tweener.kmpkit.kotlinextensions.toEpochMilliseconds
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class CalendarRepeatTest {

    private val paris = TimeZone.of("Europe/Paris")
    private val newYear = LocalDateTime(2027, 1, 1, 12, 0)

    @Test
    fun monthlyKeepsThe31st() = assertOccurrences(
        first = "2027-01-31T09:30", interval = RepeatInterval.Monthly,
        expected = listOf("2027-01-31T09:30", "2027-02-28T09:30", "2027-03-31T09:30", "2027-04-30T09:30"),
    )

    @Test
    fun monthlyKeepsThe31stWhenTheFirstDateIsPast() = assertOccurrences(
        first = "2026-08-31T09:30", interval = RepeatInterval.Monthly,
        expected = listOf("2027-01-31T09:30", "2027-02-28T09:30", "2027-03-31T09:30", "2027-04-30T09:30"),
    )

    @Test
    fun monthlyKeepsThe31stWhenScheduledInAShortMonth() = assertOccurrences(
        first = "2026-08-31T09:30", interval = RepeatInterval.Monthly, now = LocalDateTime(2027, 2, 5, 12, 0),
        expected = listOf("2027-02-28T09:30", "2027-03-31T09:30"),
    )

    @Test
    fun yearlyComesBackToFebruary29() = assertOccurrences(
        first = "2024-02-29T09:30", interval = RepeatInterval.Yearly,
        expected = listOf("2027-02-28T09:30", "2028-02-29T09:30", "2029-02-28T09:30"),
    )

    @Test
    fun dailyKeepsItsTimeWhenClocksChange() = assertOccurrences(
        first = "2027-03-27T09:30", interval = RepeatInterval.Daily,
        expected = listOf("2027-03-27T09:30", "2027-03-28T09:30", "2027-03-29T09:30"),
    )

    @Test
    fun weeklyKeepsItsTimeWhenClocksChange() = assertOccurrences(
        first = "2027-10-25T09:30", interval = RepeatInterval.Weekly,
        expected = listOf("2027-10-25T09:30", "2027-11-01T09:30"),
    )

    @Test
    fun aPastDateMovesToItsNextOccurrence() {
        fun next(first: String, interval: RepeatInterval?) = nextDateTimeAfter(newYear, LocalDateTime.parse(first), interval, paris).toString()

        assertEquals("2027-01-31T09:30", next("2026-08-31T09:30", RepeatInterval.Monthly))
        assertEquals("2027-02-28T09:30", next("2024-02-29T09:30", RepeatInterval.Yearly))
        assertEquals("2027-01-04T09:30", next("2026-12-21T09:30", RepeatInterval.Weekly))
        assertEquals("2027-01-02T09:30", next("2026-12-30T09:30", RepeatInterval.Daily))
        assertEquals("2027-01-01T12:30", next("2026-12-31T09:30", RepeatInterval.Hourly))
        assertEquals("2027-01-01T14:30", next("2027-01-01T04:30", RepeatInterval.Custom(5.hours)))
        assertEquals("2027-01-02T09:30", next("2026-12-30T09:30", null))
        assertEquals("2027-06-01T09:30", next("2027-06-01T09:30", RepeatInterval.Monthly))
    }

    private fun assertOccurrences(first: String, interval: RepeatInterval, expected: List<String>, now: LocalDateTime = newYear) {
        var repeat = CalendarRepeat(repeatInterval = interval, firstDateTime = LocalDateTime.parse(first), timeZone = paris, isExact = true)
            .firstAfter(nowMillis = now.toEpochMilliseconds(timeZone = paris))

        val occurrences = expected.map {
            val triggerAtMillis = repeat.triggerAtMillis
            repeat = repeat.next(nowMillis = triggerAtMillis)
            Instant.fromEpochMilliseconds(triggerAtMillis).toLocalDateTime(paris).toString()
        }

        assertEquals(expected, occurrences)
    }
}
