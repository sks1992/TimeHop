package sk.sksv.timepassapp.feature.profile.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.profile.domain.repository.ProfileRepository
import javax.inject.Inject

/** Uploads a new profile photo to Storage and returns its download URL. */
class UploadProfilePhotoUseCase @Inject constructor(
    private val profileRepository: ProfileRepository,
) {
    suspend operator fun invoke(uid: String, localPhotoUri: String): AppResult<String> {
        if (uid.isBlank()) {
            return AppResult.Error("Sign in required to upload a photo")
        }
        if (localPhotoUri.isBlank()) {
            return AppResult.Error("Select a photo before uploading")
        }
        return profileRepository.uploadProfilePhoto(uid.trim(), localPhotoUri.trim())
    }
}
