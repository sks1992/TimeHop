package sk.sksv.timepassapp.core.model

/** Deterministic 1-to-1 chat room identifier helper. */
object ChatIdHelper {
    fun forUsers(uidA: String, uidB: String): String {
        val a = uidA.trim()
        val b = uidB.trim()
        require(a.isNotEmpty() && b.isNotEmpty() && a != b) {
            "Two distinct non-blank user IDs are required for a chat"
        }
        return if (a < b) "${a}_${b}" else "${b}_${a}"
    }
}

/** 1-to-1 direct conversation summary shown in the Inbox list. */
data class ChatThread(
    val id: String,
    val participantIds: List<String>,
    val otherParticipant: User? = null,
    val lastMessage: String = "",
    val lastMessageSenderId: String = "",
    val lastUpdatedAtMillis: Long = 0L,
    val unreadCount: Int = 0,
)

/** Individual chat message inside `chats/{chatId}/messages/{messageId}`. */
data class ChatMessage(
    val id: String,
    val chatId: String,
    val senderId: String,
    val text: String = "",
    val sharedPostId: String? = null,
    val sharedPost: Post? = null,
    val createdAtMillis: Long = 0L,
)
