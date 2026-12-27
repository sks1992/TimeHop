package sk.sksv.timepassapp.feature.post.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.post.domain.repository.LikeRepository
import javax.inject.Inject

/** Observes in real time whether [userId] has liked [postId]. */
class ObservePostLikeStatusUseCase @Inject constructor(
    private val likeRepository: LikeRepository,
) {
    operator fun invoke(postId: String, userId: String): Flow<AppResult<Boolean>> {
        if (postId.isBlank() || userId.isBlank()) {
            return flowOf(AppResult.Error("Invalid post or user"))
        }
        return likeRepository.observePostLikeStatus(postId = postId.trim(), userId = userId.trim())
    }
}
