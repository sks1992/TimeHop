package sk.sksv.timepassapp.feature.reels.data.repository

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.common.DispatcherProvider
import sk.sksv.timepassapp.core.firebase.dto.FollowDto
import sk.sksv.timepassapp.core.firebase.dto.UserDto
import sk.sksv.timepassapp.core.firebase.dto.toPostDomain
import sk.sksv.timepassapp.core.firebase.getServerOrCache
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.reels.domain.model.ShortVideosPage
import sk.sksv.timepassapp.feature.reels.domain.repository.ReelsRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Firestore implementation of [ReelsRepository] querying `mediaType == VIDEO` posts via
 * single-field equality (avoiding custom composite index requirements) and paginating by recency.
 */
@Singleton
class FirebaseReelsRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val dispatchers: DispatcherProvider,
) : ReelsRepository {

    private data class CachedVideos(
        val viewerUid: String,
        val followedAuthorIds: Set<String>,
        val orderedVideos: List<Post>,
    )

    private val cacheMutex = Mutex()
    private var cachedVideos: CachedVideos? = null

    override suspend fun getShortVideosFeed(
        viewerUid: String,
        cursorMillis: Long?,
        cursorPostId: String?,
        pageSize: Int,
    ): AppResult<ShortVideosPage> = withContext(dispatchers.io) {
        try {
            val isNextPage = cursorMillis != null && cursorPostId != null
            val snapshot = cacheMutex.withLock {
                val existing = cachedVideos?.takeIf { it.viewerUid == viewerUid }
                if (isNextPage && existing != null) {
                    existing
                } else {
                    fetchVideosFromServer(viewerUid).also { cachedVideos = it }
                }
            }
            AppResult.Success(slicePage(snapshot, cursorMillis, cursorPostId, pageSize))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapError(throwable), throwable)
        }
    }

    override suspend fun refreshShortVideosFeed(
        viewerUid: String,
        pageSize: Int,
    ): AppResult<ShortVideosPage> = withContext(dispatchers.io) {
        try {
            val fresh = cacheMutex.withLock {
                fetchVideosFromServer(viewerUid).also { cachedVideos = it }
            }
            AppResult.Success(slicePage(fresh, cursorMillis = null, cursorPostId = null, pageSize = pageSize))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapError(throwable), throwable)
        }
    }

    private suspend fun fetchVideosFromServer(viewerUid: String): CachedVideos {
        val followSnapshots = firestore.collection(COLLECTION_FOLLOWS)
            .whereEqualTo(FIELD_FOLLOWER_ID, viewerUid)
            .getServerOrCache()
        val followedIds = followSnapshots.documents
            .mapNotNull { it.toObject(FollowDto::class.java)?.followingId }
            .filter { it.isNotBlank() }
            .toSet()

        val videoSnapshots = firestore.collection(COLLECTION_POSTS)
            .whereEqualTo(FIELD_MEDIA_TYPE, MediaType.VIDEO.name)
            .getServerOrCache()

        val rawVideos = videoSnapshots.documents
            .mapNotNull { it.toPostDomain() }
            .filter { it.isVideo }

        val authorsById = fetchAuthorsById(rawVideos.map { it.authorId }.filter { it.isNotBlank() }.distinct())
        val ordered = rawVideos
            .map { post ->
                val author = authorsById[post.authorId]
                if (author != null) {
                    post.copy(
                        authorUsername = author.username,
                        authorDisplayName = author.displayName,
                        authorPhotoUrl = author.photoUrl,
                    )
                } else {
                    post
                }
            }
            .sortedWith(VIDEO_RECENCY_ORDER)

        return CachedVideos(
            viewerUid = viewerUid,
            followedAuthorIds = followedIds,
            orderedVideos = ordered,
        )
    }

    private suspend fun fetchAuthorsById(authorIds: List<String>): Map<String, User> {
        if (authorIds.isEmpty()) return emptyMap()
        val authorsById = mutableMapOf<String, User>()
        for (chunk in authorIds.chunked(WHERE_IN_LIMIT)) {
            val userDocs = firestore.collection(COLLECTION_USERS)
                .whereIn(FieldPath.documentId(), chunk)
                .getServerOrCache()
            userDocs.documents
                .mapNotNull { it.toObject(UserDto::class.java)?.toDomain() }
                .forEach { user -> authorsById[user.uid] = user }
        }
        return authorsById
    }

    private fun slicePage(
        snapshot: CachedVideos,
        cursorMillis: Long?,
        cursorPostId: String?,
        pageSize: Int,
    ): ShortVideosPage {
        val eligible = if (cursorMillis != null && cursorPostId != null) {
            snapshot.orderedVideos.filter { post ->
                post.createdAtMillis < cursorMillis ||
                    (post.createdAtMillis == cursorMillis && post.id < cursorPostId)
            }
        } else {
            snapshot.orderedVideos
        }
        val page = eligible.take(pageSize)
        val last = page.lastOrNull()
        val hasMore = eligible.size > page.size
        return ShortVideosPage(
            items = page,
            followedAuthorIds = snapshot.followedAuthorIds,
            hasMore = hasMore,
            nextCursorMillis = if (hasMore) last?.createdAtMillis else null,
            nextCursorPostId = if (hasMore) last?.id else null,
        )
    }

    private fun mapError(throwable: Throwable): String = when (throwable) {
        is FirebaseNetworkException -> "Network error. Check your internet connection."
        else -> throwable.localizedMessage ?: "Unable to load Reels"
    }

    private companion object {
        const val COLLECTION_POSTS = "posts"
        const val COLLECTION_USERS = "users"
        const val COLLECTION_FOLLOWS = "follows"
        const val FIELD_MEDIA_TYPE = "mediaType"
        const val FIELD_FOLLOWER_ID = "followerId"
        const val WHERE_IN_LIMIT = 10
        val VIDEO_RECENCY_ORDER: Comparator<Post> =
            compareByDescending<Post> { it.createdAtMillis }.thenByDescending { it.id }
    }
}
