package sk.sksv.timepassapp.feature.post.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.post.domain.repository.BookmarkRepository
import javax.inject.Inject

/** Resolves which post IDs in a feed page are saved by the viewer. */
class GetSavedPostIdsUseCase @Inject constructor(
    private val bookmarkRepository: BookmarkRepository,
) {
    suspend operator fun invoke(userId: String, postIds: List<String>): AppResult<Set<String>> {
        val normalizedUserId = userId.trim()
        if (normalizedUserId.isEmpty()) {
            return AppResult.Success(emptySet())
        }
        val cleanPostIds = postIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanPostIds.isEmpty()) {
            return AppResult.Success(emptySet())
        }
        return bookmarkRepository.getSavedPostIds(normalizedUserId, cleanPostIds)
    }
}
