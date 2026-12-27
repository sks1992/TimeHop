package sk.sksv.timepassapp.feature.notifications.data.service

import android.Manifest
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import sk.sksv.timepassapp.MainActivity
import sk.sksv.timepassapp.R
import sk.sksv.timepassapp.core.telemetry.domain.TelemetryTracker
import sk.sksv.timepassapp.feature.notifications.data.NotificationChannels
import sk.sksv.timepassapp.feature.notifications.domain.repository.PushRepository

@EntryPoint
@InstallIn(SingletonComponent::class)
interface MessagingServiceEntryPoint {
    fun pushRepository(): PushRepository
    fun firebaseAuth(): FirebaseAuth
    fun telemetryTracker(): TelemetryTracker
}

/** Handles incoming FCM pushes and token refreshes with deep-link routing into TimeHop. */
class TimeHopFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun resolveEntryPoint(): MessagingServiceEntryPoint? = try {
        EntryPointAccessors.fromApplication(applicationContext, MessagingServiceEntryPoint::class.java)
    } catch (_: IllegalStateException) {
        null
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val entryPoint = resolveEntryPoint() ?: return
        val uid = entryPoint.firebaseAuth().currentUser?.uid.orEmpty()
        if (uid.isNotBlank()) {
            serviceScope.launch {
                entryPoint.pushRepository().saveToken(uid, token)
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        NotificationChannels.ensureCreated(applicationContext)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val data = remoteMessage.data
        val title = remoteMessage.notification?.title ?: data["title"].orEmpty().ifBlank { "TimeHop" }
        val body = remoteMessage.notification?.body ?: data["body"].orEmpty()
        if (body.isBlank()) return

        val type = data["type"].orEmpty().uppercase()
        val channelId = if (type == "MESSAGE" || type == "DM") {
            NotificationChannels.CHANNEL_MESSAGES
        } else {
            NotificationChannels.CHANNEL_SOCIAL
        }

        val deepLinkUri = buildDeepLinkUri(data)
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (deepLinkUri != null) {
                action = Intent.ACTION_VIEW
                this.data = deepLinkUri
            }
        }
        val requestCode = (remoteMessage.messageId ?: body).hashCode()
        val pendingIntent = PendingIntent.getActivity(
            this,
            requestCode,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setColor(ContextCompat.getColor(this, R.color.timehop_coral))
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setPriority(
                if (channelId == NotificationChannels.CHANNEL_MESSAGES) {
                    NotificationCompat.PRIORITY_HIGH
                } else {
                    NotificationCompat.PRIORITY_DEFAULT
                },
            )
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(this).notify(requestCode, notification)
        } catch (security: SecurityException) {
            resolveEntryPoint()?.telemetryTracker()?.recordNonFatal(
                security,
                "push_notification_permission_missing",
            )
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun buildDeepLinkUri(data: Map<String, String>): Uri? {
        val postId = data["postId"]?.trim()?.takeIf { it.isNotEmpty() }
        if (postId != null) {
            return Uri.parse("timehop://post/$postId")
        }
        val actorId = data["actorId"]?.trim()?.takeIf { it.isNotEmpty() }
        if (actorId != null) {
            return Uri.parse("timehop://user/$actorId")
        }
        return null
    }
}
