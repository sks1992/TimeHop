package sk.sksv.timepassapp.feature.profile.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.profile.domain.repository.ProfileRepository
import sk.sksv.timepassapp.feature.profile.domain.validation.ProfileValidator
import javax.inject.Inject

/** Validates profile inputs, optionally uploads a new avatar, and persists changes. */
class UpdateProfileUseCase @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val uploadProfilePhotoUseCase: UploadProfilePhotoUseCase,
) {
    suspend operator fun invoke(
        uid: String,
        displayName: String,
        bio: String,
        newPhotoUri: String? = null,
    ): AppResult<User> {
        if (uid.isBlank()) {
            return AppResult.Error("Sign in required to update profile")
        }

        val normalizedDisplayName = ProfileValidator.normalizeDisplayName(displayName)
        val normalizedBio = ProfileValidator.normalizeBio(bio)
        val validationError = ProfileValidator.validateDisplayName(normalizedDisplayName)
            ?: ProfileValidator.validateBio(normalizedBio)
        if (validationError != null) {
            return AppResult.Error(validationError)
        }

        val uploadedPhotoUrl = if (!newPhotoUri.isNullOrBlank()) {
            when (val uploadResult = uploadProfilePhotoUseCase(uid, newPhotoUri)) {
                is AppResult.Error -> return uploadResult
                is AppResult.Success -> uploadResult.data
            }
        } else {
            null
        }

        return profileRepository.updateProfile(
            uid = uid.trim(),
            displayName = normalizedDisplayName,
            bio = normalizedBio,
            photoUrl = uploadedPhotoUrl,
        )
    }
}
