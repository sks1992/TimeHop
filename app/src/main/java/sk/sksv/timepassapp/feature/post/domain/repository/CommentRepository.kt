package sk.sksv.timepassapp.feature.post.domain.repository

import kotlinx.coroutines.flow.Flow
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.Comment
import sk.sksv.timepassapp.feature.post.domain.model.LikeToggleResult

/** Contract for reading, adding, replying, liking, and deleting comments on a post. */
interface CommentRepository {
    fun observePostComments(postId: String, viewerUid: String = ""): Flow<AppResult<List<Comment>>>

    suspend fun addComment(
        postId: String,
        authorId: String,
        text: String,
        parentCommentId: String? = null,
        replyToUsername: String = "",
    ): AppResult<Comment>

    suspend fun toggleCommentLike(
        postId: String,
        commentId: String,
        userId: String,
    ): AppResult<LikeToggleResult>

    suspend fun deleteComment(postId: String, commentId: String, requesterId: String): AppResult<Unit>
}
