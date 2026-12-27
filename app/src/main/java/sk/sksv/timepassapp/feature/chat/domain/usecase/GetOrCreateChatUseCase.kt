package sk.sksv.timepassapp.feature.chat.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.ChatThread
import sk.sksv.timepassapp.feature.chat.domain.repository.ChatRepository
import javax.inject.Inject

/** Finds an existing deterministic 1-to-1 chat room or creates one if absent. */
class GetOrCreateChatUseCase @Inject constructor(
    private val chatRepository: ChatRepository,
) {
    suspend operator fun invoke(currentUid: String, otherUid: String): AppResult<ChatThread> {
        val normalizedCurrent = currentUid.trim()
        val normalizedOther = otherUid.trim()
        if (normalizedCurrent.isEmpty()) {
            return AppResult.Error("Sign in required to start a conversation")
        }
        if (normalizedOther.isEmpty()) {
            return AppResult.Error("Recipient is required")
        }
        if (normalizedCurrent == normalizedOther) {
            return AppResult.Error("You cannot message yourself")
        }
        return chatRepository.getOrCreateChat(
            currentUid = normalizedCurrent,
            otherUid = normalizedOther,
        )
    }
}
