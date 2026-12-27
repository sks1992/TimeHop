package sk.sksv.timepassapp.feature.notifications.domain.repository

import kotlinx.coroutines.flow.Flow
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.ActivityNotification
import sk.sksv.timepassapp.core.model.ActivityType

/** Contract for creating, observing, and marking in-app activity notifications as read. */
interface NotificationRepository {
    fun observeNotifications(userId: String): Flow<AppResult<List<ActivityNotification>>>

    fun observeUnreadCount(userId: String): Flow<AppResult<Int>>

    suspend fun createNotification(
        recipientId: String,
        actorId: String,
        type: ActivityType,
        postId: String = "",
        commentText: String = "",
    ): AppResult<Unit>

    suspend fun markAllRead(userId: String): AppResult<Unit>
}
