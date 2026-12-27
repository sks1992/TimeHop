package sk.sksv.timepassapp.feature.profile.data.repository

import android.net.Uri
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.common.DispatcherProvider
import sk.sksv.timepassapp.core.firebase.ImageCompressor
import sk.sksv.timepassapp.core.firebase.dto.UserDto
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.profile.domain.repository.ProfileRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Firestore implementation of [ProfileRepository].
 * Encodes compressed profile avatars as compact JPEG Data URIs inside Firestore
 * while Firebase Storage billing is disabled; can be swapped to Storage later
 * without changing Domain or UI layers.
 */
@Singleton
class FirebaseProfileRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val imageCompressor: ImageCompressor,
    private val dispatchers: DispatcherProvider,
) : ProfileRepository {

    override fun observeUserProfile(uid: String): Flow<AppResult<User>> = callbackFlow {
        val registration = firestore.collection(COLLECTION_USERS)
            .document(uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(
                        AppResult.Error(
                            error.localizedMessage ?: "Unable to load profile",
                            error,
                        ),
                    )
                    return@addSnapshotListener
                }
                if (snapshot != null && snapshot.exists()) {
                    val dto = snapshot.toObject(UserDto::class.java)
                    if (dto != null) {
                        trySend(AppResult.Success(dto.toDomain()))
                    } else {
                        trySend(AppResult.Error("Invalid profile data"))
                    }
                } else if (snapshot != null && !snapshot.metadata.isFromCache) {
                    trySend(AppResult.Error("Profile not found"))
                }
            }
        awaitClose { registration.remove() }
    }

    override suspend fun uploadProfilePhoto(
        uid: String,
        localPhotoUri: String,
    ): AppResult<String> = withContext(dispatchers.io) {
        try {
            val dataUri = imageCompressor.compressToDataUri(
                uri = Uri.parse(localPhotoUri),
                maxDimensionPx = AVATAR_MAX_DIMENSION_PX,
                maxBytes = AVATAR_MAX_BYTES,
            )
            AppResult.Success(dataUri)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapError(throwable), throwable)
        }
    }

    override suspend fun updateProfile(
        uid: String,
        displayName: String,
        bio: String,
        photoUrl: String?,
    ): AppResult<User> = withContext(dispatchers.io) {
        try {
            val updates = mutableMapOf<String, Any>(
                "displayName" to displayName,
                "bio" to bio,
            )
            if (photoUrl != null) {
                updates["photoUrl"] = photoUrl
            }

            val userRef = firestore.collection(COLLECTION_USERS).document(uid)
            userRef.update(updates).await()
            val updated = userRef.get(Source.SERVER).await().toObject(UserDto::class.java)
                ?: return@withContext AppResult.Error("Updated profile could not be read")
            AppResult.Success(updated.toDomain())
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapError(throwable), throwable)
        }
    }

    private fun mapError(throwable: Throwable): String = when (throwable) {
        is FirebaseNetworkException -> "Network error. Check your internet connection."
        else -> throwable.localizedMessage ?: "Failed to update profile"
    }

    private companion object {
        const val COLLECTION_USERS = "users"
        const val AVATAR_MAX_DIMENSION_PX = 480
        const val AVATAR_MAX_BYTES = 180_000
    }
}
