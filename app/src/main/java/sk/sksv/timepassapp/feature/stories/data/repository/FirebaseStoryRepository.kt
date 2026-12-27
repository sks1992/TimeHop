package sk.sksv.timepassapp.feature.stories.data.repository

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
import sk.sksv.timepassapp.core.firebase.dto.FollowDto
import sk.sksv.timepassapp.core.firebase.dto.StoryDto
import sk.sksv.timepassapp.core.firebase.dto.UserDto
import sk.sksv.timepassapp.core.firebase.dto.toStoryDomain
import sk.sksv.timepassapp.core.firebase.getServerOrCache
import sk.sksv.timepassapp.core.firebase.getServerOrCacheOrNull
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.core.model.Story
import sk.sksv.timepassapp.core.model.StoryGroup
import sk.sksv.timepassapp.core.model.StoryViewer
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.create.domain.model.UploadedMedia
import sk.sksv.timepassapp.feature.stories.domain.repository.StoryRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Firestore implementation of [StoryRepository] storing 24-hour story metadata under `stories/{storyId}`
 * and viewer records under `stories/{storyId}/views/{viewerUid}`.
 */
@Singleton
class FirebaseStoryRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val dispatchers: DispatcherProvider,
) : StoryRepository {

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeActiveStories(
        viewerUid: String,
        nowMillis: Long,
    ): Flow<AppResult<List<StoryGroup>>> {
        val rawStoriesFlow = callbackFlow<AppResult<List<Story>>> {
            val registration = firestore.collection(COLLECTION_STORIES)
                .whereGreaterThan(FIELD_EXPIRES_AT_MILLIS, nowMillis)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(
                            AppResult.Error(
                                error.localizedMessage ?: "Unable to load stories",
                                error,
                            ),
                        )
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        val stories = snapshot.documents
                            .mapNotNull { it.toStoryDomain() }
                        trySend(AppResult.Success(stories))
                    }
                }
            awaitClose { registration.remove() }
        }

        return rawStoriesFlow.mapLatest { storiesResult ->
            when (storiesResult) {
                is AppResult.Error -> storiesResult
                is AppResult.Success -> {
                    val allowedAuthors = fetchFollowedIds(viewerUid) + viewerUid
                    val relevant = storiesResult.data.filter { story ->
                        story.authorId in allowedAuthors && story.expiresAtMillis > nowMillis
                    }
                    if (relevant.isEmpty()) {
                        AppResult.Success(emptyList())
                    } else {
                        val authorsById = fetchUsersByIds(relevant.map { it.authorId }.distinct())
                        val viewedIds = fetchViewedStoryIds(
                            storyIds = relevant.filter { it.authorId != viewerUid }.map { it.id },
                            viewerUid = viewerUid,
                        )
                        val hydrated = relevant.map { story ->
                            val author = authorsById[story.authorId]
                            story.copy(
                                isViewedByViewer = story.authorId == viewerUid || story.id in viewedIds,
                                authorUsername = author?.username ?: story.authorUsername,
                                authorDisplayName = author?.displayName ?: story.authorDisplayName,
                                authorPhotoUrl = author?.photoUrl ?: story.authorPhotoUrl,
                            )
                        }
                        val grouped = hydrated.groupBy { it.authorId }.map { (authorId, list) ->
                            val first = list.first()
                            StoryGroup(
                                authorId = authorId,
                                authorUsername = first.authorUsername,
                                authorDisplayName = first.authorDisplayName,
                                authorPhotoUrl = first.authorPhotoUrl,
                                stories = list,
                                isOwnStory = authorId == viewerUid,
                                hasUnviewed = authorId != viewerUid && list.any { !it.isViewedByViewer },
                            )
                        }
                        AppResult.Success(grouped)
                    }
                }
            }
        }
    }

    override suspend fun publishStory(
        authorId: String,
        uploadedMedia: UploadedMedia,
        nowMillis: Long,
        expiresAtMillis: Long,
    ): AppResult<Story> = withContext(dispatchers.io) {
        try {
            val storyRef = firestore.collection(COLLECTION_STORIES).document()
            val thumbnail = uploadedMedia.thumbnailUrl.ifBlank {
                if (uploadedMedia.mediaType == MediaType.IMAGE) uploadedMedia.secureUrl else ""
            }
            val dto = StoryDto(
                id = storyRef.id,
                authorId = authorId,
                mediaType = uploadedMedia.mediaType.name,
                mediaUrl = uploadedMedia.secureUrl,
                thumbnailUrl = thumbnail,
                durationMs = uploadedMedia.durationMs,
                expiresAtMillis = expiresAtMillis,
            )
            storyRef.set(dto).await()
            val author = fetchUsersByIds(listOf(authorId))[authorId]
            AppResult.Success(
                dto.toDomain(
                    author = author,
                    isViewedByViewer = true,
                    createdAtMillisOverride = nowMillis,
                ),
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapError(throwable, fallback = "Failed to share story"), throwable)
        }
    }

    override suspend fun markStoryViewed(storyId: String, viewerUid: String): AppResult<Unit> =
        withContext(dispatchers.io) {
            try {
                firestore.collection(COLLECTION_STORIES)
                    .document(storyId)
                    .collection(SUBCOLLECTION_VIEWS)
                    .document(viewerUid)
                    .set(
                        mapOf(
                            FIELD_VIEWER_ID to viewerUid,
                            FIELD_VIEWED_AT to FieldValue.serverTimestamp(),
                        ),
                    )
                    .await()
                AppResult.Success(Unit)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                AppResult.Error(mapError(throwable, fallback = "Unable to record story view"), throwable)
            }
        }

    override suspend fun getStoryViewers(
        storyId: String,
        requesterId: String,
    ): AppResult<List<StoryViewer>> = withContext(dispatchers.io) {
        try {
            val storyRef = firestore.collection(COLLECTION_STORIES).document(storyId)
            val storySnap = storyRef.getServerOrCacheOrNull()
                ?: throw NoSuchElementException("Story not found")
            if (!storySnap.exists()) {
                throw NoSuchElementException("Story not found")
            }
            val authorId = storySnap.getString(FIELD_AUTHOR_ID).orEmpty()
            if (authorId != requesterId) {
                throw SecurityException("Only the story creator can view the seen-by list")
            }

            val viewsSnap = storyRef.collection(SUBCOLLECTION_VIEWS)
                .getServerOrCache()
            val rawViews = viewsSnap.documents.mapNotNull { doc ->
                val uid = doc.getString(FIELD_VIEWER_ID)?.takeIf { it.isNotBlank() } ?: doc.id
                if (uid.isBlank() || uid == requesterId) return@mapNotNull null
                val viewedAtMillis = doc.getTimestamp(
                    FIELD_VIEWED_AT,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )?.toDate()?.time ?: 0L
                uid to viewedAtMillis
            }.sortedByDescending { it.second }

            if (rawViews.isEmpty()) {
                return@withContext AppResult.Success(emptyList())
            }

            val usersById = fetchUsersByIds(rawViews.map { it.first }.distinct())
            val viewers = rawViews.map { (uid, viewedAtMillis) ->
                val user = usersById[uid]
                StoryViewer(
                    uid = uid,
                    username = user?.username.orEmpty(),
                    displayName = user?.displayName.orEmpty(),
                    photoUrl = user?.photoUrl.orEmpty(),
                    viewedAtMillis = viewedAtMillis,
                )
            }
            AppResult.Success(viewers)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapError(throwable, fallback = "Unable to load story viewers"), throwable)
        }
    }

    override suspend fun deleteStory(storyId: String, requesterId: String): AppResult<Unit> =
        withContext(dispatchers.io) {
            try {
                val storyRef = firestore.collection(COLLECTION_STORIES).document(storyId)
                val snap = storyRef.get().await()
                if (!snap.exists()) {
                    throw NoSuchElementException("Story not found")
                }
                val dto = snap.toObject(StoryDto::class.java)
                    ?: throw IllegalStateException("Invalid story data")
                if (dto.authorId != requesterId) {
                    throw SecurityException("You can only delete your own stories")
                }
                storyRef.delete().await()
                AppResult.Success(Unit)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                AppResult.Error(mapError(throwable, fallback = "Failed to delete story"), throwable)
            }
        }

    private suspend fun fetchFollowedIds(viewerUid: String): Set<String> = try {
        val docs = firestore.collection(COLLECTION_FOLLOWS)
            .whereEqualTo(FIELD_FOLLOWER_ID, viewerUid)
            .getServerOrCache()
        docs.documents
            .mapNotNull { it.toObject(FollowDto::class.java)?.followingId }
            .filter { it.isNotBlank() }
            .toSet()
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Throwable) {
        emptySet()
    }

    private suspend fun fetchViewedStoryIds(storyIds: List<String>, viewerUid: String): Set<String> {
        if (storyIds.isEmpty()) return emptySet()
        return coroutineScope {
            storyIds.distinct().map { storyId ->
                async {
                    val snap = firestore.collection(COLLECTION_STORIES)
                        .document(storyId)
                        .collection(SUBCOLLECTION_VIEWS)
                        .document(viewerUid)
                        .getServerOrCacheOrNull()
                    if (snap?.exists() == true) storyId else null
                }
            }.awaitAll().filterNotNull().toSet()
        }
    }

    private suspend fun fetchUsersByIds(uids: List<String>): Map<String, User> {
        val cleanIds = uids.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) return emptyMap()
        val result = mutableMapOf<String, User>()
        for (chunk in cleanIds.chunked(WHERE_IN_LIMIT)) {
            try {
                val docs = firestore.collection(COLLECTION_USERS)
                    .whereIn(FieldPath.documentId(), chunk)
                    .getServerOrCache()
                docs.documents
                    .mapNotNull { it.toObject(UserDto::class.java)?.toDomain() }
                    .forEach { user -> result[user.uid] = user }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
            }
        }
        return result
    }

    private fun mapError(throwable: Throwable, fallback: String): String = when (throwable) {
        is FirebaseNetworkException -> "Network error. Check your internet connection."
        is NoSuchElementException, is SecurityException -> throwable.message ?: fallback
        else -> throwable.localizedMessage ?: fallback
    }

    private companion object {
        const val COLLECTION_STORIES = "stories"
        const val COLLECTION_FOLLOWS = "follows"
        const val COLLECTION_USERS = "users"
        const val SUBCOLLECTION_VIEWS = "views"
        const val FIELD_AUTHOR_ID = "authorId"
        const val FIELD_FOLLOWER_ID = "followerId"
        const val FIELD_EXPIRES_AT_MILLIS = "expiresAtMillis"
        const val FIELD_VIEWER_ID = "viewerId"
        const val FIELD_VIEWED_AT = "viewedAt"
        const val WHERE_IN_LIMIT = 10
    }
}
