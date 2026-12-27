package sk.sksv.timepassapp.feature.post.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.post.domain.repository.CommentRepository
import javax.inject.Inject

/** Validates inputs and deletes a comment if requested by its author or the post owner. */
class DeleteCommentUseCase @Inject constructor(
    private val commentRepository: CommentRepository,
) {
    suspend operator fun invoke(
        postId: String,
        commentId: String,
        requesterId: String,
    ): AppResult<Unit> {
        val normalizedPostId = postId.trim()
        val normalizedCommentId = commentId.trim()
        val normalizedRequesterId = requesterId.trim()
        if (normalizedRequesterId.isEmpty()) {
            return AppResult.Error("Sign in required to delete a comment")
        }
        if (normalizedPostId.isEmpty()) {
            return AppResult.Error("Post ID is required")
        }
        if (normalizedCommentId.isEmpty()) {
            return AppResult.Error("Comment ID is required")
        }
        return commentRepository.deleteComment(
            postId = normalizedPostId,
            commentId = normalizedCommentId,
            requesterId = normalizedRequesterId,
        )
    }
}
