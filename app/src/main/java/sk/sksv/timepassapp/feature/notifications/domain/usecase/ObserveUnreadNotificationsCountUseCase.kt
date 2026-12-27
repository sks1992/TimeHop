package sk.sksv.timepassapp.feature.notifications.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.notifications.domain.repository.NotificationRepository
import javax.inject.Inject

/** Streams the unread notification count for badge display in the Home top bar. */
class ObserveUnreadNotificationsCountUseCase @Inject constructor(
    private val notificationRepository: NotificationRepository,
) {
    operator fun invoke(userId: String): Flow<AppResult<Int>> {
        val normalized = userId.trim()
        if (normalized.isEmpty()) {
            return flowOf(AppResult.Success(0))
        }
        return notificationRepository.observeUnreadCount(normalized)
    }
}
