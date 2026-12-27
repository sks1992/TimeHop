package sk.sksv.timepassapp.core.model

/** Ephemeral 24-hour photo or short video story item. */
data class Story(
    val id: String,
    val authorId: String,
    val mediaType: MediaType = MediaType.IMAGE,
    val mediaUrl: String,
    val thumbnailUrl: String = "",
    val durationMs: Long = 0L,
    val createdAtMillis: Long = 0L,
    val expiresAtMillis: Long = 0L,
    val isViewedByViewer: Boolean = false,
    val authorUsername: String = "",
    val authorDisplayName: String = "",
    val authorPhotoUrl: String = "",
) {
    val isVideo: Boolean
        get() = mediaType == MediaType.VIDEO && mediaUrl.isNotBlank()

    fun isExpiredAt(nowMillis: Long): Boolean = expiresAtMillis <= nowMillis
}

/** Stories grouped by author for the horizontal Stories tray and Story Viewer pager. */
data class StoryGroup(
    val authorId: String,
    val authorUsername: String = "",
    val authorDisplayName: String = "",
    val authorPhotoUrl: String = "",
    val stories: List<Story>,
    val isOwnStory: Boolean = false,
    val hasUnviewed: Boolean = false,
)

/** Viewer metadata displayed in the "Seen by" sheet for a user's own story. */
data class StoryViewer(
    val uid: String,
    val username: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val viewedAtMillis: Long = 0L,
)
