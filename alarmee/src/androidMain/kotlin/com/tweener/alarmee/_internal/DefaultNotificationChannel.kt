package com.tweener.alarmee._internal

import android.content.Context
import com.tweener.alarmee.DEFAULT_NOTIFICATION_CHANNEL_ID

/**
 * The channel a notification is posted on when it names none:
 * `AlarmeeAndroidPlatformConfiguration.defaultNotificationChannel`. Pushes displayed by
 * `alarmee-push` use it.
 *
 * It is REMEMBERED rather than passed, for the same reason as [NotificationAppearance]:
 * `AlarmeeFirebaseMessagingService` can run in a process where `initialize()` never
 * ran. Until an initialization has written it, [DEFAULT_NOTIFICATION_CHANNEL_ID] is
 * used, which is the channel versions before 2.8.0 posted pushes on.
 *
 * @author Vivien Mahe
 * @since 02/12/2026
 */
object DefaultNotificationChannel {

    private const val PREFERENCES_NAME = "com.tweener.alarmee.defaultNotificationChannel"
    private const val KEY_CHANNEL_ID = "channelId"

    @Volatile
    private var cachedId: String? = null

    /** Records the channel the last initialization configured as the default one. */
    fun remember(context: Context, channelId: String) {
        cachedId = channelId

        preferences(context).edit().putString(KEY_CHANNEL_ID, channelId).apply()
    }

    /** The default channel's ID, falling back to [DEFAULT_NOTIFICATION_CHANNEL_ID]. */
    fun id(context: Context): String =
        cachedId
            ?: preferences(context).getString(KEY_CHANNEL_ID, null)?.also { cachedId = it }
            ?: DEFAULT_NOTIFICATION_CHANNEL_ID

    private fun preferences(context: Context) =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
}
