package sk.sksv.timepassapp.feature.notifications.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.ActivityNotification
import sk.sksv.timepassapp.feature.notifications.domain.repository.NotificationRepository
import javax.inject.Inject

/** Streams the viewer's activity notifications ordered newest-first. */
class ObserveNotificationsUseCase @Inject constructor(
    private val notificationRepository: NotificationRepository,
) {
    operator fun invoke(userId: String): Flow<AppResult<List<ActivityNotification>>> {
        val normalized = userId.trim()
        if (normalized.isEmpty()) {
            return flowOf(AppResult.Error("User ID is required"))
        }
        return notificationRepository.observeNotifications(normalized)
    }
}
