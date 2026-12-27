package sk.sksv.timepassapp.feature.chat.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.ChatMessage
import sk.sksv.timepassapp.feature.chat.domain.repository.ChatRepository
import javax.inject.Inject

/** Validates message text or shared post attachment and sends a direct message. */
class SendChatMessageUseCase @Inject constructor(
    private val chatRepository: ChatRepository,
) {
    suspend operator fun invoke(
        chatId: String,
        senderId: String,
        recipientId: String,
        text: String,
        sharedPostId: String? = null,
    ): AppResult<ChatMessage> {
        val normalizedChatId = chatId.trim()
        val normalizedSender = senderId.trim()
        val normalizedRecipient = recipientId.trim()
        val normalizedText = text.trim()
        val normalizedPostId = sharedPostId?.trim()?.takeIf { it.isNotEmpty() }

        if (normalizedSender.isEmpty()) {
            return AppResult.Error("Sign in required to send messages")
        }
        if (normalizedChatId.isEmpty() || normalizedRecipient.isEmpty()) {
            return AppResult.Error("Conversation is unavailable")
        }
        if (normalizedSender == normalizedRecipient) {
            return AppResult.Error("You cannot message yourself")
        }
        if (normalizedText.isEmpty() && normalizedPostId == null) {
            return AppResult.Error("Write a message or attach a post")
        }
        if (normalizedText.length > MAX_MESSAGE_LENGTH) {
            return AppResult.Error("Message cannot exceed $MAX_MESSAGE_LENGTH characters")
        }

        return chatRepository.sendMessage(
            chatId = normalizedChatId,
            senderId = normalizedSender,
            recipientId = normalizedRecipient,
            text = normalizedText,
            sharedPostId = normalizedPostId,
        )
    }

    /** Ensures a 1-to-1 chat exists with [recipientId] and shares [postId] with optional [note]. */
    suspend fun sendPostToUser(
        senderId: String,
        recipientId: String,
        postId: String,
        note: String = "",
    ): AppResult<ChatMessage> {
        val normalizedSender = senderId.trim()
        val normalizedRecipient = recipientId.trim()
        val normalizedPostId = postId.trim()
        if (normalizedSender.isEmpty()) {
            return AppResult.Error("Sign in required to share a post")
        }
        if (normalizedRecipient.isEmpty() || normalizedRecipient == normalizedSender) {
            return AppResult.Error("Select a valid recipient")
        }
        if (normalizedPostId.isEmpty()) {
            return AppResult.Error("Post ID is required")
        }
        val chatResult = chatRepository.getOrCreateChat(normalizedSender, normalizedRecipient)
        return when (chatResult) {
            is AppResult.Error -> chatResult
            is AppResult.Success -> invoke(
                chatId = chatResult.data.id,
                senderId = normalizedSender,
                recipientId = normalizedRecipient,
                text = note,
                sharedPostId = normalizedPostId,
            )
        }
    }

    companion object {
        const val MAX_MESSAGE_LENGTH = 1000
    }
}
