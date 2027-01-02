package com.tweener.alarmee

import com.tweener.alarmee.configuration.AlarmeeIosPlatformConfiguration
import com.tweener.alarmee.configuration.AlarmeePlatformConfiguration
import com.tweener.alarmee.model.Alarmee
import com.tweener.alarmee.model.NotificationAction
import com.tweener.alarmee.model.RepeatInterval
import com.tweener.kmpkit.kotlinextensions.toEpochMilliseconds
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.number
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarUnitDay
import platform.Foundation.NSCalendarUnitHour
import platform.Foundation.NSCalendarUnitMinute
import platform.Foundation.NSCalendarUnitMonth
import platform.Foundation.NSCalendarUnitSecond
import platform.Foundation.NSCalendarUnitYear
import platform.Foundation.NSData
import platform.Foundation.NSDate
import platform.Foundation.NSDateComponents
import platform.Foundation.NSFileManager
import platform.Foundation.NSNumber
import platform.Foundation.NSURL
import platform.Foundation.NSUUID
import platform.Foundation.dataWithContentsOfURL
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.Foundation.temporaryDirectory
import platform.Foundation.writeToURL
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationAction
import platform.UserNotifications.UNNotificationActionOptionForeground
import platform.UserNotifications.UNNotificationAttachment
import platform.UserNotifications.UNNotificationCategory
import platform.UserNotifications.UNNotificationCategoryOptionNone
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNNotificationTrigger
import platform.UserNotifications.UNTimeIntervalNotificationTrigger
import platform.UserNotifications.UNUserNotificationCenter

/**
 * @author Vivien Mahe
 * @since 06/11/2024
 */

private const val DEEP_LINK_URI_PARAM = "deepLinkUri"
private const val NOTIFICATION_UUID_PARAM = "notificationUuid"
private const val CATEGORY_PREFIX = "alarmee_category_"

actual fun createLocalNotificationService(config: AlarmeePlatformConfiguration): LocalNotificationService {
    requirePlatformConfiguration(providedPlatformConfiguration = config, targetPlatformConfiguration = AlarmeeIosPlatformConfiguration::class)
    return DefaultLocalNotificationService(config = config)
}

actual fun scheduleAlarm(alarmee: Alarmee, config: AlarmeePlatformConfiguration, onSuccess: () -> Unit) {
    val trigger = UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(dateComponents = alarmee.scheduledDateTime!!.toNSDateComponents(), repeats = false)

    configureNotification(uuid = alarmee.uuid, alarmee = alarmee, notificationTrigger = trigger, onScheduleSuccess = onSuccess)
}

actual fun scheduleRepeatingAlarm(alarmee: Alarmee, repeatInterval: RepeatInterval, firstDateTime: LocalDateTime?, config: AlarmeePlatformConfiguration, onSuccess: () -> Unit) {
    val trigger = if (repeatInterval is RepeatInterval.Custom) {
        UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(timeInterval = repeatInterval.duration.inWholeMilliseconds / 1000.0, repeats = true)
    } else {
        val dateComponents = NSDateComponents()
        dateComponents.calendar = NSCalendar.currentCalendar

        dateComponents.second = alarmee.scheduledDateTime!!.second.toLong()
        dateComponents.minute = alarmee.scheduledDateTime.minute.toLong()

        // The next occurrence may be in a month too short for the alarm's day, so the day to repeat on comes from the first one.
        val firstDate = (firstDateTime ?: alarmee.scheduledDateTime).date

        when (repeatInterval) {
            is RepeatInterval.Custom -> Unit // Nothing to do, already handled before
            is RepeatInterval.Hourly -> Unit // No need to set specific date or hour; repeats every hour

            is RepeatInterval.Daily -> {
                dateComponents.hour = alarmee.scheduledDateTime.hour.toLong()
            }

            is RepeatInterval.Weekly -> {
                dateComponents.hour = alarmee.scheduledDateTime.hour.toLong()
                // Convert ISO 8601 day number (Monday=1, Sunday=7) to NSCalendar weekday (Sunday=1, Monday=2, ..., Saturday=7)
                dateComponents.weekday = ((alarmee.scheduledDateTime.dayOfWeek.isoDayNumber % 7) + 1).toLong()
            }

            is RepeatInterval.Monthly -> {
                dateComponents.hour = alarmee.scheduledDateTime.hour.toLong()
                dateComponents.day = firstDate.day.toLong()
            }

            is RepeatInterval.Yearly -> {
                dateComponents.hour = alarmee.scheduledDateTime.hour.toLong()
                dateComponents.day = firstDate.day.toLong()
                dateComponents.month = firstDate.month.number.toLong()
            }
        }

        UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(dateComponents = dateComponents, repeats = true)
    }

    configureNotification(uuid = alarmee.uuid, alarmee = alarmee, notificationTrigger = trigger, onScheduleSuccess = onSuccess)
}

actual fun cancelAlarm(uuid: String, config: AlarmeePlatformConfiguration) {
    val notificationCenter = UNUserNotificationCenter.currentNotificationCenter()
    notificationCenter.removePendingNotificationRequestsWithIdentifiers(identifiers = listOf(uuid, getFirstRepeatingNotificationUuid(uuid = uuid)))
}

actual fun cancelAllAlarms(config: AlarmeePlatformConfiguration) {
    val notificationCenter = UNUserNotificationCenter.currentNotificationCenter()
    notificationCenter.removeAllPendingNotificationRequests()
    println("All scheduled notifications canceled on iOS.")
}

actual fun immediateAlarm(alarmee: Alarmee, config: AlarmeePlatformConfiguration, onSuccess: () -> Unit) {
    configureNotification(uuid = alarmee.uuid, alarmee = alarmee, onScheduleSuccess = onSuccess)
}

private fun configureNotification(uuid: String, alarmee: Alarmee, notificationTrigger: UNNotificationTrigger? = null, onScheduleSuccess: () -> Unit) {
    val notificationCenter = UNUserNotificationCenter.currentNotificationCenter()

    // Build userInfo with notification UUID and optional deep link
    val userInfo = mutableMapOf<Any?, Any?>(NOTIFICATION_UUID_PARAM to uuid)
    alarmee.deepLinkUri?.let { userInfo[DEEP_LINK_URI_PARAM] = it }

    val content = UNMutableNotificationContent().apply {
        setTitle(alarmee.notificationTitle)
        setBody(alarmee.notificationBody)
        alarmee.iosNotificationConfiguration.soundFilename?.let { setSound(UNNotificationSound.soundNamed(name = it)) }
        alarmee.iosNotificationConfiguration.badge?.let { setBadge(NSNumber(int = it)) }
        alarmee.groupKey?.let { setThreadIdentifier(it) } // Groups related notifications together in Notification Center
        setUserInfo(userInfo)

        // Add the image as attachment if available
        alarmee.imageUrl?.let { imageUrl ->
            val attachment = downloadImageAsAttachment(imageUrl)
            attachment?.let { setAttachments(listOf(it)) }
        }

        // Set up notification category with actions if any
        if (alarmee.actions.isNotEmpty()) {
            val categoryIdentifier = registerNotificationCategory(
                notificationCenter = notificationCenter,
                actions = alarmee.actions,
            )
            setCategoryIdentifier(categoryIdentifier)
        }
    }

    val request = UNNotificationRequest.requestWithIdentifier(identifier = uuid, content = content, trigger = notificationTrigger)

    notificationCenter.requestAuthorizationWithOptions(options = UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge) { granted, authorizationError ->
        if (granted) {
            // Schedule the notification
            notificationCenter.addNotificationRequest(request) { requestError ->
                if (requestError != null) {
                    println("Scheduling notification on iOS failed with error: $requestError")
                } else {
                    // Notification scheduled successfully
                    onScheduleSuccess()
                }
            }
        } else if (authorizationError != null) {
            println("Error requesting notification permission: $authorizationError")
        }
    }
}

/**
 * Registers a notification category with the given actions.
 * Returns the category identifier to be set on the notification content.
 */
private fun registerNotificationCategory(
    notificationCenter: UNUserNotificationCenter,
    actions: List<NotificationAction>,
): String {
    // Create a unique category identifier based on action IDs (max 3 actions)
    val actionsToUse = actions.take(3)
    val categoryIdentifier = CATEGORY_PREFIX + actionsToUse.map { it.id }.sorted().joinToString("_")

    // Create UNNotificationAction for each action
    val notificationActions = actionsToUse.map { action ->
        UNNotificationAction.actionWithIdentifier(
            identifier = action.id,
            title = action.label,
            options = UNNotificationActionOptionForeground, // Opens the app when tapped
        )
    }

    // Create and register the category
    val category = UNNotificationCategory.categoryWithIdentifier(
        identifier = categoryIdentifier,
        actions = notificationActions,
        intentIdentifiers = emptyList<String>(),
        options = UNNotificationCategoryOptionNone,
    )

    // Get existing categories and add the new one
    notificationCenter.getNotificationCategoriesWithCompletionHandler { existingCategories ->
        @Suppress("UNCHECKED_CAST")
        val categories = (existingCategories as? Set<UNNotificationCategory>)?.toMutableSet() ?: mutableSetOf()
        categories.add(category)
        notificationCenter.setNotificationCategories(categories)
    }

    return categoryIdentifier
}

private fun LocalDateTime.toNSDateComponents(timeZone: TimeZone = TimeZone.currentSystemDefault()): NSDateComponents {
    val nsDateTime = NSDate.dateWithTimeIntervalSince1970(secs = this.toEpochMilliseconds(timeZone = timeZone) / 1000.0)

    return NSCalendar.currentCalendar.components(
        unitFlags = NSCalendarUnitYear or NSCalendarUnitMonth or NSCalendarUnitDay or NSCalendarUnitHour or NSCalendarUnitMinute or NSCalendarUnitSecond,
        fromDate = nsDateTime,
    )
}

private fun getFirstRepeatingNotificationUuid(uuid: String) = "${uuid}_${uuid}"

@OptIn(ExperimentalForeignApi::class)
private fun downloadImageAsAttachment(imageUrl: String): UNNotificationAttachment? {
    val url = NSURL.URLWithString(imageUrl) ?: return null
    val data = NSData.dataWithContentsOfURL(url) ?: return null

    val tmpDir = NSFileManager.defaultManager.temporaryDirectory
    val tmpFile = tmpDir.URLByAppendingPathComponent("${NSUUID().UUIDString}.jpg") ?: return null

    return if (data.writeToURL(tmpFile, true)) {
        runCatching {
            UNNotificationAttachment.attachmentWithIdentifier(
                identifier = "image",
                URL = tmpFile,
                options = null,
                error = null
            )
        }.getOrNull()
    } else {
        null
    }
}
