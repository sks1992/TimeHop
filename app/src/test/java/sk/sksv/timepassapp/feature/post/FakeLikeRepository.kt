package sk.sksv.timepassapp.feature.post

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.post.domain.model.LikeToggleResult
import sk.sksv.timepassapp.feature.post.domain.repository.LikeRepository

class FakeLikeRepository : LikeRepository {

    var observeError: String? = null
    var toggleError: String? = null
    var getLikedError: String? = null

    private val likedPairs = MutableStateFlow<Set<Pair<String, String>>>(emptySet())
    private val counts = mutableMapOf<String, Int>()

    fun seed(postId: String, likeCount: Int = 0, likedByUsers: Set<String> = emptySet()) {
        counts[postId] = likeCount
        likedPairs.value = likedPairs.value.filterNot { it.first == postId }.toSet() +
            likedByUsers.map { postId to it }
    }

    override fun observePostLikeStatus(postId: String, userId: String): Flow<AppResult<Boolean>> =
        likedPairs.map { set ->
            observeError?.let { return@map AppResult.Error(it) }
            AppResult.Success((postId to userId) in set)
        }

    override suspend fun getLikedPostIds(userId: String, postIds: List<String>): AppResult<Set<String>> {
        getLikedError?.let { return AppResult.Error(it) }
        val liked = likedPairs.value
            .filter { it.second == userId && it.first in postIds }
            .map { it.first }
            .toSet()
        return AppResult.Success(liked)
    }

    override suspend fun toggleLike(postId: String, userId: String): AppResult<LikeToggleResult> =
        applyLike(postId = postId, userId = userId, desiredLiked = null)

    override suspend fun setLike(
        postId: String,
        userId: String,
        liked: Boolean,
    ): AppResult<LikeToggleResult> =
        applyLike(postId = postId, userId = userId, desiredLiked = liked)

    private fun applyLike(
        postId: String,
        userId: String,
        desiredLiked: Boolean?,
    ): AppResult<LikeToggleResult> {
        toggleError?.let { return AppResult.Error(it) }
        val key = postId to userId
        val currentlyLiked = key in likedPairs.value
        val targetLiked = desiredLiked ?: !currentlyLiked
        val currentCount = (counts[postId] ?: 0).coerceAtLeast(0)
        return if (targetLiked == currentlyLiked) {
            AppResult.Success(LikeToggleResult(isLiked = currentlyLiked, likeCount = currentCount))
        } else if (!targetLiked) {
            val updated = (currentCount - 1).coerceAtLeast(0)
            counts[postId] = updated
            likedPairs.value = likedPairs.value - key
            AppResult.Success(LikeToggleResult(isLiked = false, likeCount = updated))
        } else {
            val updated = currentCount + 1
            counts[postId] = updated
            likedPairs.value = likedPairs.value + key
            AppResult.Success(LikeToggleResult(isLiked = true, likeCount = updated))
        }
    }
}
