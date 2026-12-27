package sk.sksv.timepassapp.feature.chat.domain.repository

import kotlinx.coroutines.flow.Flow
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.ChatMessage
import sk.sksv.timepassapp.core.model.ChatThread
import sk.sksv.timepassapp.core.model.User

/** Contract for real-time 1-to-1 direct messaging, unread tracking, and post sharing. */
interface ChatRepository {
    fun observeInboxChats(uid: String): Flow<AppResult<List<ChatThread>>>

    fun observeTotalUnreadCount(uid: String): Flow<AppResult<Int>>

    fun observeMessages(chatId: String): Flow<AppResult<List<ChatMessage>>>

    suspend fun getOrCreateChat(currentUid: String, otherUid: String): AppResult<ChatThread>

    suspend fun sendMessage(
        chatId: String,
        senderId: String,
        recipientId: String,
        text: String,
        sharedPostId: String? = null,
    ): AppResult<ChatMessage>

    suspend fun markChatRead(chatId: String, uid: String): AppResult<Unit>

    suspend fun searchRecipients(currentUid: String, query: String): AppResult<List<User>>
}
