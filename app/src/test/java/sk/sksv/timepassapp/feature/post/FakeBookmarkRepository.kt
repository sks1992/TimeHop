package sk.sksv.timepassapp.feature.post

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.feature.post.domain.repository.BookmarkRepository

class FakeBookmarkRepository(
    private val postLookup: (String) -> Post? = { null },
) : BookmarkRepository {

    var toggleError: String? = null
    var loadError: String? = null

    private val savedByUserFlow = MutableStateFlow<Map<String, List<String>>>(emptyMap())

    fun seedSaved(userId: String, vararg postIdsNewestFirst: String) {
        savedByUserFlow.value = savedByUserFlow.value + (userId to postIdsNewestFirst.toList())
    }

    override fun observePostSavedStatus(postId: String, userId: String): Flow<AppResult<Boolean>> =
        savedByUserFlow.map { map ->
            AppResult.Success(postId in (map[userId].orEmpty()))
        }

    override suspend fun getSavedPostIds(userId: String, postIds: List<String>): AppResult<Set<String>> {
        loadError?.let { return AppResult.Error(it) }
        val userSaved = savedByUserFlow.value[userId].orEmpty().toSet()
        return AppResult.Success(postIds.filter { it in userSaved }.toSet())
    }

    override suspend fun setSaved(postId: String, userId: String, saved: Boolean): AppResult<Boolean> {
        toggleError?.let { return AppResult.Error(it) }
        val current = savedByUserFlow.value[userId].orEmpty()
        val updated = if (saved) {
            listOf(postId) + current.filterNot { it == postId }
        } else {
            current.filterNot { it == postId }
        }
        savedByUserFlow.value = savedByUserFlow.value + (userId to updated)
        return AppResult.Success(saved)
    }

    override fun observeSavedPosts(userId: String): Flow<AppResult<List<Post>>> =
        savedByUserFlow.map { map ->
            loadError?.let { return@map AppResult.Error(it) }
            val ordered = map[userId].orEmpty().mapNotNull { postLookup(it) }
            AppResult.Success(ordered)
        }
}
