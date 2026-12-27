package sk.sksv.timepassapp.core.firebase.dto

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import sk.sksv.timepassapp.core.model.ChatMessage
import sk.sksv.timepassapp.core.model.ChatThread
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.core.model.User

/** Firestore schema for `chats/{chatId}`. */
@IgnoreExtraProperties
data class ChatDto(
    val id: String = "",
    val participantIds: List<String> = emptyList(),
    val lastMessage: String = "",
    val lastMessageSenderId: String = "",
    val unreadCounts: Map<String, Int> = emptyMap(),
    @ServerTimestamp
    val lastUpdatedAt: Timestamp? = null,
) {
    fun toDomain(
        viewerUid: String,
        otherParticipant: User? = null,
        lastUpdatedAtMillisOverride: Long? = null,
    ): ChatThread {
        return ChatThread(
            id = id,
            participantIds = participantIds,
            otherParticipant = otherParticipant,
            lastMessage = lastMessage,
            lastMessageSenderId = lastMessageSenderId,
            lastUpdatedAtMillis = lastUpdatedAtMillisOverride ?: lastUpdatedAt?.toDate()?.time ?: 0L,
            unreadCount = (unreadCounts[viewerUid] ?: 0).coerceAtLeast(0),
        )
    }
}

/** Firestore schema for `chats/{chatId}/messages/{messageId}`. */
@IgnoreExtraProperties
data class ChatMessageDto(
    val id: String = "",
    val chatId: String = "",
    val senderId: String = "",
    val text: String = "",
    val sharedPostId: String? = null,
    @ServerTimestamp
    val createdAt: Timestamp? = null,
) {
    fun toDomain(
        sharedPost: Post? = null,
        createdAtMillisOverride: Long? = null,
    ): ChatMessage {
        return ChatMessage(
            id = id,
            chatId = chatId,
            senderId = senderId,
            text = text,
            sharedPostId = sharedPostId?.takeIf { it.isNotBlank() },
            sharedPost = sharedPost,
            createdAtMillis = createdAtMillisOverride ?: createdAt?.toDate()?.time ?: 0L,
        )
    }
}

fun DocumentSnapshot.toChatThreadDomain(
    viewerUid: String,
    otherParticipant: User? = null,
): ChatThread? {
    val dto = toObject(ChatDto::class.java) ?: return null
    val estimatedMillis = getTimestamp(
        "lastUpdatedAt",
        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
    )?.toDate()?.time ?: 0L
    val rawCounts = get("unreadCounts") as? Map<*, *>
    val parsedUnread = (rawCounts?.get(viewerUid) as? Number)?.toInt()?.coerceAtLeast(0)
        ?: (dto.unreadCounts[viewerUid] ?: 0).coerceAtLeast(0)
    return dto.toDomain(
        viewerUid = viewerUid,
        otherParticipant = otherParticipant,
        lastUpdatedAtMillisOverride = estimatedMillis,
    ).copy(
        id = if (dto.id.isBlank()) id else dto.id,
        unreadCount = parsedUnread,
    )
}

fun DocumentSnapshot.toChatMessageDomain(
    chatIdFallback: String,
    sharedPost: Post? = null,
): ChatMessage? {
    val dto = toObject(ChatMessageDto::class.java) ?: return null
    val estimatedMillis = getTimestamp(
        "createdAt",
        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
    )?.toDate()?.time ?: 0L
    return dto.toDomain(
        sharedPost = sharedPost,
        createdAtMillisOverride = estimatedMillis,
    ).let { msg ->
        msg.copy(
            id = if (msg.id.isBlank()) id else msg.id,
            chatId = if (msg.chatId.isBlank()) chatIdFallback else msg.chatId,
        )
    }
}
