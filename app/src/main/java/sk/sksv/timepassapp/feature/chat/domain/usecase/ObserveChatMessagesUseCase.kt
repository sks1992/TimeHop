package sk.sksv.timepassapp.feature.chat.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.ChatMessage
import sk.sksv.timepassapp.feature.chat.domain.repository.ChatRepository
import javax.inject.Inject

/** Streams live messages inside a 1-to-1 chat room. */
class ObserveChatMessagesUseCase @Inject constructor(
    private val chatRepository: ChatRepository,
) {
    operator fun invoke(chatId: String): Flow<AppResult<List<ChatMessage>>> {
        val normalizedChatId = chatId.trim()
        if (normalizedChatId.isEmpty()) {
            return flowOf(AppResult.Error("Chat ID is required"))
        }
        return chatRepository.observeMessages(normalizedChatId)
    }
}
