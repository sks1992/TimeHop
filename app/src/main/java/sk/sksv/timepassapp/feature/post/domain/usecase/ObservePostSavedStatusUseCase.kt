package sk.sksv.timepassapp.feature.post.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.post.domain.repository.BookmarkRepository
import javax.inject.Inject

/** Observes whether the signed-in user has saved a given post. */
class ObservePostSavedStatusUseCase @Inject constructor(
    private val bookmarkRepository: BookmarkRepository,
) {
    operator fun invoke(postId: String, userId: String): Flow<AppResult<Boolean>> {
        val normalizedPostId = postId.trim()
        val normalizedUserId = userId.trim()
        if (normalizedPostId.isEmpty() || normalizedUserId.isEmpty()) {
            return flowOf(AppResult.Success(false))
        }
        return bookmarkRepository.observePostSavedStatus(normalizedPostId, normalizedUserId)
    }
}
