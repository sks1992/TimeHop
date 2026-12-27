package sk.sksv.timepassapp.feature.notifications.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.ActivityType
import sk.sksv.timepassapp.feature.notifications.domain.repository.NotificationRepository
import javax.inject.Inject

/**
 * Records an in-app activity notification when someone likes a post, comments on a post,
 * or follows a user. Automatically skips self-notifications.
 */
class CreateActivityNotificationUseCase @Inject constructor(
    private val notificationRepository: NotificationRepository,
) {
    suspend operator fun invoke(
        recipientId: String,
        actorId: String,
        type: ActivityType,
        postId: String = "",
        commentText: String = "",
    ): AppResult<Unit> {
        val normalizedRecipient = recipientId.trim()
        val normalizedActor = actorId.trim()
        val normalizedPostId = postId.trim()

        if (normalizedRecipient.isEmpty() || normalizedActor.isEmpty()) {
            return AppResult.Success(Unit)
        }
        if (normalizedRecipient == normalizedActor) {
            return AppResult.Success(Unit)
        }
        if ((type == ActivityType.LIKE || type == ActivityType.COMMENT || type == ActivityType.MENTION) && normalizedPostId.isEmpty()) {
            return AppResult.Error("Post ID is required for post notifications")
        }

        val snippet = commentText.trim().let { raw ->
            if (raw.length > MAX_COMMENT_SNIPPET_LENGTH) {
                raw.take(MAX_COMMENT_SNIPPET_LENGTH) + "..."
            } else {
                raw
            }
        }

        return notificationRepository.createNotification(
            recipientId = normalizedRecipient,
            actorId = normalizedActor,
            type = type,
            postId = normalizedPostId,
            commentText = snippet,
        )
    }

    companion object {
        const val MAX_COMMENT_SNIPPET_LENGTH = 100
    }
}
