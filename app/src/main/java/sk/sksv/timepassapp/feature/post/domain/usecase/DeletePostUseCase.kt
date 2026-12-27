package sk.sksv.timepassapp.feature.post.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.create.domain.repository.PostRepository
import javax.inject.Inject

/** Verifies ownership/inputs and deletes the user's own post. */
class DeletePostUseCase @Inject constructor(
    private val postRepository: PostRepository,
) {
    suspend operator fun invoke(postId: String, requesterId: String): AppResult<Unit> {
        val normalizedPostId = postId.trim()
        val normalizedRequesterId = requesterId.trim()
        if (normalizedRequesterId.isEmpty()) {
            return AppResult.Error("Sign in required to delete a post")
        }
        if (normalizedPostId.isEmpty()) {
            return AppResult.Error("Post ID is required")
        }
        return postRepository.deletePost(normalizedPostId, normalizedRequesterId)
    }
}
