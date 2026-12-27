package sk.sksv.timepassapp.feature.post.domain.repository

import kotlinx.coroutines.flow.Flow
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.post.domain.model.LikeToggleResult

/** Contract for observing and toggling likes on TimeHop posts. */
interface LikeRepository {
    fun observePostLikeStatus(postId: String, userId: String): Flow<AppResult<Boolean>>
    suspend fun getLikedPostIds(userId: String, postIds: List<String>): AppResult<Set<String>>
    suspend fun toggleLike(postId: String, userId: String): AppResult<LikeToggleResult>
    suspend fun setLike(postId: String, userId: String, liked: Boolean): AppResult<LikeToggleResult>
}
