package sk.sksv.timepassapp.feature.post.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.create.domain.repository.PostRepository
import sk.sksv.timepassapp.feature.create.domain.validation.PostValidator
import javax.inject.Inject

/** Validates ownership/caption length and updates a post's caption. */
class UpdatePostCaptionUseCase @Inject constructor(
    private val postRepository: PostRepository,
) {
    suspend operator fun invoke(
        postId: String,
        requesterId: String,
        caption: String,
    ): AppResult<Unit> {
        val normalizedPostId = postId.trim()
        val normalizedRequesterId = requesterId.trim()
        if (normalizedRequesterId.isEmpty()) {
            return AppResult.Error("Sign in required to edit a post")
        }
        if (normalizedPostId.isEmpty()) {
            return AppResult.Error("Post ID is required")
        }

        val normalizedCaption = PostValidator.normalizeCaption(caption)
        val captionError = PostValidator.validateCaption(normalizedCaption)
        if (captionError != null) {
            return AppResult.Error(captionError)
        }

        return postRepository.updatePostCaption(
            postId = normalizedPostId,
            requesterId = normalizedRequesterId,
            caption = normalizedCaption,
        )
    }
}
