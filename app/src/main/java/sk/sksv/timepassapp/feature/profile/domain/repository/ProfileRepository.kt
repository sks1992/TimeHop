package sk.sksv.timepassapp.feature.profile.domain.repository

import kotlinx.coroutines.flow.Flow
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.User

/** Contract for loading and updating user profile data and avatars. */
interface ProfileRepository {
    fun observeUserProfile(uid: String): Flow<AppResult<User>>
    suspend fun uploadProfilePhoto(uid: String, localPhotoUri: String): AppResult<String>
    suspend fun updateProfile(
        uid: String,
        displayName: String,
        bio: String,
        photoUrl: String?,
    ): AppResult<User>
}
