package sk.sksv.timepassapp.feature.post.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.Comment
import sk.sksv.timepassapp.feature.post.domain.repository.CommentRepository
import javax.inject.Inject

/** Validates and posts a single-level reply under [parentCommentId]. */
class AddCommentReplyUseCase @Inject constructor(
    private val commentRepository: CommentRepository,
) {
    suspend operator fun invoke(
        postId: String,
        parentCommentId: String,
        authorId: String,
        text: String,
        replyToUsername: String = "",
    ): AppResult<Comment> {
        val normalizedPostId = postId.trim()
        val normalizedParentId = parentCommentId.trim()
        val normalizedAuthorId = authorId.trim()
        val normalizedText = text.trim()
        val normalizedReplyUser = replyToUsername.trim().removePrefix("@")

        if (normalizedPostId.isEmpty() || normalizedAuthorId.isEmpty()) {
            return AppResult.Error("Invalid post or user")
        }
        if (normalizedParentId.isEmpty()) {
            return AppResult.Error("Parent comment is required")
        }
        if (normalizedText.isEmpty()) {
            return AppResult.Error("Reply cannot be empty")
        }
        if (normalizedText.length > AddCommentUseCase.MAX_COMMENT_LENGTH) {
            return AppResult.Error(
                "Comment must be ${AddCommentUseCase.MAX_COMMENT_LENGTH} characters or less",
            )
        }
        return commentRepository.addComment(
            postId = normalizedPostId,
            authorId = normalizedAuthorId,
            text = normalizedText,
            parentCommentId = normalizedParentId,
            replyToUsername = normalizedReplyUser,
        )
    }
}
