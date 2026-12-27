package sk.sksv.timepassapp.feature.chat.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.ChatThread
import sk.sksv.timepassapp.feature.chat.domain.repository.ChatRepository
import javax.inject.Inject

/** Streams the user's 1-to-1 chat conversations ordered by latest activity. */
class ObserveInboxChatsUseCase @Inject constructor(
    private val chatRepository: ChatRepository,
) {
    operator fun invoke(uid: String): Flow<AppResult<List<ChatThread>>> {
        val normalizedUid = uid.trim()
        if (normalizedUid.isEmpty()) {
            return flowOf(AppResult.Error("Sign in required to view messages"))
        }
        return chatRepository.observeInboxChats(normalizedUid)
    }
}
