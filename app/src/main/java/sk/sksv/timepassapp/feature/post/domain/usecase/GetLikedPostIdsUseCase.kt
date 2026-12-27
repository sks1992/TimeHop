package sk.sksv.timepassapp.feature.post.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.post.domain.repository.LikeRepository
import javax.inject.Inject

/** Resolves which post IDs in a feed page are liked by [userId]. */
class GetLikedPostIdsUseCase @Inject constructor(
    private val likeRepository: LikeRepository,
) {
    suspend operator fun invoke(userId: String, postIds: List<String>): AppResult<Set<String>> {
        if (userId.isBlank()) {
            return AppResult.Error("Invalid user")
        }
        val cleanIds = postIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) {
            return AppResult.Success(emptySet())
        }
        return likeRepository.getLikedPostIds(userId = userId.trim(), postIds = cleanIds)
    }
}
