package sk.sksv.timepassapp.feature.chat

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.ChatIdHelper
import sk.sksv.timepassapp.core.model.ChatMessage
import sk.sksv.timepassapp.core.model.ChatThread
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.chat.domain.repository.ChatRepository

class FakeChatRepository(
    initialUsers: Map<String, User> = emptyMap(),
    initialPosts: Map<String, Post> = emptyMap(),
) : ChatRepository {

    private val users = initialUsers.toMutableMap()
    private val posts = initialPosts.toMutableMap()
    private val chatsFlow = MutableStateFlow<Map<String, ChatState>>(emptyMap())
    private val messagesFlow = MutableStateFlow<Map<String, List<ChatMessage>>>(emptyMap())
    private var nextMessageSeq = 1

    var observeInboxError: String? = null
    var observeMessagesError: String? = null
    var getOrCreateError: String? = null
    var sendError: String? = null
    var searchError: String? = null
    val markReadCalls = mutableListOf<Pair<String, String>>()

    private data class ChatState(
        val id: String,
        val participantIds: List<String>,
        val lastMessage: String = "",
        val lastMessageSenderId: String = "",
        val lastUpdatedAtMillis: Long = 0L,
        val unreadCounts: Map<String, Int> = emptyMap(),
    )

    fun seedUsers(vararg seeded: User) {
        seeded.forEach { users[it.uid] = it }
    }

    fun seedPosts(vararg seeded: Post) {
        seeded.forEach { posts[it.id] = it }
    }

    override fun observeInboxChats(uid: String): Flow<AppResult<List<ChatThread>>> {
        return chatsFlow.map { map ->
            observeInboxError?.let { return@map AppResult.Error(it) }
            val list = map.values
                .filter { uid in it.participantIds }
                .map { chat ->
                    val otherUid = chat.participantIds.firstOrNull { it != uid }
                    ChatThread(
                        id = chat.id,
                        participantIds = chat.participantIds,
                        otherParticipant = otherUid?.let { users[it] },
                        lastMessage = chat.lastMessage,
                        lastMessageSenderId = chat.lastMessageSenderId,
                        lastUpdatedAtMillis = chat.lastUpdatedAtMillis,
                        unreadCount = chat.unreadCounts[uid] ?: 0,
                    )
                }
                .sortedByDescending { it.lastUpdatedAtMillis }
            AppResult.Success(list)
        }
    }

    override fun observeTotalUnreadCount(uid: String): Flow<AppResult<Int>> {
        return chatsFlow.map { map ->
            val total = map.values
                .filter { uid in it.participantIds }
                .sumOf { it.unreadCounts[uid] ?: 0 }
            AppResult.Success(total)
        }
    }

    override fun observeMessages(chatId: String): Flow<AppResult<List<ChatMessage>>> {
        return messagesFlow.map { map ->
            observeMessagesError?.let { return@map AppResult.Error(it) }
            AppResult.Success(map[chatId].orEmpty())
        }
    }

    override suspend fun getOrCreateChat(currentUid: String, otherUid: String): AppResult<ChatThread> {
        getOrCreateError?.let { return AppResult.Error(it) }
        val chatId = ChatIdHelper.forUsers(currentUid, otherUid)
        val existing = chatsFlow.value[chatId]
        val state = existing ?: ChatState(
            id = chatId,
            participantIds = listOf(currentUid, otherUid).sorted(),
            lastUpdatedAtMillis = 1_000L,
            unreadCounts = mapOf(currentUid to 0, otherUid to 0),
        ).also { created ->
            chatsFlow.value = chatsFlow.value + (chatId to created)
        }
        return AppResult.Success(
            ChatThread(
                id = state.id,
                participantIds = state.participantIds,
                otherParticipant = users[otherUid],
                lastMessage = state.lastMessage,
                lastMessageSenderId = state.lastMessageSenderId,
                lastUpdatedAtMillis = state.lastUpdatedAtMillis,
                unreadCount = state.unreadCounts[currentUid] ?: 0,
            ),
        )
    }

    override suspend fun sendMessage(
        chatId: String,
        senderId: String,
        recipientId: String,
        text: String,
        sharedPostId: String?,
    ): AppResult<ChatMessage> {
        sendError?.let { return AppResult.Error(it) }
        val existingChat = chatsFlow.value[chatId] ?: ChatState(
            id = chatId,
            participantIds = listOf(senderId, recipientId).sorted(),
        )
        val msg = ChatMessage(
            id = "m-${nextMessageSeq++}",
            chatId = chatId,
            senderId = senderId,
            text = text,
            sharedPostId = sharedPostId,
            sharedPost = sharedPostId?.let { posts[it] },
            createdAtMillis = nextMessageSeq * 1_000L,
        )
        val existingMsgs = messagesFlow.value[chatId].orEmpty()
        messagesFlow.value = messagesFlow.value + (chatId to (existingMsgs + msg))

        val nextUnread = (existingChat.unreadCounts[recipientId] ?: 0) + 1
        chatsFlow.value = chatsFlow.value + (
            chatId to existingChat.copy(
                lastMessage = text.ifBlank { "Shared a post" },
                lastMessageSenderId = senderId,
                lastUpdatedAtMillis = msg.createdAtMillis,
                unreadCounts = existingChat.unreadCounts + (recipientId to nextUnread) + (senderId to 0),
            )
            )
        return AppResult.Success(msg)
    }

    override suspend fun markChatRead(chatId: String, uid: String): AppResult<Unit> {
        markReadCalls += chatId to uid
        val chat = chatsFlow.value[chatId] ?: return AppResult.Success(Unit)
        chatsFlow.value = chatsFlow.value + (
            chatId to chat.copy(unreadCounts = chat.unreadCounts + (uid to 0))
            )
        return AppResult.Success(Unit)
    }

    override suspend fun searchRecipients(currentUid: String, query: String): AppResult<List<User>> {
        searchError?.let { return AppResult.Error(it) }
        val normalized = query.trim().lowercase()
        val matches = users.values
            .filter { it.uid != currentUid }
            .filter { user ->
                normalized.isEmpty() ||
                    user.username.lowercase().contains(normalized) ||
                    user.displayName.lowercase().contains(normalized)
            }
            .sortedBy { it.username.lowercase() }
        return AppResult.Success(matches)
    }
}
