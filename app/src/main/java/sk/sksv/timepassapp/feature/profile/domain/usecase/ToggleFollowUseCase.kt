package sk.sksv.timepassapp.feature.profile.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.profile.domain.repository.FollowRepository
import javax.inject.Inject

/** Toggles follow state between [followerUid] and [targetUid], updating follower/following counts. */
class ToggleFollowUseCase @Inject constructor(
    private val followRepository: FollowRepository,
) {
    suspend operator fun invoke(followerUid: String, targetUid: String): AppResult<Boolean> {
        val normalizedFollower = followerUid.trim()
        val normalizedTarget = targetUid.trim()
        if (normalizedFollower.isEmpty()) {
            return AppResult.Error("Sign in required to follow users")
        }
        if (normalizedTarget.isEmpty()) {
            return AppResult.Error("User ID is required")
        }
        if (normalizedFollower == normalizedTarget) {
            return AppResult.Error("You cannot follow yourself")
        }
        return followRepository.toggleFollow(normalizedFollower, normalizedTarget)
    }
}
