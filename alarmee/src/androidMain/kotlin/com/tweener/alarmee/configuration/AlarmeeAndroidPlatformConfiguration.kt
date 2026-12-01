package com.tweener.alarmee.configuration

import androidx.compose.ui.graphics.Color
import com.tweener.alarmee.DEFAULT_NOTIFICATION_CHANNEL_ID
import com.tweener.alarmee.channel.AlarmeeNotificationChannel

/**
 * @author Vivien Mahe
 * @since 20/11/2024
 */
data class AlarmeeAndroidPlatformConfiguration(
    val notificationIconResId: Int,
    val notificationIconColor: Color = Color.Transparent,
    val notificationChannels: List<AlarmeeNotificationChannel>,
    val useExactScheduling: Boolean = false,

    /**
     * Whether initialization creates Alarmee's default notification channel, [DEFAULT_NOTIFICATION_CHANNEL_ID].
     * When `false`, it is created on first use instead, by an alarmee or by a push that `alarmee-push` displays after initialization, and an existing one is kept.
     * Has no effect when [notificationChannels] contains a channel with that ID.
     */
    val createDefaultNotificationChannel: Boolean = true,
) : AlarmeePlatformConfiguration
