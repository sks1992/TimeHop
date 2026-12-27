package sk.sksv.timepassapp.core.model

/** Supported in-app activity notification types. */
enum class ActivityType {
    LIKE,
    COMMENT,
    FOLLOW,
    MENTION,
    ;

    companion object {
        fun fromFirestoreValue(raw: String?): ActivityType = when (raw?.trim()?.uppercase()) {
            "COMMENT" -> COMMENT
            "FOLLOW" -> FOLLOW
            "MENTION" -> MENTION
            else -> LIKE
        }
    }
}

/** Pure Kotlin domain representation of an in-app activity notification. */
data class ActivityNotification(
    val id: String,
    val recipientId: String,
    val actorId: String,
    val type: ActivityType,
    val postId: String = "",
    val commentText: String = "",
    val isRead: Boolean = false,
    val createdAtMillis: Long = 0L,
    val actorUsername: String = "",
    val actorDisplayName: String = "",
    val actorPhotoUrl: String = "",
    val postThumbnailUrl: String = "",
)
