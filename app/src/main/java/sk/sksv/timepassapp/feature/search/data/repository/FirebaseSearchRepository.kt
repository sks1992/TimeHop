package sk.sksv.timepassapp.feature.search.data.repository

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.common.DispatcherProvider
import sk.sksv.timepassapp.core.firebase.dto.UserDto
import sk.sksv.timepassapp.core.firebase.dto.toPostDomain
import sk.sksv.timepassapp.core.firebase.getServerOrCache
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.search.domain.repository.SearchRepository
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Firestore implementation of [SearchRepository] supporting user search,
 * `#hashtag` post search (`whereArrayContains("hashtags", tag)`), and Explore Grid posts.
 */
@Singleton
class FirebaseSearchRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val dispatchers: DispatcherProvider,
) : SearchRepository {

    override suspend fun searchUsers(query: String): AppResult<List<User>> =
        withContext(dispatchers.io) {
            try {
                val snapshots = firestore.collection(COLLECTION_USERS)
                    .limit(USER_QUERY_LIMIT)
                    .get(Source.SERVER)
                    .await()

                val matches = snapshots.documents
                    .mapNotNull { it.toObject(UserDto::class.java)?.toDomain() }
                    .mapNotNull { user ->
                        val rank = matchRank(user = user, normalizedQuery = query)
                        if (rank != null) rank to user else null
                    }
                    .sortedWith(
                        compareBy<Pair<Int, User>> { it.first }
                            .thenBy { it.second.username.lowercase(Locale.ROOT) },
                    )
                    .take(RESULT_LIMIT)
                    .map { it.second }

                AppResult.Success(matches)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                AppResult.Error(mapError(throwable, fallback = "Unable to search users"), throwable)
            }
        }

    override suspend fun getUserByUsername(username: String): AppResult<User?> =
        withContext(dispatchers.io) {
            try {
                val normalized = username.trim().removePrefix("@").lowercase(Locale.ROOT)
                if (normalized.isEmpty()) return@withContext AppResult.Success(null)

                val exactSnap = firestore.collection(COLLECTION_USERS)
                    .whereEqualTo(FIELD_USERNAME, normalized)
                    .limit(1)
                    .getServerOrCache()
                val exactMatch = exactSnap.documents
                    .firstOrNull()
                    ?.toObject(UserDto::class.java)
                    ?.toDomain()
                if (exactMatch != null) {
                    return@withContext AppResult.Success(exactMatch)
                }

                val fallbackSnap = firestore.collection(COLLECTION_USERS)
                    .limit(USER_QUERY_LIMIT)
                    .getServerOrCache()
                val fallbackMatch = fallbackSnap.documents
                    .mapNotNull { it.toObject(UserDto::class.java)?.toDomain() }
                    .firstOrNull { it.username.lowercase(Locale.ROOT) == normalized }
                AppResult.Success(fallbackMatch)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                AppResult.Error(mapError(throwable, fallback = "Unable to look up user"), throwable)
            }
        }

    override suspend fun searchPostsByHashtag(hashtag: String): AppResult<List<Post>> =
        withContext(dispatchers.io) {
            try {
                val snapshots = firestore.collection(COLLECTION_POSTS)
                    .whereArrayContains(FIELD_HASHTAGS, hashtag)
                    .limit(HASHTAG_QUERY_LIMIT)
                    .get()
                    .await()

                val rawPosts = snapshots.documents
                    .mapNotNull { it.toPostDomain() }
                    .sortedWith(
                        compareByDescending<Post> { it.createdAtMillis }
                            .thenByDescending { it.id },
                    )

                AppResult.Success(hydrateAuthors(rawPosts))
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                AppResult.Error(mapError(throwable, fallback = "Unable to search #$hashtag"), throwable)
            }
        }

    override suspend fun getExplorePosts(limit: Int): AppResult<List<Post>> =
        withContext(dispatchers.io) {
            try {
                val safeLimit = limit.coerceIn(1, 60).toLong()
                val snapshots = firestore.collection(COLLECTION_POSTS)
                    .orderBy(FIELD_CREATED_AT, Query.Direction.DESCENDING)
                    .limit(safeLimit)
                    .get()
                    .await()

                val rawPosts = snapshots.documents
                    .mapNotNull { it.toPostDomain() }
                    .sortedWith(
                        compareByDescending<Post> { it.createdAtMillis }
                            .thenByDescending { it.id },
                    )

                AppResult.Success(hydrateAuthors(rawPosts))
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                AppResult.Error(mapError(throwable, fallback = "Unable to load Explore"), throwable)
            }
        }

    private suspend fun hydrateAuthors(posts: List<Post>): List<Post> {
        if (posts.isEmpty()) return emptyList()
        val authorsById = mutableMapOf<String, User>()
        for (chunk in posts.map { it.authorId }.filter { it.isNotBlank() }.distinct().chunked(WHERE_IN_LIMIT)) {
            try {
                val docs = firestore.collection(COLLECTION_USERS)
                    .whereIn(FieldPath.documentId(), chunk)
                    .get()
                    .await()
                docs.documents
                    .mapNotNull { it.toObject(UserDto::class.java)?.toDomain() }
                    .forEach { user -> authorsById[user.uid] = user }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
            }
        }
        return posts.map { post ->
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
    }

    private fun matchRank(user: User, normalizedQuery: String): Int? {
        val username = user.username.lowercase(Locale.ROOT)
        val displayName = user.displayName.lowercase(Locale.ROOT)
        return when {
            username == normalizedQuery -> 0
            username.startsWith(normalizedQuery) -> 1
            displayName.startsWith(normalizedQuery) -> 2
            username.contains(normalizedQuery) || displayName.contains(normalizedQuery) -> 3
            else -> null
        }
    }

    private fun mapError(throwable: Throwable, fallback: String): String = when (throwable) {
        is FirebaseNetworkException -> "Network error. Check your internet connection."
        else -> throwable.localizedMessage ?: fallback
    }

    private companion object {
        const val COLLECTION_USERS = "users"
        const val COLLECTION_POSTS = "posts"
        const val FIELD_USERNAME = "username"
        const val FIELD_HASHTAGS = "hashtags"
        const val FIELD_CREATED_AT = "createdAt"
        const val USER_QUERY_LIMIT = 200L
        const val HASHTAG_QUERY_LIMIT = 60L
        const val RESULT_LIMIT = 40
        const val WHERE_IN_LIMIT = 10
    }
}
