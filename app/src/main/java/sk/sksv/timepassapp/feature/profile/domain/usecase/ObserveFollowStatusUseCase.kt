package sk.sksv.timepassapp.feature.profile.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.profile.domain.repository.FollowRepository
import javax.inject.Inject

/** Streams whether [followerUid] currently follows [targetUid]. */
class ObserveFollowStatusUseCase @Inject constructor(
    private val followRepository: FollowRepository,
) {
    operator fun invoke(followerUid: String, targetUid: String): Flow<AppResult<Boolean>> {
        val normalizedFollower = followerUid.trim()
        val normalizedTarget = targetUid.trim()
        if (normalizedFollower.isEmpty() || normalizedTarget.isEmpty() || normalizedFollower == normalizedTarget) {
            return flowOf(AppResult.Success(false))
        }
        return followRepository.observeIsFollowing(normalizedFollower, normalizedTarget)
    }
}
