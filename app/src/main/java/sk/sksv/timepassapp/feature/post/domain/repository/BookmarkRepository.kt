package sk.sksv.timepassapp.feature.post.domain.repository

import kotlinx.coroutines.flow.Flow
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.Post

/** Contract for observing and toggling private post bookmarks under `users/{uid}/savedPosts`. */
interface BookmarkRepository {
    fun observePostSavedStatus(postId: String, userId: String): Flow<AppResult<Boolean>>

    suspend fun getSavedPostIds(userId: String, postIds: List<String>): AppResult<Set<String>>

    suspend fun setSaved(postId: String, userId: String, saved: Boolean): AppResult<Boolean>

    fun observeSavedPosts(userId: String): Flow<AppResult<List<Post>>>
}
