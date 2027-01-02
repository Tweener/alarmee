package com.tweener.alarmee

import com.tweener.alarmee.configuration.AlarmeePlatformConfiguration
import com.tweener.alarmee.model.Alarmee
import com.tweener.alarmee.model.RepeatInterval
import com.tweener.kmpkit.kotlinextensions.ignoreNanoSeconds
import com.tweener.kmpkit.kotlinextensions.now
import com.tweener.kmpkit.kotlinextensions.plus
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlin.time.Duration.Companion.minutes

/**
 * @author Vivien Mahe
 * @since 05/06/2025
 */
internal class DefaultLocalNotificationService(
    private val config: AlarmeePlatformConfiguration
) : LocalNotificationService {

    override fun schedule(alarmee: Alarmee) {
        validateAlarmee(alarmee = alarmee, schedule = true)

        val scheduledDateTime = adjustDateInFuture(alarmee = alarmee)
        val updatedAlarmee = alarmee.copy(scheduledDateTime = scheduledDateTime)

        updatedAlarmee.repeatInterval
            ?.let { repeatInterval ->
                scheduleRepeatingAlarm(alarmee = updatedAlarmee, repeatInterval = repeatInterval, firstDateTime = alarmee.scheduledDateTime, config = config) {
                    val message = when (repeatInterval) {
                        is RepeatInterval.Hourly -> "every hour at minute: ${scheduledDateTime!!.minute}"
                        is RepeatInterval.Daily -> "every day at ${scheduledDateTime!!.time}"
                        is RepeatInterval.Weekly -> "every week on ${scheduledDateTime!!.dayOfWeek} at ${scheduledDateTime.time}"
                        is RepeatInterval.Monthly -> "every month on day ${alarmee.scheduledDateTime!!.day} at ${scheduledDateTime!!.time}"
                        is RepeatInterval.Yearly -> "every year on the ${alarmee.scheduledDateTime!!.month}/${alarmee.scheduledDateTime.day} at ${scheduledDateTime!!.time}"
                        is RepeatInterval.Custom -> "every ${repeatInterval.duration}"
                    }

                    println("Notification with title '${updatedAlarmee.notificationTitle}' scheduled $message.")
                }
            }
            ?: run {
                scheduleAlarm(alarmee = updatedAlarmee, config = config) {
                    println("Notification with title '${updatedAlarmee.notificationTitle}' scheduled at ${updatedAlarmee.scheduledDateTime}.")
                }
            }
    }

    override fun immediate(alarmee: Alarmee) {
        validateAlarmee(alarmee = alarmee)

        immediateAlarm(alarmee = alarmee, config = config) {
            println("Notification with title '${alarmee.notificationTitle}' successfully sent.")
        }
    }

    override fun cancel(uuid: String) {
        cancelAlarm(uuid = uuid, config = config)
    }

    override fun cancelAll() {
        cancelAllAlarms(config = config)
    }

    private fun validateAlarmee(alarmee: Alarmee, schedule: Boolean = false) {
        if (schedule) {
            if (alarmee.repeatInterval == null) {
                // One-off Alarmees conditions
                require(alarmee.scheduledDateTime != null) { "scheduledDateTime is required for one-off Alarmees." }
            } else {
                // Repeating Alarmees conditions
                if (alarmee.repeatInterval is RepeatInterval.Custom) {
                    require(alarmee.repeatInterval.duration >= 1.minutes) { "Custom repeat interval duration must be at least 1 minute." }
                } else {
                    require(alarmee.scheduledDateTime != null) { "scheduledDateTime is required for repeating Alarmees with repeatInterval: ${alarmee.repeatInterval}." }
                }
            }
        }
    }

    /**
     * Adjusts the scheduled date and time to the future if it's in the past.
     * - For one-off alarms, adjusts to the next day.
     * - For repeating alarms, adjusts to the next valid occurrence based on the repeat interval.
     *
     * @param alarmee The alarm configuration containing the scheduled date and repeat interval.
     * @return The adjusted date and time in the future.
     */
    private fun adjustDateInFuture(alarmee: Alarmee): LocalDateTime? {
        if (alarmee.scheduledDateTime == null) {
            return null
        }

        val now = LocalDateTime.now(timeZone = alarmee.timeZone).ignoreNanoSeconds()
        val adjustedDateTime = nextDateTimeAfter(
            now = now,
            firstDateTime = alarmee.scheduledDateTime.ignoreNanoSeconds(),
            repeatInterval = alarmee.repeatInterval,
            timeZone = alarmee.timeZone,
        )

        if (adjustedDateTime != alarmee.scheduledDateTime.ignoreNanoSeconds()) {
            println("The scheduled date and time (${alarmee.scheduledDateTime.ignoreNanoSeconds()}) was in the past. It has been adjusted to the future: $adjustedDateTime")
        }

        return adjustedDateTime
    }
}

/**
 * Returns [firstDateTime] if it is after [now], or its first occurrence that is. A null [repeatInterval] (one-off alarm) moves day by day.
 *
 * Occurrences are counted from [firstDateTime], not from one another: going from August 31 to September 30 to October 30 would lose the 31st.
 */
internal fun nextDateTimeAfter(now: LocalDateTime, firstDateTime: LocalDateTime, repeatInterval: RepeatInterval?, timeZone: TimeZone): LocalDateTime {
    var dateTime = firstDateTime
    var occurrence = 0

    while (dateTime <= now) {
        occurrence++
        dateTime = when (repeatInterval) {
            null, is RepeatInterval.Daily -> firstDateTime.plus(value = occurrence, unit = DateTimeUnit.DAY, timeZone = timeZone)
            is RepeatInterval.Hourly -> firstDateTime.plus(value = occurrence, unit = DateTimeUnit.HOUR, timeZone = timeZone)
            is RepeatInterval.Weekly -> firstDateTime.plus(value = occurrence, unit = DateTimeUnit.WEEK, timeZone = timeZone)
            is RepeatInterval.Monthly -> firstDateTime.plus(value = occurrence, unit = DateTimeUnit.MONTH, timeZone = timeZone)
            is RepeatInterval.Yearly -> firstDateTime.plus(value = occurrence, unit = DateTimeUnit.YEAR, timeZone = timeZone)
            is RepeatInterval.Custom -> firstDateTime.plus(duration = repeatInterval.duration * occurrence, timeZone = timeZone)
        }
    }

    return dateTime
}

internal expect fun scheduleAlarm(alarmee: Alarmee, config: AlarmeePlatformConfiguration, onSuccess: () -> Unit)

internal expect fun scheduleRepeatingAlarm(alarmee: Alarmee, repeatInterval: RepeatInterval, firstDateTime: LocalDateTime?, config: AlarmeePlatformConfiguration, onSuccess: () -> Unit)

internal expect fun cancelAlarm(uuid: String, config: AlarmeePlatformConfiguration)

internal expect fun cancelAllAlarms(config: AlarmeePlatformConfiguration)

internal expect fun immediateAlarm(alarmee: Alarmee, config: AlarmeePlatformConfiguration, onSuccess: () -> Unit)

