package sk.sksv.timepassapp.feature.post.data.repository

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.common.DispatcherProvider
import sk.sksv.timepassapp.core.firebase.getServerOrCacheOrNull
import sk.sksv.timepassapp.feature.post.domain.model.LikeToggleResult
import sk.sksv.timepassapp.feature.post.domain.repository.LikeRepository
import javax.inject.Inject
import javax.inject.Singleton

/** Firestore implementation of [LikeRepository] backed by `posts/{postId}/likes/{userId}` and atomic `likeCount` transactions. */
@Singleton
class FirebaseLikeRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val dispatchers: DispatcherProvider,
) : LikeRepository {

    override fun observePostLikeStatus(postId: String, userId: String): Flow<AppResult<Boolean>> =
        callbackFlow {
            val registration = firestore.collection(COLLECTION_POSTS)
                .document(postId)
                .collection(SUBCOLLECTION_LIKES)
                .document(userId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(
                            AppResult.Error(
                                error.localizedMessage ?: "Unable to check like status",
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

    override suspend fun getLikedPostIds(
        userId: String,
        postIds: List<String>,
    ): AppResult<Set<String>> = withContext(dispatchers.io) {
        try {
            val distinctIds = postIds.filter { it.isNotBlank() }.distinct()
            if (distinctIds.isEmpty()) {
                return@withContext AppResult.Success(emptySet())
            }
            val likedIds = coroutineScope {
                distinctIds.map { postId ->
                    async {
                        val snap = firestore.collection(COLLECTION_POSTS)
                            .document(postId)
                            .collection(SUBCOLLECTION_LIKES)
                            .document(userId)
                            .getServerOrCacheOrNull()
                        if (snap?.exists() == true) postId else null
                    }
                }.awaitAll().filterNotNull().toSet()
            }
            AppResult.Success(likedIds)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapError(throwable, fallback = "Unable to load likes"), throwable)
        }
    }

    override suspend fun toggleLike(postId: String, userId: String): AppResult<LikeToggleResult> =
        applyLikeTransaction(postId = postId, userId = userId, desiredLiked = null)

    override suspend fun setLike(
        postId: String,
        userId: String,
        liked: Boolean,
    ): AppResult<LikeToggleResult> =
        applyLikeTransaction(postId = postId, userId = userId, desiredLiked = liked)

    private suspend fun applyLikeTransaction(
        postId: String,
        userId: String,
        desiredLiked: Boolean?,
    ): AppResult<LikeToggleResult> = withContext(dispatchers.io) {
        try {
            val postRef = firestore.collection(COLLECTION_POSTS).document(postId)
            val likeRef = postRef.collection(SUBCOLLECTION_LIKES).document(userId)

            val result = firestore.runTransaction { transaction ->
                val postSnap = transaction.get(postRef)
                if (!postSnap.exists()) {
                    throw NoSuchElementException("Post not found")
                }
                val likeSnap = transaction.get(likeRef)
                val currentlyLiked = likeSnap.exists()
                val targetLiked = desiredLiked ?: !currentlyLiked
                val currentCount = (postSnap.getLong(FIELD_LIKE_COUNT) ?: 0L).toInt().coerceAtLeast(0)

                if (targetLiked == currentlyLiked) {
                    LikeToggleResult(isLiked = currentlyLiked, likeCount = currentCount)
                } else if (!targetLiked) {
                    val updatedCount = (currentCount - 1).coerceAtLeast(0)
                    transaction.delete(likeRef)
                    transaction.update(postRef, FIELD_LIKE_COUNT, updatedCount)
                    LikeToggleResult(isLiked = false, likeCount = updatedCount)
                } else {
                    val updatedCount = currentCount + 1
                    transaction.set(
                        likeRef,
                        mapOf(
                            FIELD_USER_ID to userId,
                            FIELD_CREATED_AT to FieldValue.serverTimestamp(),
                        ),
                    )
                    transaction.update(postRef, FIELD_LIKE_COUNT, updatedCount)
                    LikeToggleResult(isLiked = true, likeCount = updatedCount)
                }
            }.await()

            AppResult.Success(result)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapError(throwable, fallback = "Failed to update like"), throwable)
        }
    }

    private fun mapError(throwable: Throwable, fallback: String): String = when (throwable) {
        is FirebaseNetworkException -> "Network error. Check your internet connection."
        is NoSuchElementException -> throwable.message ?: fallback
        else -> throwable.localizedMessage ?: fallback
    }

    private companion object {
        const val COLLECTION_POSTS = "posts"
        const val SUBCOLLECTION_LIKES = "likes"
        const val FIELD_LIKE_COUNT = "likeCount"
        const val FIELD_USER_ID = "userId"
        const val FIELD_CREATED_AT = "createdAt"
    }
}
