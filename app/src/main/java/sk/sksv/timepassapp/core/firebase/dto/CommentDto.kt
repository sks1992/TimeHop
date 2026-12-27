package sk.sksv.timepassapp.core.firebase.dto

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import sk.sksv.timepassapp.core.model.Comment
import sk.sksv.timepassapp.core.model.User

/** Firestore document schema for `posts/{postId}/comments/{commentId}`. */
@IgnoreExtraProperties
data class CommentDto(
    val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val text: String = "",
    val parentCommentId: String? = null,
    val replyToUsername: String = "",
    val likeCount: Int = 0,
    @ServerTimestamp
    val createdAt: Timestamp? = null,
) {
    fun toDomain(
        author: User? = null,
        isLikedByViewer: Boolean = false,
        createdAtMillisOverride: Long? = null,
        postIdOverride: String = "",
    ): Comment = Comment(
        id = id,
        postId = postId.ifBlank { postIdOverride },
        authorId = authorId,
        text = text,
        parentCommentId = parentCommentId?.takeIf { it.isNotBlank() },
        replyToUsername = replyToUsername,
        likeCount = likeCount.coerceAtLeast(0),
        isLikedByViewer = isLikedByViewer,
        createdAtMillis = createdAtMillisOverride ?: createdAt?.toDate()?.time ?: 0L,
        authorUsername = author?.username.orEmpty(),
        authorDisplayName = author?.displayName.orEmpty(),
        authorPhotoUrl = author?.photoUrl.orEmpty(),
    )
}

/** Maps a Firestore comment snapshot into a domain [Comment] using estimated server timestamps. */
fun DocumentSnapshot.toCommentDomain(
    postIdOverride: String = "",
    author: User? = null,
    isLikedByViewer: Boolean = false,
): Comment? {
    val dto = toObject(CommentDto::class.java) ?: return null
    val estimatedMillis = getTimestamp(
        "createdAt",
        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
    )?.toDate()?.time ?: 0L
    return dto.toDomain(
        author = author,
        isLikedByViewer = isLikedByViewer,
        createdAtMillisOverride = estimatedMillis,
        postIdOverride = postIdOverride,
    ).let {
        if (it.id.isBlank()) it.copy(id = id) else it
    }
}
