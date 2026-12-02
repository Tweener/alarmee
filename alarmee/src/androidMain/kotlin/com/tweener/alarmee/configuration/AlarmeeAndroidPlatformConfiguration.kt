package com.tweener.alarmee.configuration

import androidx.compose.ui.graphics.Color
import com.tweener.alarmee.channel.AlarmeeNotificationChannel

/**
 * @property notificationChannels The app's notification channels, created by Alarmee on Android 8.0+.
 * @property defaultNotificationChannel The channel pushes displayed by `alarmee-push` are posted on, required even without `alarmee-push`.
 * Pass one of your own channels so that Alarmee creates no channel of its own, or [AlarmeeNotificationChannel.Default] for Alarmee's
 * built-in "Default Notification Channel". It is always created, once if [notificationChannels] also lists it, and takes precedence
 * over a channel of that list with the same ID.
 *
 * @author Vivien Mahe
 * @since 20/11/2024
 */
data class AlarmeeAndroidPlatformConfiguration(
    val notificationIconResId: Int,
    val notificationIconColor: Color = Color.Transparent,
    val notificationChannels: List<AlarmeeNotificationChannel> = emptyList(),
    val defaultNotificationChannel: AlarmeeNotificationChannel,
    val useExactScheduling: Boolean = false,
) : AlarmeePlatformConfiguration
