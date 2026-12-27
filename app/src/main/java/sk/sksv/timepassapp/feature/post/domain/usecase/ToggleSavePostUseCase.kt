package sk.sksv.timepassapp.feature.post.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.post.domain.repository.BookmarkRepository
import javax.inject.Inject

/** Saves or unsaves a post for the signed-in user. */
class ToggleSavePostUseCase @Inject constructor(
    private val bookmarkRepository: BookmarkRepository,
) {
    suspend operator fun invoke(
        postId: String,
        userId: String,
        desiredSaved: Boolean,
    ): AppResult<Boolean> {
        val normalizedPostId = postId.trim()
        val normalizedUserId = userId.trim()
        if (normalizedUserId.isEmpty()) {
            return AppResult.Error("Sign in required to save posts")
        }
        if (normalizedPostId.isEmpty()) {
            return AppResult.Error("Post ID is required")
        }
        return bookmarkRepository.setSaved(normalizedPostId, normalizedUserId, desiredSaved)
    }
}
