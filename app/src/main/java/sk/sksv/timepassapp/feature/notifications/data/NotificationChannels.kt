package sk.sksv.timepassapp.feature.notifications.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

/** Creates and exposes TimeHop Android notification channels on API 26+. */
object NotificationChannels {
    const val CHANNEL_SOCIAL = "timehop_social"
    const val CHANNEL_MESSAGES = "timehop_messages"

    fun ensureCreated(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val socialChannel = NotificationChannel(
            CHANNEL_SOCIAL,
            "Likes, Comments & Follows",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Social activity alerts for likes, comments, mentions, and new followers"
        }

        val messagesChannel = NotificationChannel(
            CHANNEL_MESSAGES,
            "Direct Messages",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "1-to-1 direct messages and shared posts from people on TimeHop"
        }

        manager.createNotificationChannels(listOf(socialChannel, messagesChannel))
    }
}
