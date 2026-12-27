package sk.sksv.timepassapp.feature.post.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.post.domain.model.LikeToggleResult
import sk.sksv.timepassapp.feature.post.domain.repository.CommentRepository
import javax.inject.Inject

/** Validates inputs and toggles a viewer's like on an individual comment or reply. */
class ToggleCommentLikeUseCase @Inject constructor(
    private val commentRepository: CommentRepository,
) {
    suspend operator fun invoke(
        postId: String,
        commentId: String,
        userId: String,
    ): AppResult<LikeToggleResult> {
        val normalizedPostId = postId.trim()
        val normalizedCommentId = commentId.trim()
        val normalizedUserId = userId.trim()
        if (normalizedUserId.isEmpty()) {
            return AppResult.Error("Sign in required to like a comment")
        }
        if (normalizedPostId.isEmpty() || normalizedCommentId.isEmpty()) {
            return AppResult.Error("Invalid post or comment")
        }
        return commentRepository.toggleCommentLike(
            postId = normalizedPostId,
            commentId = normalizedCommentId,
            userId = normalizedUserId,
        )
    }
}
