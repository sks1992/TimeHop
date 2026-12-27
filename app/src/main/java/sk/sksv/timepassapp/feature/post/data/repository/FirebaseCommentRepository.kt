package sk.sksv.timepassapp.feature.post.data.repository

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.FieldPath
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
import sk.sksv.timepassapp.core.firebase.dto.CommentDto
import sk.sksv.timepassapp.core.firebase.dto.UserDto
import sk.sksv.timepassapp.core.firebase.dto.toCommentDomain
import sk.sksv.timepassapp.core.firebase.getServerOrCache
import sk.sksv.timepassapp.core.firebase.getServerOrCacheOrNull
import sk.sksv.timepassapp.core.model.Comment
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.post.domain.model.LikeToggleResult
import sk.sksv.timepassapp.feature.post.domain.repository.CommentRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Firestore implementation of [CommentRepository] backed by `posts/{postId}/comments`,
 * nested `likes/{userId}` per comment, and atomic `commentCount` / `likeCount` transactions.
 */
@Singleton
class FirebaseCommentRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val dispatchers: DispatcherProvider,
) : CommentRepository {

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observePostComments(
        postId: String,
        viewerUid: String,
    ): Flow<AppResult<List<Comment>>> {
        val rawCommentsFlow = callbackFlow<AppResult<List<Comment>>> {
            val registration = firestore.collection(COLLECTION_POSTS)
                .document(postId)
                .collection(SUBCOLLECTION_COMMENTS)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(
                            AppResult.Error(
                                error.localizedMessage ?: "Unable to load comments",
                                error,
                            ),
                        )
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        val comments = snapshot.documents
                            .mapNotNull { it.toCommentDomain(postIdOverride = postId) }
                            .sortedWith(
                                compareBy<Comment> { it.createdAtMillis }
                                    .thenBy { it.id },
                            )
                        trySend(AppResult.Success(comments))
                    }
                }
            awaitClose { registration.remove() }
        }

        return rawCommentsFlow.mapLatest { result ->
            when (result) {
                is AppResult.Error -> result
                is AppResult.Success -> {
                    val raw = result.data
                    if (raw.isEmpty()) {
                        AppResult.Success(emptyList())
                    } else {
                        val authorsById = fetchAuthors(raw.map { it.authorId }.distinct())
                        val likedCommentIds = fetchLikedCommentIds(
                            postId = postId,
                            commentIds = raw.map { it.id },
                            viewerUid = viewerUid,
                        )
                        AppResult.Success(
                            raw.map { comment ->
                                val author = authorsById[comment.authorId]
                                comment.copy(
                                    isLikedByViewer = comment.id in likedCommentIds,
                                    authorUsername = author?.username ?: comment.authorUsername,
                                    authorDisplayName = author?.displayName ?: comment.authorDisplayName,
                                    authorPhotoUrl = author?.photoUrl ?: comment.authorPhotoUrl,
                                )
                            },
                        )
                    }
                }
            }
        }
    }

    override suspend fun addComment(
        postId: String,
        authorId: String,
        text: String,
        parentCommentId: String?,
        replyToUsername: String,
    ): AppResult<Comment> = withContext(dispatchers.io) {
        try {
            val postRef = firestore.collection(COLLECTION_POSTS).document(postId)
            val commentRef = postRef.collection(SUBCOLLECTION_COMMENTS).document()
            val authorRef = firestore.collection(COLLECTION_USERS).document(authorId)
            val commentDto = CommentDto(
                id = commentRef.id,
                postId = postId,
                authorId = authorId,
                text = text,
                parentCommentId = parentCommentId?.takeIf { it.isNotBlank() },
                replyToUsername = replyToUsername,
                likeCount = 0,
            )

            val createdComment = firestore.runTransaction { transaction ->
                val postSnap = transaction.get(postRef)
                if (!postSnap.exists()) {
                    throw NoSuchElementException("Post not found")
                }
                val authorSnap = transaction.get(authorRef)
                val author = authorSnap.toObject(UserDto::class.java)?.toDomain()
                val currentCount = (postSnap.getLong(FIELD_COMMENT_COUNT) ?: 0L)
                    .toInt()
                    .coerceAtLeast(0)

                transaction.set(commentRef, commentDto)
                transaction.update(postRef, FIELD_COMMENT_COUNT, currentCount + 1)

                commentDto.toDomain(
                    author = author,
                    createdAtMillisOverride = System.currentTimeMillis(),
                )
            }.await()

            AppResult.Success(createdComment)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapError(throwable, fallback = "Failed to post comment"), throwable)
        }
    }

    override suspend fun toggleCommentLike(
        postId: String,
        commentId: String,
        userId: String,
    ): AppResult<LikeToggleResult> = withContext(dispatchers.io) {
        try {
            val commentRef = firestore.collection(COLLECTION_POSTS)
                .document(postId)
                .collection(SUBCOLLECTION_COMMENTS)
                .document(commentId)
            val likeRef = commentRef.collection(SUBCOLLECTION_LIKES).document(userId)

            val result = firestore.runTransaction { transaction ->
                val commentSnap = transaction.get(commentRef)
                if (!commentSnap.exists()) {
                    throw NoSuchElementException("Comment not found")
                }
                val likeSnap = transaction.get(likeRef)
                val currentCount = (commentSnap.getLong(FIELD_LIKE_COUNT) ?: 0L)
                    .toInt()
                    .coerceAtLeast(0)

                val nextLiked = !likeSnap.exists()
                val nextCount = if (nextLiked) {
                    currentCount + 1
                } else {
                    (currentCount - 1).coerceAtLeast(0)
                }

                if (nextLiked) {
                    transaction.set(likeRef, mapOf("userId" to userId))
                } else {
                    transaction.delete(likeRef)
                }
                transaction.update(commentRef, FIELD_LIKE_COUNT, nextCount)
                LikeToggleResult(isLiked = nextLiked, likeCount = nextCount)
            }.await()

            AppResult.Success(result)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapError(throwable, fallback = "Unable to update comment like"), throwable)
        }
    }

    override suspend fun deleteComment(
        postId: String,
        commentId: String,
        requesterId: String,
    ): AppResult<Unit> = withContext(dispatchers.io) {
        try {
            val postRef = firestore.collection(COLLECTION_POSTS).document(postId)
            val commentsCollection = postRef.collection(SUBCOLLECTION_COMMENTS)
            val commentRef = commentsCollection.document(commentId)
            val childReplies = commentsCollection
                .whereEqualTo(FIELD_PARENT_COMMENT_ID, commentId)
                .getServerOrCache()
                .documents
                .map { it.reference }

            firestore.runTransaction { transaction ->
                val postSnap = transaction.get(postRef)
                if (!postSnap.exists()) {
                    throw NoSuchElementException("Post not found")
                }
                val commentSnap = transaction.get(commentRef)
                if (!commentSnap.exists()) {
                    throw NoSuchElementException("Comment not found")
                }

                val commentAuthorId = commentSnap.getString(FIELD_AUTHOR_ID).orEmpty()
                val postAuthorId = postSnap.getString(FIELD_AUTHOR_ID).orEmpty()
                if (commentAuthorId != requesterId && postAuthorId != requesterId) {
                    throw SecurityException("You can only delete your own comments")
                }

                val currentCount = (postSnap.getLong(FIELD_COMMENT_COUNT) ?: 0L).toInt()
                val removedCount = 1 + childReplies.size
                val nextCount = (currentCount - removedCount).coerceAtLeast(0)

                transaction.delete(commentRef)
                childReplies.forEach { replyRef -> transaction.delete(replyRef) }
                transaction.update(postRef, FIELD_COMMENT_COUNT, nextCount)
            }.await()

            AppResult.Success(Unit)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapError(throwable, fallback = "Failed to delete comment"), throwable)
        }
    }

    private suspend fun fetchLikedCommentIds(
        postId: String,
        commentIds: List<String>,
        viewerUid: String,
    ): Set<String> {
        if (viewerUid.isBlank() || commentIds.isEmpty()) return emptySet()
        return try {
            coroutineScope {
                commentIds.distinct().map { cid ->
                    async {
                        val snap = firestore.collection(COLLECTION_POSTS)
                            .document(postId)
                            .collection(SUBCOLLECTION_COMMENTS)
                            .document(cid)
                            .collection(SUBCOLLECTION_LIKES)
                            .document(viewerUid)
                            .getServerOrCacheOrNull()
                        if (snap?.exists() == true) cid else null
                    }
                }.awaitAll().filterNotNull().toSet()
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Throwable) {
            emptySet()
        }
    }

    private suspend fun fetchAuthors(authorIds: List<String>): Map<String, User> {
        val cleanIds = authorIds.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) return emptyMap()
        val authorsById = mutableMapOf<String, User>()
        for (chunk in cleanIds.chunked(WHERE_IN_LIMIT)) {
            try {
                val userDocs = firestore.collection(COLLECTION_USERS)
                    .whereIn(FieldPath.documentId(), chunk)
                    .getServerOrCache()
                userDocs.documents
                    .mapNotNull { it.toObject(UserDto::class.java)?.toDomain() }
                    .forEach { user -> authorsById[user.uid] = user }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                // Fall back gracefully to base comment fields if author lookup fails.
            }
        }
        return authorsById
    }

    private fun mapError(throwable: Throwable, fallback: String): String = when (throwable) {
        is FirebaseNetworkException -> "Network error. Check your internet connection."
        is NoSuchElementException, is SecurityException -> throwable.message ?: fallback
        else -> throwable.localizedMessage ?: fallback
    }

    private companion object {
        const val COLLECTION_POSTS = "posts"
        const val COLLECTION_USERS = "users"
        const val SUBCOLLECTION_COMMENTS = "comments"
        const val SUBCOLLECTION_LIKES = "likes"
        const val FIELD_AUTHOR_ID = "authorId"
        const val FIELD_PARENT_COMMENT_ID = "parentCommentId"
        const val FIELD_COMMENT_COUNT = "commentCount"
        const val FIELD_LIKE_COUNT = "likeCount"
        const val WHERE_IN_LIMIT = 10
    }
}
