package sk.sksv.timepassapp.feature.chat.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.chat.domain.repository.ChatRepository
import javax.inject.Inject

/** Streams the total unread message count across all 1-to-1 conversations. */
class ObserveChatUnreadCountUseCase @Inject constructor(
    private val chatRepository: ChatRepository,
) {
    operator fun invoke(uid: String): Flow<AppResult<Int>> {
        val normalizedUid = uid.trim()
        if (normalizedUid.isEmpty()) {
            return flowOf(AppResult.Success(0))
        }
        return chatRepository.observeTotalUnreadCount(normalizedUid)
    }
}
