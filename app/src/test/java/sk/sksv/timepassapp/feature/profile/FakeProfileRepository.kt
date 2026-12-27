package sk.sksv.timepassapp.feature.profile

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.profile.domain.repository.ProfileRepository

class FakeProfileRepository(
    initialUser: User? = null,
) : ProfileRepository {

    private val usersFlow = MutableStateFlow(
        initialUser?.let { mapOf(it.uid to it) } ?: emptyMap(),
    )

    var observeError: String? = null
    var uploadPhotoError: String? = null
    var updateProfileError: String? = null
    var uploadedUrlToReturn: String = "https://example.com/avatar.jpg"
    var uploadCalls: Int = 0
    var updateCalls: Int = 0
    var lastUpdatedPhotoUrl: String? = null

    fun putUser(user: User) {
        usersFlow.value = usersFlow.value + (user.uid to user)
    }

    override fun observeUserProfile(uid: String): Flow<AppResult<User>> {
        return usersFlow.map { map ->
            observeError?.let { return@map AppResult.Error(it) }
            val user = map[uid]
            if (user != null) {
                AppResult.Success(user)
            } else {
                AppResult.Error("Profile not found")
            }
        }
    }

    override suspend fun uploadProfilePhoto(uid: String, localPhotoUri: String): AppResult<String> {
        uploadCalls++
        uploadPhotoError?.let { return AppResult.Error(it) }
        return AppResult.Success(uploadedUrlToReturn)
    }

    override suspend fun updateProfile(
        uid: String,
        displayName: String,
        bio: String,
        photoUrl: String?,
    ): AppResult<User> {
        updateCalls++
        lastUpdatedPhotoUrl = photoUrl
        updateProfileError?.let { return AppResult.Error(it) }
        val existing = usersFlow.value[uid]
            ?: return AppResult.Error("Profile not found")
        val updated = existing.copy(
            displayName = displayName,
            bio = bio,
            photoUrl = photoUrl ?: existing.photoUrl,
        )
        putUser(updated)
        return AppResult.Success(updated)
    }
}
