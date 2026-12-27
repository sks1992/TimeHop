package sk.sksv.timepassapp.feature.post.data.repository

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.common.DispatcherProvider
import sk.sksv.timepassapp.core.firebase.dto.UserDto
import sk.sksv.timepassapp.core.firebase.dto.toPostDomain
import sk.sksv.timepassapp.core.firebase.getServerOrCacheOrNull
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.post.domain.repository.BookmarkRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Firestore implementation of [BookmarkRepository] storing private user bookmarks
 * under `users/{userId}/savedPosts/{postId}`.
 */
@Singleton
class FirebaseBookmarkRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val dispatchers: DispatcherProvider,
) : BookmarkRepository {

    override fun observePostSavedStatus(postId: String, userId: String): Flow<AppResult<Boolean>> =
        callbackFlow {
            val registration = firestore.collection(COLLECTION_USERS)
                .document(userId)
                .collection(SUBCOLLECTION_SAVED_POSTS)
                .document(postId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(
                            AppResult.Error(
                                error.localizedMessage ?: "Unable to check bookmark status",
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

    override suspend fun getSavedPostIds(
        userId: String,
        postIds: List<String>,
    ): AppResult<Set<String>> = withContext(dispatchers.io) {
        try {
            val distinctIds = postIds.filter { it.isNotBlank() }.distinct()
            if (distinctIds.isEmpty()) {
                return@withContext AppResult.Success(emptySet())
            }
            val savedIds = coroutineScope {
                distinctIds.map { postId ->
                    async {
                        val snap = firestore.collection(COLLECTION_USERS)
                            .document(userId)
                            .collection(SUBCOLLECTION_SAVED_POSTS)
                            .document(postId)
                            .getServerOrCacheOrNull()
                        if (snap?.exists() == true) postId else null
                    }
                }.awaitAll().filterNotNull().toSet()
            }
            AppResult.Success(savedIds)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapError(throwable, fallback = "Unable to load saved posts"), throwable)
        }
    }

    override suspend fun setSaved(
        postId: String,
        userId: String,
        saved: Boolean,
    ): AppResult<Boolean> = withContext(dispatchers.io) {
        try {
            val savedRef = firestore.collection(COLLECTION_USERS)
                .document(userId)
                .collection(SUBCOLLECTION_SAVED_POSTS)
                .document(postId)

            if (saved) {
                val postSnap = firestore.collection(COLLECTION_POSTS)
                    .document(postId)
                    .get()
                    .await()
                if (!postSnap.exists()) {
                    throw NoSuchElementException("Post not found")
                }
                savedRef.set(
                    mapOf(
                        FIELD_POST_ID to postId,
                        FIELD_SAVED_AT to FieldValue.serverTimestamp(),
                    ),
                ).await()
                AppResult.Success(true)
            } else {
                savedRef.delete().await()
                AppResult.Success(false)
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapError(throwable, fallback = "Failed to update bookmark"), throwable)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeSavedPosts(userId: String): Flow<AppResult<List<Post>>> {
        val bookmarkEntriesFlow = callbackFlow<AppResult<List<SavedEntry>>> {
            val registration = firestore.collection(COLLECTION_USERS)
                .document(userId)
                .collection(SUBCOLLECTION_SAVED_POSTS)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(
                            AppResult.Error(
                                error.localizedMessage ?: "Unable to load saved posts",
                                error,
                            ),
                        )
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        val entries = snapshot.documents
                            .map { doc ->
                                val savedPostId = doc.getString(FIELD_POST_ID)?.takeIf { it.isNotBlank() }
                                    ?: doc.id
                                val savedAtMillis = doc.getTimestamp(
                                    FIELD_SAVED_AT,
                                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                                )?.toDate()?.time ?: 0L
                                SavedEntry(postId = savedPostId, savedAtMillis = savedAtMillis)
                            }
                            .sortedWith(
                                compareByDescending<SavedEntry> { it.savedAtMillis }
                                    .thenByDescending { it.postId },
                            )
                        trySend(AppResult.Success(entries))
                    }
                }
            awaitClose { registration.remove() }
        }

        return bookmarkEntriesFlow.mapLatest { entriesResult ->
            when (entriesResult) {
                is AppResult.Error -> entriesResult
                is AppResult.Success -> {
                    val entries = entriesResult.data
                    if (entries.isEmpty()) {
                        AppResult.Success(emptyList())
                    } else {
                        try {
                            val postsById = fetchPostsByIds(entries.map { it.postId })
                            val authorsById = fetchAuthors(postsById.values.map { it.authorId }.distinct())
                            val ordered = entries.mapNotNull { entry ->
                                val basePost = postsById[entry.postId] ?: return@mapNotNull null
                                val author = authorsById[basePost.authorId]
                                if (author != null) {
                                    basePost.copy(
                                        authorUsername = author.username,
                                        authorDisplayName = author.displayName,
                                        authorPhotoUrl = author.photoUrl,
                                    )
                                } else {
                                    basePost
                                }
                            }
                            AppResult.Success(ordered)
                        } catch (cancellation: CancellationException) {
                            throw cancellation
                        } catch (throwable: Throwable) {
                            AppResult.Error(
                                mapError(throwable, fallback = "Unable to load saved posts"),
                                throwable,
                            )
                        }
                    }
                }
            }
        }
    }

    private suspend fun fetchPostsByIds(postIds: List<String>): Map<String, Post> {
        val cleanIds = postIds.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) return emptyMap()
        val result = mutableMapOf<String, Post>()
        for (chunk in cleanIds.chunked(WHERE_IN_LIMIT)) {
            val docs = firestore.collection(COLLECTION_POSTS)
                .whereIn(FieldPath.documentId(), chunk)
                .get()
                .await()
            docs.documents
                .mapNotNull { it.toPostDomain() }
                .forEach { post -> result[post.id] = post }
        }
        return result
    }

    private suspend fun fetchAuthors(authorIds: List<String>): Map<String, User> {
        val cleanIds = authorIds.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) return emptyMap()
        val authorsById = mutableMapOf<String, User>()
        for (chunk in cleanIds.chunked(WHERE_IN_LIMIT)) {
            try {
                val userDocs = firestore.collection(COLLECTION_USERS)
                    .whereIn(FieldPath.documentId(), chunk)
                    .get()
                    .await()
                userDocs.documents
                    .mapNotNull { it.toObject(UserDto::class.java)?.toDomain() }
                    .forEach { user -> authorsById[user.uid] = user }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                // Keep base post fields when author lookup temporarily fails.
            }
        }
        return authorsById
    }

    private fun mapError(throwable: Throwable, fallback: String): String = when (throwable) {
        is FirebaseNetworkException -> "Network error. Check your internet connection."
        is NoSuchElementException -> throwable.message ?: fallback
        else -> throwable.localizedMessage ?: fallback
    }

    private data class SavedEntry(
        val postId: String,
        val savedAtMillis: Long,
    )

    private companion object {
        const val COLLECTION_POSTS = "posts"
        const val COLLECTION_USERS = "users"
        const val SUBCOLLECTION_SAVED_POSTS = "savedPosts"
        const val FIELD_POST_ID = "postId"
        const val FIELD_SAVED_AT = "savedAt"
        const val WHERE_IN_LIMIT = 10
    }
}
