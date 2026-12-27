package sk.sksv.timepassapp.feature.profile.domain.repository

import kotlinx.coroutines.flow.Flow
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.User

/** Contract for following/unfollowing users and querying follower/following lists. */
interface FollowRepository {
    fun observeIsFollowing(followerUid: String, targetUid: String): Flow<AppResult<Boolean>>
    suspend fun toggleFollow(followerUid: String, targetUid: String): AppResult<Boolean>
    suspend fun getFollowers(uid: String): AppResult<List<User>>
    suspend fun getFollowing(uid: String): AppResult<List<User>>
}
