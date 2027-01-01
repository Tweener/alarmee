package com.tweener.alarmee

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import com.tweener.alarmee._internal.CalendarRepeat
import com.tweener.alarmee._internal.DefaultNotificationChannel
import com.tweener.alarmee._internal.NotificationAppearance
import com.tweener.alarmee._internal.applicationContext
import com.tweener.alarmee.channel.AlarmeeNotificationChannel
import com.tweener.alarmee.channel.NotificationChannelRegister
import com.tweener.alarmee.configuration.AlarmeeAndroidPlatformConfiguration
import com.tweener.alarmee.configuration.AlarmeePlatformConfiguration
import com.tweener.alarmee.model.Alarmee
import com.tweener.alarmee.model.AndroidNotificationPriority
import com.tweener.alarmee.model.NotificationAction
import com.tweener.alarmee.model.RepeatInterval
import org.json.JSONArray
import org.json.JSONObject
import com.tweener.alarmee.notification.NotificationFactory
import com.tweener.alarmee.reveicer.NotificationBroadcastReceiver
import com.tweener.kmpkit.kotlinextensions.getAlarmManager
import com.tweener.kmpkit.kotlinextensions.getNotificationManager
import com.tweener.kmpkit.kotlinextensions.now
import com.tweener.kmpkit.kotlinextensions.toEpochMilliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDateTime

/**
 * @author Vivien Mahe
 * @since 06/11/2024
 */

const val DEFAULT_NOTIFICATION_CHANNEL_ID = "defaultNotificationChannelId"
private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

actual fun createLocalNotificationService(config: AlarmeePlatformConfiguration): LocalNotificationService {
    requirePlatformConfiguration(providedPlatformConfiguration = config, targetPlatformConfiguration = AlarmeeAndroidPlatformConfiguration::class)
    createNotificationChannels(config = config)

    // Remembered here, where every initialization passes, so a push built in a process that never ran initialize() still wears the app's icon
    // and lands on the app's default channel.
    NotificationAppearance.remember(context = applicationContext, iconResId = config.notificationIconResId, iconColor = config.notificationIconColor.toArgb())
    DefaultNotificationChannel.remember(context = applicationContext, channelId = config.defaultNotificationChannel.id)

    return DefaultLocalNotificationService(config = config)
}

actual fun scheduleAlarm(alarmee: Alarmee, config: AlarmeePlatformConfiguration, onSuccess: () -> Unit) {
    requirePlatformConfiguration(providedPlatformConfiguration = config, targetPlatformConfiguration = AlarmeeAndroidPlatformConfiguration::class)
    validateNotificationChannelId(alarmee = alarmee)

    val pendingIntent = getPendingIntent(alarmee = alarmee, config = config)

    // Schedule the alarm
    applicationContext.getAlarmManager()?.let { alarmManager ->
        val triggerAtMillis = alarmee.scheduledDateTime!!.toEpochMilliseconds(timeZone = alarmee.timeZone)

        if (config.useExactScheduling && canScheduleExactAlarms(alarmManager)) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }

        // Notification scheduled successfully
        onSuccess()
    }
}

actual fun scheduleRepeatingAlarm(alarmee: Alarmee, repeatInterval: RepeatInterval, firstDateTime: LocalDateTime?, config: AlarmeePlatformConfiguration, onSuccess: () -> Unit) {
    requirePlatformConfiguration(providedPlatformConfiguration = config, targetPlatformConfiguration = AlarmeeAndroidPlatformConfiguration::class)
    validateNotificationChannelId(alarmee = alarmee)

    // Schedule the alarm according to the repeat interval
    val intervalMillis = when (repeatInterval) {
        is RepeatInterval.Hourly -> AlarmManager.INTERVAL_HOUR
        is RepeatInterval.Custom -> repeatInterval.duration.inWholeMilliseconds
        else -> null // Days, months and years don't always last the same time, they follow the calendar
    }

    applicationContext.getAlarmManager()?.let { alarmManager ->
        val startDateTime = alarmee.scheduledDateTime ?: LocalDateTime.now(timeZone = alarmee.timeZone)
        val triggerAtMillis = startDateTime.toEpochMilliseconds(timeZone = alarmee.timeZone)
        val isExact = config.useExactScheduling && canScheduleExactAlarms(alarmManager)

        if (intervalMillis == null) {
            // AlarmManager can only repeat after a fixed duration, so the receiver will schedule the next occurrence from the calendar.
            val calendarRepeat = CalendarRepeat(repeatInterval = repeatInterval, firstDateTime = firstDateTime ?: startDateTime, timeZone = alarmee.timeZone, isExact = isExact)
                .firstAfter(nowMillis = System.currentTimeMillis())
            val pendingIntent = getPendingIntent(alarmee = alarmee, config = config, calendarRepeat = calendarRepeat)

            if (isExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, calendarRepeat.triggerAtMillis, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, calendarRepeat.triggerAtMillis, pendingIntent)
            }
        } else if (isExact) {
            // Use exact one-shot alarm with chaining for precise timing.
            // The receiver will reschedule the next occurrence after showing the notification.
            // nextTriggerMillis anchors the chain to the original schedule grid to avoid drift.
            val pendingIntent = getPendingIntent(alarmee = alarmee, config = config, repeatIntervalMillis = intervalMillis, nextTriggerMillis = triggerAtMillis + intervalMillis)
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        } else {
            val pendingIntent = getPendingIntent(alarmee = alarmee, config = config)
            alarmManager.setRepeating(AlarmManager.RTC_WAKEUP, triggerAtMillis, intervalMillis, pendingIntent)
        }

        // Notification scheduled successfully
        onSuccess()
    }
}

actual fun cancelAlarm(uuid: String, config: AlarmeePlatformConfiguration) {
    requirePlatformConfiguration(providedPlatformConfiguration = config, targetPlatformConfiguration = AlarmeeAndroidPlatformConfiguration::class)

    // Create the receiver intent with the alarm parameters
    val receiverIntent = Intent(applicationContext, NotificationBroadcastReceiver::class.java).apply {
        action = NotificationBroadcastReceiver.ALARM_ACTION
        putExtra(NotificationBroadcastReceiver.KEY_UUID, uuid)
    }

    // Create the broadcast pending intent
    val pendingIntent = PendingIntent.getBroadcast(
        applicationContext,
        uuid.hashCode(),
        receiverIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    // Cancel the alarm with AlarmManager
    applicationContext.getAlarmManager()?.let { alarmManager ->
        alarmManager.cancel(pendingIntent)

        // Notification canceled successfully
        println("Notification with ID '$uuid' canceled.")
    }
}

actual fun cancelAllAlarms(config: AlarmeePlatformConfiguration) {
    requirePlatformConfiguration(providedPlatformConfiguration = config, targetPlatformConfiguration = AlarmeeAndroidPlatformConfiguration::class)

    // Cancel all pending notifications
    applicationContext.getNotificationManager()?.let { notificationManager ->
        notificationManager.cancelAll()
    }

    // Note: Android doesn't provide a direct way to cancel all AlarmManager alarms
    // Individual alarms need to be canceled using their specific PendingIntents
    // For a complete solution, apps would need to maintain a registry of active alarm UUIDs
    println("All notifications canceled.")
}

actual fun immediateAlarm(alarmee: Alarmee, config: AlarmeePlatformConfiguration, onSuccess: () -> Unit) {
    requirePlatformConfiguration(providedPlatformConfiguration = config, targetPlatformConfiguration = AlarmeeAndroidPlatformConfiguration::class)
    validateNotificationChannelId(alarmee)

    alarmee.androidNotificationConfiguration.channelId?.let { channelId ->
        val priority = mapPriority(priority = alarmee.androidNotificationConfiguration.priority)


        scope.launch {
            val notification = NotificationFactory.create(
                context = applicationContext,
                channelId = channelId,
                title = alarmee.notificationTitle,
                body = alarmee.notificationBody,
                priority = priority,
                iconResId = config.iconResIdFor(alarmee),
                iconColor = config.iconColorFor(alarmee).toArgb(),
                soundFilename = config.soundFilenameOf(channelId),
                deepLinkUri = alarmee.deepLinkUri,
                imageUrl = alarmee.imageUrl,
                groupKey = alarmee.groupKey,
                isGroupSummary = alarmee.androidNotificationConfiguration.isGroupSummary,
                notificationUuid = alarmee.uuid,
                actions = alarmee.actions,
            )

            applicationContext.getNotificationManager()?.let { notificationManager ->
                if (notificationManager.areNotificationsEnabled()) {
                    notificationManager.notify(alarmee.uuid.hashCode(), notification)

                    // Notification sent
                    onSuccess()
                } else {
                    println("Notifications permission is not granted! Can't show the notification.")
                }
            }
        }
    }
}

/**
 * Creates the default notification channel and the app's other channels, and no other.
 */
private fun createNotificationChannels(config: AlarmeePlatformConfiguration) {
    requirePlatformConfiguration(providedPlatformConfiguration = config, targetPlatformConfiguration = AlarmeeAndroidPlatformConfiguration::class)

    // Create a notification channel for Android O and above
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val notificationChannelRegister = NotificationChannelRegister(context = applicationContext)

        config.channelsToCreate().forEach { channel ->
            notificationChannelRegister.register(id = channel.id, name = channel.name, importance = channel.importance, soundFilename = channel.soundFilename)
        }
    }
}

/** The default channel, then the app's other channels, each ID once: the default channel wins over a listed channel with its ID. */
private fun AlarmeeAndroidPlatformConfiguration.channelsToCreate(): List<AlarmeeNotificationChannel> =
    (listOf(defaultNotificationChannel) + notificationChannels).distinctBy { it.id }

/** The sound of the channel [channelId], if Alarmee created it with one. */
private fun AlarmeeAndroidPlatformConfiguration.soundFilenameOf(channelId: String?): String? =
    channelsToCreate().firstOrNull { it.id == channelId }?.soundFilename

/** The alarmee's own icon, or the configured one when it has none. */
private fun AlarmeeAndroidPlatformConfiguration.iconResIdFor(alarmee: Alarmee): Int =
    alarmee.androidNotificationConfiguration.iconResId ?: notificationIconResId

/** The alarmee's own icon color, or the configured one when it has none. */
private fun AlarmeeAndroidPlatformConfiguration.iconColorFor(alarmee: Alarmee): Color =
    alarmee.androidNotificationConfiguration.iconColor ?: notificationIconColor

/**
 * Makes sure the notification channel ID exists (only for devices running on Android 0 and above).
 */
private fun validateNotificationChannelId(alarmee: Alarmee) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        // Make sure channelId is not null
        requireNotNull(alarmee.androidNotificationConfiguration.channelId) { "androidNotificationConfiguration.channelId must not be null to schedule an Alarmee." }

        // Make sure channel exists
        applicationContext.getNotificationManager()?.let { notificationManager ->
            val channelId = alarmee.androidNotificationConfiguration.channelId
            val channelExists = notificationManager.notificationChannels.any { it.id == channelId }
            require(channelExists) {
                if (channelId == DEFAULT_NOTIFICATION_CHANNEL_ID) {
                    "The Alarmee is set with Alarmee's built-in notification channel (ID: $channelId), which does not exist. Since Alarmee 2.8.0, it is only created when AlarmeeAndroidPlatformConfiguration.defaultNotificationChannel is AlarmeeNotificationChannel.Default: set it, or use one of your own channels' IDs."
                } else {
                    "The Alarmee is set with a notification channel (ID: $channelId) that does not exist."
                }
            }
        }
    }
}

private fun getPendingIntent(
    alarmee: Alarmee,
    config: AlarmeePlatformConfiguration,
    repeatIntervalMillis: Long? = null,
    nextTriggerMillis: Long? = null,
    calendarRepeat: CalendarRepeat? = null,
): PendingIntent {
    requirePlatformConfiguration(providedPlatformConfiguration = config, targetPlatformConfiguration = AlarmeeAndroidPlatformConfiguration::class)

    val priority = mapPriority(priority = alarmee.androidNotificationConfiguration.priority)

    // Create the receiver intent with the alarm parameters
    val receiverIntent = Intent(applicationContext, NotificationBroadcastReceiver::class.java).apply {
        action = NotificationBroadcastReceiver.ALARM_ACTION
        putExtra(NotificationBroadcastReceiver.KEY_UUID, alarmee.uuid)
        putExtra(NotificationBroadcastReceiver.KEY_TITLE, alarmee.notificationTitle)
        putExtra(NotificationBroadcastReceiver.KEY_BODY, alarmee.notificationBody)
        putExtra(NotificationBroadcastReceiver.KEY_PRIORITY, priority)
        putExtra(NotificationBroadcastReceiver.KEY_CHANNEL_ID, alarmee.androidNotificationConfiguration.channelId)
        putExtra(NotificationBroadcastReceiver.KEY_ICON_RES_ID, config.iconResIdFor(alarmee))
        putExtra(NotificationBroadcastReceiver.KEY_ICON_COLOR, config.iconColorFor(alarmee).toArgb())
        putExtra(NotificationBroadcastReceiver.KEY_SOUND_FILENAME, config.soundFilenameOf(alarmee.androidNotificationConfiguration.channelId))
        putExtra(NotificationBroadcastReceiver.KEY_DEEP_LINK_URI, alarmee.deepLinkUri)
        putExtra(NotificationBroadcastReceiver.KEY_IMAGE_URL, alarmee.imageUrl)
        putExtra(NotificationBroadcastReceiver.KEY_GROUP_KEY, alarmee.groupKey)
        putExtra(NotificationBroadcastReceiver.KEY_IS_GROUP_SUMMARY, alarmee.androidNotificationConfiguration.isGroupSummary)

        // Serialize actions to JSON
        if (alarmee.actions.isNotEmpty()) {
            putExtra(NotificationBroadcastReceiver.KEY_ACTIONS_JSON, serializeActions(alarmee.actions))
        }

        // For exact repeating: pass interval so receiver can chain the next alarm
        if (repeatIntervalMillis != null) {
            putExtra(NotificationBroadcastReceiver.KEY_REPEAT_INTERVAL_MILLIS, repeatIntervalMillis)
        }

        // For exact repeating: pass the intended trigger time of the next occurrence so the
        // receiver can anchor the chain to the original schedule grid instead of drifting.
        if (nextTriggerMillis != null) {
            putExtra(NotificationBroadcastReceiver.KEY_NEXT_TRIGGER_MILLIS, nextTriggerMillis)
        }

        // For calendar repeating: pass the current occurrence so receiver can chain the next alarm
        calendarRepeat?.putInto(this)
    }

    // Create the broadcast pending intent
    return PendingIntent.getBroadcast(
        applicationContext,
        alarmee.uuid.hashCode(),
        receiverIntent,
        PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

private fun mapPriority(priority: AndroidNotificationPriority): Int =
    when (priority) {
        AndroidNotificationPriority.MINIMUM -> NotificationCompat.PRIORITY_MIN
        AndroidNotificationPriority.LOW -> NotificationCompat.PRIORITY_LOW
        AndroidNotificationPriority.DEFAULT -> NotificationCompat.PRIORITY_DEFAULT
        AndroidNotificationPriority.HIGH -> NotificationCompat.PRIORITY_HIGH
        AndroidNotificationPriority.MAXIMUM -> NotificationCompat.PRIORITY_MAX
    }

/**
 * Checks if the app can schedule exact alarms.
 * On Android 12+ (API 31+), this requires the SCHEDULE_EXACT_ALARM permission to be granted.
 */
private fun canScheduleExactAlarms(alarmManager: AlarmManager): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

/**
 * Serializes a list of notification actions to JSON format.
 */
private fun serializeActions(actions: List<NotificationAction>): String {
    val jsonArray = JSONArray()
    actions.forEach { action ->
        val jsonObject = JSONObject().apply {
            put("id", action.id)
            put("label", action.label)
            action.iconResId?.let { put("iconResId", it) }
        }
        jsonArray.put(jsonObject)
    }
    return jsonArray.toString()
}
