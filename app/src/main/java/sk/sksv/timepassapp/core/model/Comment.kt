package sk.sksv.timepassapp.core.model

/** Domain representation of a post comment or single-level reply with like count and status. */
data class Comment(
    val id: String,
    val postId: String,
    val authorId: String,
    val text: String,
    val parentCommentId: String? = null,
    val replyToUsername: String = "",
    val likeCount: Int = 0,
    val isLikedByViewer: Boolean = false,
    val createdAtMillis: Long = 0L,
    val authorUsername: String = "",
    val authorDisplayName: String = "",
    val authorPhotoUrl: String = "",
) {
    val isReply: Boolean
        get() = !parentCommentId.isNullOrBlank()
}
