package sk.sksv.timepassapp.feature.post.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.feature.post.domain.repository.BookmarkRepository
import javax.inject.Inject

/** Streams the user's saved/bookmarked posts ordered most-recently-saved first. */
class GetSavedPostsUseCase @Inject constructor(
    private val bookmarkRepository: BookmarkRepository,
) {
    operator fun invoke(userId: String): Flow<AppResult<List<Post>>> {
        val normalizedUserId = userId.trim()
        if (normalizedUserId.isEmpty()) {
            return flowOf(AppResult.Error("User ID is required"))
        }
        return bookmarkRepository.observeSavedPosts(normalizedUserId)
    }
}
