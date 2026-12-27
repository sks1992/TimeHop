package sk.sksv.timepassapp.feature.profile

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.profile.domain.repository.FollowRepository

class FakeFollowRepository(
    private val usersById: Map<String, User> = emptyMap(),
) : FollowRepository {

    private val relationsFlow = MutableStateFlow<Set<Pair<String, String>>>(emptySet())

    var toggleError: String? = null
    var followersError: String? = null
    var followingError: String? = null
    var toggleCalls: Int = 0

    fun seedFollow(followerUid: String, targetUid: String) {
        relationsFlow.value = relationsFlow.value + (followerUid to targetUid)
    }

    override fun observeIsFollowing(followerUid: String, targetUid: String): Flow<AppResult<Boolean>> {
        return relationsFlow.map { relations ->
            AppResult.Success((followerUid to targetUid) in relations)
        }
    }

    override suspend fun toggleFollow(followerUid: String, targetUid: String): AppResult<Boolean> {
        toggleCalls++
        toggleError?.let { return AppResult.Error(it) }
        val key = followerUid to targetUid
        val currentlyFollowing = key in relationsFlow.value
        relationsFlow.value = if (currentlyFollowing) {
            relationsFlow.value - key
        } else {
            relationsFlow.value + key
        }
        return AppResult.Success(!currentlyFollowing)
    }

    override suspend fun getFollowers(uid: String): AppResult<List<User>> {
        followersError?.let { return AppResult.Error(it) }
        val followerIds = relationsFlow.value
            .filter { (_, target) -> target == uid }
            .map { (follower, _) -> follower }
        return AppResult.Success(followerIds.mapNotNull { usersById[it] })
    }

    override suspend fun getFollowing(uid: String): AppResult<List<User>> {
        followingError?.let { return AppResult.Error(it) }
        val followingIds = relationsFlow.value
            .filter { (follower, _) -> follower == uid }
            .map { (_, target) -> target }
        return AppResult.Success(followingIds.mapNotNull { usersById[it] })
    }
}
