package sk.sksv.timepassapp.core.firebase.dto

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp
import sk.sksv.timepassapp.core.model.ActivityNotification
import sk.sksv.timepassapp.core.model.ActivityType
import sk.sksv.timepassapp.core.model.User

/** Firestore document schema for `users/{uid}/notifications/{notificationId}`. */
@IgnoreExtraProperties
data class NotificationDto(
    val id: String = "",
    val recipientId: String = "",
    val actorId: String = "",
    val type: String = ActivityType.LIKE.name,
    val postId: String = "",
    val commentText: String = "",
    @get:PropertyName("isRead")
    @set:PropertyName("isRead")
    var isRead: Boolean = false,
    @ServerTimestamp
    val createdAt: Timestamp? = null,
) {
    fun toDomain(
        actor: User? = null,
        postThumbnailUrl: String = "",
        createdAtMillisOverride: Long? = null,
    ): ActivityNotification = ActivityNotification(
        id = id,
        recipientId = recipientId,
        actorId = actorId,
        type = ActivityType.fromFirestoreValue(type),
        postId = postId,
        commentText = commentText,
        isRead = isRead,
        createdAtMillis = createdAtMillisOverride ?: createdAt?.toDate()?.time ?: 0L,
        actorUsername = actor?.username.orEmpty(),
        actorDisplayName = actor?.displayName.orEmpty(),
        actorPhotoUrl = actor?.photoUrl.orEmpty(),
        postThumbnailUrl = postThumbnailUrl,
    )
}

/** Maps a Firestore `users/{uid}/notifications/{notificationId}` snapshot into [ActivityNotification]. */
fun DocumentSnapshot.toNotificationDomain(
    actor: User? = null,
    postThumbnailUrl: String = "",
): ActivityNotification? {
    val dto = toObject(NotificationDto::class.java) ?: return null
    val estimatedMillis = getTimestamp(
        "createdAt",
        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
    )?.toDate()?.time ?: 0L
    val mapped = dto.toDomain(
        actor = actor,
        postThumbnailUrl = postThumbnailUrl,
        createdAtMillisOverride = estimatedMillis,
    )
    return if (mapped.id.isBlank()) mapped.copy(id = id) else mapped
}
