package sk.sksv.timepassapp.feature.home.data.repository

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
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
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.home.domain.model.FeedSectionType
import sk.sksv.timepassapp.feature.home.domain.model.HomeFeedItem
import sk.sksv.timepassapp.feature.home.domain.model.HomeFeedPage
import sk.sksv.timepassapp.feature.home.domain.repository.HomeFeedRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Firestore implementation of [HomeFeedRepository].
 * Ranks followed users' posts at highest priority (`FOLLOWING`), followed by recent public
 * posts from other creators (`DISCOVERY`) so Home stays useful even before following anyone.
 */
@Singleton
class FirebaseHomeFeedRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val dispatchers: DispatcherProvider,
) : HomeFeedRepository {

    private data class CachedFeed(
        val viewerUid: String,
        val isFollowingAnyUsers: Boolean,
        val orderedItems: List<HomeFeedItem>,
    )

    private val cacheMutex = Mutex()
    private var cachedFeed: CachedFeed? = null

    override suspend fun getHomeFeed(
        viewerUid: String,
        cursorSection: FeedSectionType?,
        cursorMillis: Long?,
        cursorPostId: String?,
        pageSize: Int,
    ): AppResult<HomeFeedPage> = withContext(dispatchers.io) {
        try {
            val isNextPageRequest =
                cursorSection != null && cursorMillis != null && cursorPostId != null
            val snapshot = cacheMutex.withLock {
                val existing = cachedFeed?.takeIf { it.viewerUid == viewerUid }
                if (isNextPageRequest && existing != null) {
                    existing
                } else {
                    fetchFeedFromServer(viewerUid).also { cachedFeed = it }
                }
            }
            AppResult.Success(
                slicePage(
                    snapshot = snapshot,
                    cursorSection = cursorSection,
                    cursorMillis = cursorMillis,
                    cursorPostId = cursorPostId,
                    pageSize = pageSize,
                ),
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapError(throwable), throwable)
        }
    }

    override suspend fun refreshHomeFeed(
        viewerUid: String,
        pageSize: Int,
    ): AppResult<HomeFeedPage> = withContext(dispatchers.io) {
        try {
            val freshSnapshot = cacheMutex.withLock {
                fetchFeedFromServer(viewerUid).also { cachedFeed = it }
            }
            AppResult.Success(
                slicePage(
                    snapshot = freshSnapshot,
                    cursorSection = null,
                    cursorMillis = null,
                    cursorPostId = null,
                    pageSize = pageSize,
                ),
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapError(throwable), throwable)
        }
    }

    private suspend fun fetchFeedFromServer(viewerUid: String): CachedFeed {
        val followSnapshots = firestore.collection(COLLECTION_FOLLOWS)
            .whereEqualTo(FIELD_FOLLOWER_ID, viewerUid)
            .getServerOrCache()

        val followedIds = followSnapshots.documents
            .mapNotNull { it.toObject(FollowDto::class.java)?.followingId }
            .filter { it.isNotBlank() }
            .distinct()

        val rawFollowedPosts = mutableListOf<Post>()
        for (chunk in followedIds.chunked(WHERE_IN_LIMIT)) {
            val postDocs = firestore.collection(COLLECTION_POSTS)
                .whereIn(FIELD_AUTHOR_ID, chunk)
                .getServerOrCache()
            rawFollowedPosts += postDocs.documents.mapNotNull { it.toPostDomain() }
        }

        val followedIdSet = followedIds.toSet()
        val discoverySnapshot = firestore.collection(COLLECTION_POSTS)
            .orderBy(FIELD_CREATED_AT, Query.Direction.DESCENDING)
            .limit(DISCOVERY_FETCH_LIMIT)
            .getServerOrCache()

        val rawDiscoveryPosts = discoverySnapshot.documents
            .mapNotNull { it.toPostDomain() }
            .filter { post ->
                post.authorId.isNotBlank() &&
                    post.authorId != viewerUid &&
                    post.authorId !in followedIdSet
            }

        val allAuthorIds = (rawFollowedPosts + rawDiscoveryPosts)
            .map { it.authorId }
            .filter { it.isNotBlank() }
            .distinct()
        val authorsById = fetchAuthorsById(allAuthorIds)

        val orderedFollowed = rawFollowedPosts
            .map { it.withAuthor(authorsById[it.authorId]) }
            .sortedWith(POST_RECENCY_ORDER)
            .map { HomeFeedItem(post = it, section = FeedSectionType.FOLLOWING) }

        val orderedDiscovery = rawDiscoveryPosts
            .map { it.withAuthor(authorsById[it.authorId]) }
            .sortedWith(POST_RECENCY_ORDER)
            .map { HomeFeedItem(post = it, section = FeedSectionType.DISCOVERY) }

        val combined = (orderedFollowed + orderedDiscovery).distinctBy { it.post.id }

        return CachedFeed(
            viewerUid = viewerUid,
            isFollowingAnyUsers = followedIds.isNotEmpty(),
            orderedItems = combined,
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

    private fun Post.withAuthor(author: User?): Post =
        if (author != null) {
            copy(
                authorUsername = author.username,
                authorDisplayName = author.displayName,
                authorPhotoUrl = author.photoUrl,
            )
        } else {
            this
        }

    private fun slicePage(
        snapshot: CachedFeed,
        cursorSection: FeedSectionType?,
        cursorMillis: Long?,
        cursorPostId: String?,
        pageSize: Int,
    ): HomeFeedPage {
        val eligible = if (cursorSection != null && cursorMillis != null && cursorPostId != null) {
            snapshot.orderedItems.filter { item ->
                item.section.ordinal > cursorSection.ordinal ||
                    (
                        item.section == cursorSection && (
                            item.post.createdAtMillis < cursorMillis ||
                                (item.post.createdAtMillis == cursorMillis && item.post.id < cursorPostId)
                            )
                        )
            }
        } else {
            snapshot.orderedItems
        }

        val page = eligible.take(pageSize)
        val last = page.lastOrNull()
        val hasMore = eligible.size > page.size

        return HomeFeedPage(
            items = page,
            isFollowingAnyUsers = snapshot.isFollowingAnyUsers,
            hasMore = hasMore,
            nextCursorSection = if (hasMore) last?.section else null,
            nextCursorMillis = if (hasMore) last?.post?.createdAtMillis else null,
            nextCursorPostId = if (hasMore) last?.post?.id else null,
        )
    }

    private fun mapError(throwable: Throwable): String = when (throwable) {
        is FirebaseNetworkException -> "Network error. Check your internet connection."
        else -> throwable.localizedMessage ?: "Unable to load home feed"
    }

    private companion object {
        const val COLLECTION_FOLLOWS = "follows"
        const val COLLECTION_POSTS = "posts"
        const val COLLECTION_USERS = "users"
        const val FIELD_FOLLOWER_ID = "followerId"
        const val FIELD_AUTHOR_ID = "authorId"
        const val FIELD_CREATED_AT = "createdAt"
        const val WHERE_IN_LIMIT = 10
        const val DISCOVERY_FETCH_LIMIT = 40L
        val POST_RECENCY_ORDER: Comparator<Post> =
            compareByDescending<Post> { it.createdAtMillis }.thenByDescending { it.id }
    }
}
