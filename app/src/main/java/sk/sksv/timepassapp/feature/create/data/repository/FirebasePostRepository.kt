package sk.sksv.timepassapp.feature.create.data.repository

import android.net.Uri
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.common.DispatcherProvider
import sk.sksv.timepassapp.core.firebase.ImageCompressor
import sk.sksv.timepassapp.core.firebase.dto.PostDto
import sk.sksv.timepassapp.core.firebase.dto.UserDto
import sk.sksv.timepassapp.core.firebase.dto.toPostDomain
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.feature.create.domain.model.UploadedMedia
import sk.sksv.timepassapp.feature.create.domain.repository.MediaStorageRepository
import sk.sksv.timepassapp.feature.create.domain.repository.PostRepository
import sk.sksv.timepassapp.feature.create.domain.validation.PostValidator
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Firestore implementation of [PostRepository] backed by [MediaStorageRepository] (Cloudinary).
 */
@Singleton
class FirebasePostRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val imageCompressor: ImageCompressor,
    private val mediaStorageRepository: MediaStorageRepository,
    private val dispatchers: DispatcherProvider,
) : PostRepository {

    override suspend fun createPost(
        authorId: String,
        localPhotoUri: String,
        caption: String,
    ): AppResult<Post> = withContext(dispatchers.io) {
        try {
            val photoDataUri = imageCompressor.compressToDataUri(
                uri = Uri.parse(localPhotoUri),
                maxDimensionPx = POST_MAX_DIMENSION_PX,
                quality = POST_JPEG_QUALITY,
                maxBytes = POST_MAX_BYTES,
            )

            savePostDto(
                authorId = authorId,
                caption = caption,
                photoUrl = photoDataUri,
                mediaType = MediaType.IMAGE,
                videoUrl = "",
                thumbnailUrl = "",
                durationMs = 0L,
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapError(throwable, fallback = "Failed to share post"), throwable)
        }
    }

    override suspend fun createMediaPost(
        authorId: String,
        uploadedMedia: UploadedMedia,
        caption: String,
    ): AppResult<Post> = withContext(dispatchers.io) {
        try {
            val displayPhotoUrl = uploadedMedia.thumbnailUrl.ifBlank { uploadedMedia.secureUrl }
            val videoUrl = if (uploadedMedia.mediaType == MediaType.VIDEO) uploadedMedia.secureUrl else ""
            val thumbnailUrl = if (uploadedMedia.mediaType == MediaType.VIDEO) {
                uploadedMedia.thumbnailUrl
            } else {
                ""
            }
            savePostDto(
                authorId = authorId,
                caption = caption,
                photoUrl = displayPhotoUrl,
                photoUrls = if (uploadedMedia.mediaType == MediaType.IMAGE) listOf(displayPhotoUrl) else emptyList(),
                mediaType = uploadedMedia.mediaType,
                videoUrl = videoUrl,
                thumbnailUrl = thumbnailUrl,
                durationMs = uploadedMedia.durationMs,
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapError(throwable, fallback = "Failed to share post"), throwable)
        }
    }

    override suspend fun createCarouselPost(
        authorId: String,
        uploadedMedia: List<UploadedMedia>,
        caption: String,
    ): AppResult<Post> = withContext(dispatchers.io) {
        try {
            val urls = uploadedMedia.map { it.secureUrl }.filter { it.isNotBlank() }
            val primaryUrl = urls.firstOrNull().orEmpty()
            savePostDto(
                authorId = authorId,
                caption = caption,
                photoUrl = primaryUrl,
                photoUrls = urls,
                mediaType = MediaType.IMAGE,
                videoUrl = "",
                thumbnailUrl = "",
                durationMs = 0L,
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapError(throwable, fallback = "Failed to share post"), throwable)
        }
    }

    private suspend fun savePostDto(
        authorId: String,
        caption: String,
        photoUrl: String,
        photoUrls: List<String> = emptyList(),
        mediaType: MediaType,
        videoUrl: String,
        thumbnailUrl: String,
        durationMs: Long,
    ): AppResult<Post> {
        val postRef = firestore.collection(COLLECTION_POSTS).document()
        val authorRef = firestore.collection(COLLECTION_USERS).document(authorId)
        val hashtags = PostValidator.extractHashtags(caption)
        val postDto = PostDto(
            id = postRef.id,
            authorId = authorId,
            caption = caption,
            photoUrl = photoUrl,
            photoUrls = photoUrls,
            mediaType = mediaType.name,
            videoUrl = videoUrl,
            thumbnailUrl = thumbnailUrl,
            durationMs = durationMs,
            hashtags = hashtags,
        )

        val createdPost = firestore.runTransaction { transaction ->
            val authorSnap = transaction.get(authorRef)
            if (!authorSnap.exists()) {
                throw IllegalStateException("User profile not found")
            }
            val author = authorSnap.toObject(UserDto::class.java)?.toDomain()
            val currentPostsCount = (authorSnap.getLong(FIELD_POSTS_COUNT) ?: 0L).toInt()

            transaction.set(postRef, postDto)
            transaction.update(authorRef, FIELD_POSTS_COUNT, currentPostsCount + 1)

            postDto.toDomain(author, createdAtMillisOverride = System.currentTimeMillis())
        }.await()

        return AppResult.Success(createdPost)
    }

    override fun observeUserPosts(authorId: String): Flow<AppResult<List<Post>>> = callbackFlow {
        val registration = firestore.collection(COLLECTION_POSTS)
            .whereEqualTo(FIELD_AUTHOR_ID, authorId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(
                        AppResult.Error(
                            error.localizedMessage ?: "Unable to load posts",
                            error,
                        ),
                    )
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val posts = snapshot.documents
                        .mapNotNull { doc -> doc.toPostDomain() }
                        .sortedWith(
                            compareByDescending<Post> { it.createdAtMillis }
                                .thenByDescending { it.id },
                        )
                    trySend(AppResult.Success(posts))
                }
            }
        awaitClose { registration.remove() }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observePostById(postId: String): Flow<AppResult<Post>> {
        val snapshotFlow = callbackFlow<AppResult<DocumentSnapshot>> {
            val registration = firestore.collection(COLLECTION_POSTS)
                .document(postId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(
                            AppResult.Error(
                                error.localizedMessage ?: "Unable to load post",
                                error,
                            ),
                        )
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        if (snapshot.exists()) {
                            trySend(AppResult.Success(snapshot))
                        } else if (!snapshot.metadata.isFromCache) {
                            trySend(AppResult.Error("Post not found"))
                        }
                    }
                }
            awaitClose { registration.remove() }
        }

        return snapshotFlow.mapLatest { docResult ->
            when (docResult) {
                is AppResult.Error -> docResult
                is AppResult.Success -> {
                    val doc = docResult.data
                    val basePost = doc.toPostDomain()
                        ?: return@mapLatest AppResult.Error("Invalid post data")
                    val author = try {
                        firestore.collection(COLLECTION_USERS)
                            .document(basePost.authorId)
                            .get()
                            .await()
                            .toObject(UserDto::class.java)
                            ?.toDomain()
                    } catch (_: Throwable) {
                        null
                    }
                    AppResult.Success(
                        if (author != null) {
                            basePost.copy(
                                authorUsername = author.username,
                                authorDisplayName = author.displayName,
                                authorPhotoUrl = author.photoUrl,
                            )
                        } else {
                            basePost
                        },
                    )
                }
            }
        }
    }

    override suspend fun updatePostCaption(
        postId: String,
        requesterId: String,
        caption: String,
    ): AppResult<Unit> = withContext(dispatchers.io) {
        try {
            val postRef = firestore.collection(COLLECTION_POSTS).document(postId)
            firestore.runTransaction { transaction ->
                val postSnap = transaction.get(postRef)
                if (!postSnap.exists()) {
                    throw NoSuchElementException("Post not found")
                }
                val dto = postSnap.toObject(PostDto::class.java)
                    ?: throw IllegalStateException("Invalid post data")
                if (dto.authorId != requesterId) {
                    throw SecurityException("You can only edit your own posts")
                }
                val extractedHashtags = PostValidator.extractHashtags(caption)
                transaction.update(
                    postRef,
                    mapOf(
                        FIELD_CAPTION to caption,
                        FIELD_HASHTAGS to extractedHashtags,
                    ),
                )
            }.await()

            AppResult.Success(Unit)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapError(throwable, fallback = "Failed to update caption"), throwable)
        }
    }

    override suspend fun deletePost(postId: String, requesterId: String): AppResult<Unit> =
        withContext(dispatchers.io) {
            try {
                val postRef = firestore.collection(COLLECTION_POSTS).document(postId)
                val authorRef = firestore.collection(COLLECTION_USERS).document(requesterId)

                val deletedPost = firestore.runTransaction { transaction ->
                    val postSnap = transaction.get(postRef)
                    if (!postSnap.exists()) {
                        throw NoSuchElementException("Post not found")
                    }
                    val dto = postSnap.toObject(PostDto::class.java)
                        ?: throw IllegalStateException("Invalid post data")
                    if (dto.authorId != requesterId) {
                        throw SecurityException("You can only delete your own posts")
                    }
                    val authorSnap = transaction.get(authorRef)

                    transaction.delete(postRef)
                    if (authorSnap.exists()) {
                        val currentCount = (authorSnap.getLong(FIELD_POSTS_COUNT) ?: 0L).toInt()
                        transaction.update(
                            authorRef,
                            FIELD_POSTS_COUNT,
                            (currentCount - 1).coerceAtLeast(0),
                        )
                    }
                    dto.toDomain()
                }.await()

                try {
                    mediaStorageRepository.deleteRemoteMedia(deletedPost)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Throwable) {
                }

                AppResult.Success(Unit)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                AppResult.Error(mapError(throwable, fallback = "Failed to delete post"), throwable)
            }
        }

    private fun mapError(throwable: Throwable, fallback: String): String = when (throwable) {
        is FirebaseNetworkException -> "Network error. Check your internet connection."
        is NoSuchElementException, is SecurityException -> throwable.message ?: fallback
        else -> throwable.localizedMessage ?: fallback
    }

    private companion object {
        const val COLLECTION_POSTS = "posts"
        const val COLLECTION_USERS = "users"
        const val FIELD_AUTHOR_ID = "authorId"
        const val FIELD_CAPTION = "caption"
        const val FIELD_HASHTAGS = "hashtags"
        const val FIELD_POSTS_COUNT = "postsCount"
        const val POST_MAX_DIMENSION_PX = 800
        const val POST_JPEG_QUALITY = 80
        const val POST_MAX_BYTES = 400_000
    }
}
