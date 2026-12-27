package sk.sksv.timepassapp.feature.profile.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.profile.domain.repository.ProfileRepository
import javax.inject.Inject

/** Streams a user's live profile and counts by user ID. */
class GetUserProfileUseCase @Inject constructor(
    private val profileRepository: ProfileRepository,
) {
    operator fun invoke(uid: String): Flow<AppResult<User>> {
        if (uid.isBlank()) {
            return flowOf(AppResult.Error("User ID is required"))
        }
        return profileRepository.observeUserProfile(uid.trim())
    }
}
