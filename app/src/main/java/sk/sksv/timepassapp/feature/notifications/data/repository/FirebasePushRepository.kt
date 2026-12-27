package sk.sksv.timepassapp.feature.notifications.data.repository

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.common.DispatcherProvider
import sk.sksv.timepassapp.feature.notifications.domain.repository.PushRepository
import javax.inject.Inject
import javax.inject.Singleton

/** Firestore + FCM implementation of [PushRepository] persisting tokens at `users/{uid}/fcmTokens/{tokenId}`. */
@Singleton
class FirebasePushRepository @Inject constructor(
    private val firebaseMessaging: FirebaseMessaging,
    private val firestore: FirebaseFirestore,
    private val dispatchers: DispatcherProvider,
) : PushRepository {

    override suspend fun syncCurrentToken(uid: String): AppResult<String> =
        withContext(dispatchers.io) {
            try {
                val token = firebaseMessaging.token.await().trim()
                if (token.isEmpty()) {
                    return@withContext AppResult.Error("Push registration token unavailable")
                }
                when (val saved = saveToken(uid, token)) {
                    is AppResult.Success -> AppResult.Success(token)
                    is AppResult.Error -> saved
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                AppResult.Error(throwable.localizedMessage ?: "Unable to sync push token", throwable)
            }
        }

    override suspend fun saveToken(uid: String, token: String): AppResult<Unit> =
        withContext(dispatchers.io) {
            val cleanToken = token.trim()
            if (cleanToken.isEmpty()) {
                return@withContext AppResult.Error("Push token is blank")
            }
            try {
                val docId = sanitizeDocId(cleanToken)
                firestore.collection(COLLECTION_USERS)
                    .document(uid)
                    .collection(SUBCOLLECTION_FCM_TOKENS)
                    .document(docId)
                    .set(
                        mapOf(
                            "token" to cleanToken,
                            "platform" to "android",
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                        SetOptions.merge(),
                    )
                    .await()
                AppResult.Success(Unit)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                AppResult.Error(throwable.localizedMessage ?: "Unable to save push token", throwable)
            }
        }

    override suspend fun removeCurrentToken(uid: String): AppResult<Unit> =
        withContext(dispatchers.io) {
            try {
                val token = firebaseMessaging.token.await().trim()
                if (token.isNotEmpty()) {
                    firestore.collection(COLLECTION_USERS)
                        .document(uid)
                        .collection(SUBCOLLECTION_FCM_TOKENS)
                        .document(sanitizeDocId(token))
                        .delete()
                        .await()
                }
                AppResult.Success(Unit)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                AppResult.Error(throwable.localizedMessage ?: "Unable to remove push token", throwable)
            }
        }

    private fun sanitizeDocId(token: String): String =
        token.replace('/', '_').take(MAX_DOC_ID_LENGTH)

    private companion object {
        const val COLLECTION_USERS = "users"
        const val SUBCOLLECTION_FCM_TOKENS = "fcmTokens"
        const val MAX_DOC_ID_LENGTH = 240
    }
}
