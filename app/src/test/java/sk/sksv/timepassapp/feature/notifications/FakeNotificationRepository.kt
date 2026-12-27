package sk.sksv.timepassapp.feature.notifications

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.ActivityNotification
import sk.sksv.timepassapp.core.model.ActivityType
import sk.sksv.timepassapp.feature.notifications.domain.repository.NotificationRepository

class FakeNotificationRepository : NotificationRepository {

    var loadError: String? = null
    var createError: String? = null
    var markReadError: String? = null
    var markReadCalls = 0

    private val notificationsFlow = MutableStateFlow<List<ActivityNotification>>(emptyList())

    fun seedNotifications(vararg items: ActivityNotification) {
        notificationsFlow.value = items.toList()
    }

    fun snapshotFor(userId: String): List<ActivityNotification> =
        notificationsFlow.value.filter { it.recipientId == userId }

    override fun observeNotifications(userId: String): Flow<AppResult<List<ActivityNotification>>> =
        notificationsFlow.map { all ->
            loadError?.let { return@map AppResult.Error(it) }
            val filtered = all
                .filter { it.recipientId == userId }
                .sortedWith(
                    compareByDescending<ActivityNotification> { it.createdAtMillis }
                        .thenByDescending { it.id },
                )
            AppResult.Success(filtered)
        }

    override fun observeUnreadCount(userId: String): Flow<AppResult<Int>> =
        notificationsFlow.map { all ->
            AppResult.Success(all.count { it.recipientId == userId && !it.isRead })
        }

    override suspend fun createNotification(
        recipientId: String,
        actorId: String,
        type: ActivityType,
        postId: String,
        commentText: String,
    ): AppResult<Unit> {
        createError?.let { return AppResult.Error(it) }
        val deterministicId = when (type) {
            ActivityType.LIKE -> "like_${postId}_$actorId"
            ActivityType.FOLLOW -> "follow_$actorId"
            ActivityType.COMMENT -> "comment_${notificationsFlow.value.size + 1}"
            ActivityType.MENTION -> "mention_${notificationsFlow.value.size + 1}"
        }
        val next = ActivityNotification(
            id = deterministicId,
            recipientId = recipientId,
            actorId = actorId,
            type = type,
            postId = postId,
            commentText = commentText,
            isRead = false,
            createdAtMillis = 1_700_000_000_000L + notificationsFlow.value.size,
            actorUsername = actorId,
        )
        notificationsFlow.value = notificationsFlow.value
            .filterNot { it.id == deterministicId && it.recipientId == recipientId } + next
        return AppResult.Success(Unit)
    }

    override suspend fun markAllRead(userId: String): AppResult<Unit> {
        markReadCalls++
        markReadError?.let { return AppResult.Error(it) }
        notificationsFlow.value = notificationsFlow.value.map { item ->
            if (item.recipientId == userId) item.copy(isRead = true) else item
        }
        return AppResult.Success(Unit)
    }
}
