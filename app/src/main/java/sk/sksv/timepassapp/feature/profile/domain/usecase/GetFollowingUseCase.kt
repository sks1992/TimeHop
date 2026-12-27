package sk.sksv.timepassapp.feature.profile.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.profile.domain.repository.FollowRepository
import javax.inject.Inject

/** Fetches the list of users that [uid] is following. */
class GetFollowingUseCase @Inject constructor(
    private val followRepository: FollowRepository,
) {
    suspend operator fun invoke(uid: String): AppResult<List<User>> {
        val normalizedUid = uid.trim()
        if (normalizedUid.isEmpty()) {
            return AppResult.Error("User ID is required")
        }
        return followRepository.getFollowing(normalizedUid)
    }
}
