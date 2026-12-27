package sk.sksv.timepassapp.feature.chat.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.chat.domain.repository.ChatRepository
import javax.inject.Inject

/** Finds followed/recent or matching users to start a chat or share a post with. */
class SearchChatRecipientsUseCase @Inject constructor(
    private val chatRepository: ChatRepository,
) {
    suspend operator fun invoke(currentUid: String, query: String = ""): AppResult<List<User>> {
        val normalizedUid = currentUid.trim()
        if (normalizedUid.isEmpty()) {
            return AppResult.Success(emptyList())
        }
        return chatRepository.searchRecipients(normalizedUid, query.trim())
    }
}
