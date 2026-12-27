package sk.sksv.timepassapp.feature.post.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.Comment
import sk.sksv.timepassapp.feature.post.domain.repository.CommentRepository
import javax.inject.Inject

/** Validates and posts a comment on [postId], incrementing `commentCount` atomically. */
class AddCommentUseCase @Inject constructor(
    private val commentRepository: CommentRepository,
) {
    suspend operator fun invoke(
        postId: String,
        authorId: String,
        text: String,
    ): AppResult<Comment> {
        if (postId.isBlank() || authorId.isBlank()) {
            return AppResult.Error("Invalid post or user")
        }
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            return AppResult.Error("Comment cannot be empty")
        }
        if (trimmed.length > MAX_COMMENT_LENGTH) {
            return AppResult.Error("Comment must be $MAX_COMMENT_LENGTH characters or less")
        }
        return commentRepository.addComment(
            postId = postId.trim(),
            authorId = authorId.trim(),
            text = trimmed,
        )
    }

    companion object {
        const val MAX_COMMENT_LENGTH = 500
    }
}
