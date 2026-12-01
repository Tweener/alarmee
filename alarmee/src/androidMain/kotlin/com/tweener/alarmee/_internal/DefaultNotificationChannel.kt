package com.tweener.alarmee._internal

import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.tweener.alarmee.DEFAULT_NOTIFICATION_CHANNEL_ID
import com.tweener.alarmee.channel.NotificationChannelRegister

/**
 * Single definition of Alarmee's default notification channel, [DEFAULT_NOTIFICATION_CHANNEL_ID], shared by initialization
 * and `AlarmeeFirebaseMessagingService` so that the channel has the same settings regardless of which one creates it.
 */
object DefaultNotificationChannel {

    private const val NAME = "Default Notification Channel"

    /** Creates the channel if it does not exist. Has no effect below Android 8.0 (API 26). */
    fun createIfMissing(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannelRegister(context = context).register(
                id = DEFAULT_NOTIFICATION_CHANNEL_ID,
                name = NAME,
                importance = NotificationManager.IMPORTANCE_HIGH,
            )
        }
    }
}
