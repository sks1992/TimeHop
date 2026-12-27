package sk.sksv.timepassapp.core.firebase.dto

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.core.model.User

/** Firestore document schema for `posts/{postId}`. */
@IgnoreExtraProperties
data class PostDto(
    val id: String = "",
    val authorId: String = "",
    val caption: String = "",
    val photoUrl: String = "",
    val photoUrls: List<String> = emptyList(),
    val mediaType: String = MediaType.IMAGE.name,
    val videoUrl: String = "",
    val thumbnailUrl: String = "",
    val durationMs: Long = 0L,
    val hashtags: List<String> = emptyList(),
    val likeCount: Int = 0,
    val commentCount: Int = 0,
    @ServerTimestamp
    val createdAt: Timestamp? = null,
) {
    fun toDomain(
        author: User? = null,
        createdAtMillisOverride: Long? = null,
    ): Post {
        val resolvedType = MediaType.fromFirestoreValue(mediaType)
        val resolvedPhotoUrls = photoUrls.filter { it.isNotBlank() }.ifEmpty {
            if (photoUrl.isNotBlank() && resolvedType == MediaType.IMAGE) listOf(photoUrl) else emptyList()
        }
        val resolvedPrimaryPhoto = photoUrl.ifBlank { resolvedPhotoUrls.firstOrNull().orEmpty() }
        val resolvedThumbnail = thumbnailUrl.ifBlank {
            if (resolvedType == MediaType.VIDEO) resolvedPrimaryPhoto else ""
        }
        return Post(
            id = id,
            authorId = authorId,
            caption = caption,
            photoUrl = resolvedPrimaryPhoto,
            photoUrls = resolvedPhotoUrls,
            mediaType = resolvedType,
            videoUrl = videoUrl,
            thumbnailUrl = resolvedThumbnail,
            durationMs = durationMs,
            hashtags = hashtags.map { it.trim().lowercase() }.filter { it.isNotBlank() }.distinct(),
            likeCount = likeCount,
            commentCount = commentCount,
            createdAtMillis = createdAtMillisOverride ?: createdAt?.toDate()?.time ?: 0L,
            authorUsername = author?.username.orEmpty(),
            authorDisplayName = author?.displayName.orEmpty(),
            authorPhotoUrl = author?.photoUrl.orEmpty(),
        )
    }
}

/** Maps a Firestore `posts/{postId}` snapshot into a domain [Post] using estimated server timestamps. */
fun DocumentSnapshot.toPostDomain(author: User? = null): Post? {
    val dto = toObject(PostDto::class.java) ?: return null
    val estimatedMillis = getTimestamp(
        "createdAt",
        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
    )?.toDate()?.time ?: 0L
    return dto.toDomain(author = author, createdAtMillisOverride = estimatedMillis).let {
        if (it.id.isBlank()) it.copy(id = id) else it
    }
}
