package sk.sksv.timepassapp.feature.search.domain.repository

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.core.model.User

/** Contract for searching TimeHop users, searching hashtag posts, and browsing Explore posts. */
interface SearchRepository {
    suspend fun searchUsers(query: String): AppResult<List<User>>

    suspend fun getUserByUsername(username: String): AppResult<User?>

    suspend fun searchPostsByHashtag(hashtag: String): AppResult<List<Post>>

    suspend fun getExplorePosts(limit: Int = DEFAULT_EXPLORE_LIMIT): AppResult<List<Post>>

    companion object {
        const val DEFAULT_EXPLORE_LIMIT = 30
    }
}
