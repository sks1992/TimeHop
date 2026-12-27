package sk.sksv.timepassapp.feature.notifications.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.notifications.domain.repository.NotificationRepository
import javax.inject.Inject

/** Marks all unread notifications as read when the viewer opens the Activity screen. */
class MarkNotificationsReadUseCase @Inject constructor(
    private val notificationRepository: NotificationRepository,
) {
    suspend operator fun invoke(userId: String): AppResult<Unit> {
        val normalized = userId.trim()
        if (normalized.isEmpty()) {
            return AppResult.Error("User ID is required")
        }
        return notificationRepository.markAllRead(normalized)
    }
}
