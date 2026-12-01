package com.tweener.alarmee._internal

import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.tweener.alarmee.DEFAULT_NOTIFICATION_CHANNEL_ID
import com.tweener.alarmee.channel.NotificationChannelRegister
import com.tweener.kmpkit.kotlinextensions.getNotificationManager

/**
 * Single definition of Alarmee's default notification channel, [DEFAULT_NOTIFICATION_CHANNEL_ID], so that it has the same
 * settings whichever code path creates it.
 */
object DefaultNotificationChannel {

    private const val NAME = "Default Notification Channel"
    private const val PREFERENCES_NAME = "com.tweener.alarmee.defaultNotificationChannel"
    private const val KEY_INITIALIZED_AT_UPDATE_TIME = "initializedAtUpdateTime"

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

    /** Records that the installed build of the app has registered its notification channels. */
    fun rememberInitialization(context: Context) {
        lastUpdateTime(context)?.let { preferences(context).edit().putLong(KEY_INITIALIZED_AT_UPDATE_TIME, it).apply() }
    }

    /**
     * Creates the channel for a push if it is missing and the installed build of the app has been initialized, so that it never
     * preempts a channel the app defines with this ID. Returns whether the channel exists.
     */
    fun createIfMissingForPush(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true

        val notificationManager = context.getNotificationManager() ?: return false

        if (notificationManager.getNotificationChannel(DEFAULT_NOTIFICATION_CHANNEL_ID) == null &&
            preferences(context).getLong(KEY_INITIALIZED_AT_UPDATE_TIME, -1L) == lastUpdateTime(context)
        ) {
            createIfMissing(context = context)
        }

        return notificationManager.getNotificationChannel(DEFAULT_NOTIFICATION_CHANNEL_ID) != null
    }

    /** Changes on every install or update, so that a marker left by another build of the app never matches. */
    private fun lastUpdateTime(context: Context): Long? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0)).lastUpdateTime
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
        }
    }.getOrNull()

    private fun preferences(context: Context) =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
}
