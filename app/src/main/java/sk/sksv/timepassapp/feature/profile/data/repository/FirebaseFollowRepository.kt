package sk.sksv.timepassapp.feature.profile.data.repository

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.common.DispatcherProvider
import sk.sksv.timepassapp.core.firebase.dto.FollowDto
import sk.sksv.timepassapp.core.firebase.dto.UserDto
import sk.sksv.timepassapp.core.firebase.getServerOrCache
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.profile.domain.repository.FollowRepository
import javax.inject.Inject
import javax.inject.Singleton

/** Firestore implementation of [FollowRepository] using atomic transactions on `follows`. */
@Singleton
class FirebaseFollowRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val dispatchers: DispatcherProvider,
) : FollowRepository {

    override fun observeIsFollowing(followerUid: String, targetUid: String): Flow<AppResult<Boolean>> =
        callbackFlow {
            val registration = firestore.collection(COLLECTION_FOLLOWS)
                .document(followDocumentId(followerUid, targetUid))
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(
                            AppResult.Error(
                                error.localizedMessage ?: "Unable to check follow status",
                                error,
                            ),
                        )
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        trySend(AppResult.Success(snapshot.exists()))
                    }
                }
            awaitClose { registration.remove() }
        }

    override suspend fun toggleFollow(followerUid: String, targetUid: String): AppResult<Boolean> =
        withContext(dispatchers.io) {
            try {
                val followRef = firestore.collection(COLLECTION_FOLLOWS)
                    .document(followDocumentId(followerUid, targetUid))
                val followerUserRef = firestore.collection(COLLECTION_USERS).document(followerUid)
                val targetUserRef = firestore.collection(COLLECTION_USERS).document(targetUid)

                val nowFollowing = firestore.runTransaction { transaction ->
                    val followSnap = transaction.get(followRef)
                    val followerSnap = transaction.get(followerUserRef)
                    val targetSnap = transaction.get(targetUserRef)

                    if (!targetSnap.exists()) {
                        throw IllegalStateException("User not found")
                    }

                    val currentFollowingCount = (followerSnap.getLong(FIELD_FOLLOWING_COUNT) ?: 0L).toInt()
                    val currentFollowersCount = (targetSnap.getLong(FIELD_FOLLOWERS_COUNT) ?: 0L).toInt()

                    if (followSnap.exists()) {
                        transaction.delete(followRef)
                        if (followerSnap.exists()) {
                            transaction.update(
                                followerUserRef,
                                FIELD_FOLLOWING_COUNT,
                                (currentFollowingCount - 1).coerceAtLeast(0),
                            )
                        }
                        transaction.update(
                            targetUserRef,
                            FIELD_FOLLOWERS_COUNT,
                            (currentFollowersCount - 1).coerceAtLeast(0),
                        )
                        false
                    } else {
                        transaction.set(
                            followRef,
                            mapOf(
                                FIELD_FOLLOWER_ID to followerUid,
                                FIELD_FOLLOWING_ID to targetUid,
                                "createdAt" to FieldValue.serverTimestamp(),
                            ),
                        )
                        if (followerSnap.exists()) {
                            transaction.update(
                                followerUserRef,
                                FIELD_FOLLOWING_COUNT,
                                currentFollowingCount + 1,
                            )
                        }
                        transaction.update(
                            targetUserRef,
                            FIELD_FOLLOWERS_COUNT,
                            currentFollowersCount + 1,
                        )
                        true
                    }
                }.await()

                AppResult.Success(nowFollowing)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                AppResult.Error(mapError(throwable), throwable)
            }
        }

    override suspend fun getFollowers(uid: String): AppResult<List<User>> =
        fetchFollowUsers(
            filterField = FIELD_FOLLOWING_ID,
            uid = uid,
            userIdExtractor = { it.followerId },
        )

    override suspend fun getFollowing(uid: String): AppResult<List<User>> =
        fetchFollowUsers(
            filterField = FIELD_FOLLOWER_ID,
            uid = uid,
            userIdExtractor = { it.followingId },
        )

    private suspend fun fetchFollowUsers(
        filterField: String,
        uid: String,
        userIdExtractor: (FollowDto) -> String,
    ): AppResult<List<User>> = withContext(dispatchers.io) {
        try {
            val followSnapshots = firestore.collection(COLLECTION_FOLLOWS)
                .whereEqualTo(filterField, uid)
                .getServerOrCache()

            val targetIds = followSnapshots.documents
                .mapNotNull { it.toObject(FollowDto::class.java)?.let(userIdExtractor) }
                .filter { it.isNotBlank() }
                .distinct()

            if (targetIds.isEmpty()) {
                return@withContext AppResult.Success(emptyList())
            }

            val users = mutableListOf<User>()
            for (chunk in targetIds.chunked(WHERE_IN_LIMIT)) {
                val userDocs = firestore.collection(COLLECTION_USERS)
                    .whereIn(FieldPath.documentId(), chunk)
                    .getServerOrCache()
                users += userDocs.documents.mapNotNull { it.toObject(UserDto::class.java)?.toDomain() }
            }

            AppResult.Success(users.sortedBy { it.username })
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapError(throwable), throwable)
        }
    }

    private fun followDocumentId(followerUid: String, targetUid: String): String =
        "${followerUid}_$targetUid"

    private fun mapError(throwable: Throwable): String = when (throwable) {
        is FirebaseNetworkException -> "Network error. Check your internet connection."
        else -> throwable.localizedMessage ?: "Unable to update follow status"
    }

    private companion object {
        const val COLLECTION_FOLLOWS = "follows"
        const val COLLECTION_USERS = "users"
        const val FIELD_FOLLOWER_ID = "followerId"
        const val FIELD_FOLLOWING_ID = "followingId"
        const val FIELD_FOLLOWERS_COUNT = "followersCount"
        const val FIELD_FOLLOWING_COUNT = "followingCount"
        const val WHERE_IN_LIMIT = 30
    }
}
