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
     * Has no effect when [notificationChannels] contains a channel with that ID.
     *
     * With `alarmee-push`, the channel is still created when the first push whose data contains both `title` and `body` is displayed.
     * Setting this to `false` does not delete a previously created channel.
     */
    val createDefaultNotificationChannel: Boolean = true,
) : AlarmeePlatformConfiguration
