package sk.sksv.timepassapp.core.firebase.dto

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.core.model.Story
import sk.sksv.timepassapp.core.model.User

/** Firestore document schema for `stories/{storyId}`. */
@IgnoreExtraProperties
data class StoryDto(
    val id: String = "",
    val authorId: String = "",
    val mediaType: String = MediaType.IMAGE.name,
    val mediaUrl: String = "",
    val thumbnailUrl: String = "",
    val durationMs: Long = 0L,
    val expiresAtMillis: Long = 0L,
    @ServerTimestamp
    val createdAt: Timestamp? = null,
) {
    fun toDomain(
        author: User? = null,
        isViewedByViewer: Boolean = false,
        createdAtMillisOverride: Long? = null,
    ): Story {
        val resolvedType = MediaType.fromFirestoreValue(mediaType)
        val resolvedCreatedAt = createdAtMillisOverride ?: createdAt?.toDate()?.time ?: 0L
        return Story(
            id = id,
            authorId = authorId,
            mediaType = resolvedType,
            mediaUrl = mediaUrl,
            thumbnailUrl = thumbnailUrl.ifBlank { if (resolvedType == MediaType.IMAGE) mediaUrl else "" },
            durationMs = durationMs,
            createdAtMillis = resolvedCreatedAt,
            expiresAtMillis = expiresAtMillis,
            isViewedByViewer = isViewedByViewer,
            authorUsername = author?.username.orEmpty(),
            authorDisplayName = author?.displayName.orEmpty(),
            authorPhotoUrl = author?.photoUrl.orEmpty(),
        )
    }
}

/** Maps a Firestore `stories/{storyId}` snapshot into a domain [Story]. */
fun DocumentSnapshot.toStoryDomain(
    author: User? = null,
    isViewedByViewer: Boolean = false,
): Story? {
    val dto = toObject(StoryDto::class.java) ?: return null
    val estimatedMillis = getTimestamp(
        "createdAt",
        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
    )?.toDate()?.time ?: 0L
    val mapped = dto.toDomain(
        author = author,
        isViewedByViewer = isViewedByViewer,
        createdAtMillisOverride = estimatedMillis,
    )
    return if (mapped.id.isBlank()) mapped.copy(id = id) else mapped
}
