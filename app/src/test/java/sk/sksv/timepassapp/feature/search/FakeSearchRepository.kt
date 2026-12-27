package sk.sksv.timepassapp.feature.search

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.search.domain.repository.SearchRepository
import java.util.Locale

class FakeSearchRepository(
    private val users: List<User> = emptyList(),
    private val posts: List<Post> = emptyList(),
) : SearchRepository {

    var searchError: String? = null
    var exploreError: String? = null
    val recordedQueries = mutableListOf<String>()
    val recordedHashtags = mutableListOf<String>()

    override suspend fun searchUsers(query: String): AppResult<List<User>> {
        recordedQueries += query
        searchError?.let { return AppResult.Error(it) }
        val normalized = query.lowercase(Locale.ROOT)
        val matches = users
            .filter { user ->
                user.username.lowercase(Locale.ROOT).contains(normalized) ||
                    user.displayName.lowercase(Locale.ROOT).contains(normalized)
            }
            .sortedBy { it.username.lowercase(Locale.ROOT) }
        return AppResult.Success(matches)
    }

    override suspend fun getUserByUsername(username: String): AppResult<User?> {
        searchError?.let { return AppResult.Error(it) }
        val normalized = username.trim().removePrefix("@").lowercase(Locale.ROOT)
        return AppResult.Success(users.firstOrNull { it.username.lowercase(Locale.ROOT) == normalized })
    }

    override suspend fun searchPostsByHashtag(hashtag: String): AppResult<List<Post>> {
        recordedHashtags += hashtag
        searchError?.let { return AppResult.Error(it) }
        val normalized = hashtag.lowercase(Locale.ROOT)
        val matches = posts
            .filter { post -> normalized in post.hashtags.map { it.lowercase(Locale.ROOT) } }
            .sortedWith(compareByDescending<Post> { it.createdAtMillis }.thenByDescending { it.id })
        return AppResult.Success(matches)
    }

    override suspend fun getExplorePosts(limit: Int): AppResult<List<Post>> {
        exploreError?.let { return AppResult.Error(it) }
        return AppResult.Success(
            posts
                .sortedWith(compareByDescending<Post> { it.createdAtMillis }.thenByDescending { it.id })
                .take(limit),
        )
    }
}
