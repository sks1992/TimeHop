package sk.sksv.timepassapp.feature.chat.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.chat.domain.repository.ChatRepository
import javax.inject.Inject

/** Marks all incoming messages in [chatId] as read for [uid]. */
class MarkChatReadUseCase @Inject constructor(
    private val chatRepository: ChatRepository,
) {
    suspend operator fun invoke(chatId: String, uid: String): AppResult<Unit> {
        val normalizedChatId = chatId.trim()
        val normalizedUid = uid.trim()
        if (normalizedChatId.isEmpty() || normalizedUid.isEmpty()) {
            return AppResult.Success(Unit)
        }
        return chatRepository.markChatRead(normalizedChatId, normalizedUid)
    }
}
