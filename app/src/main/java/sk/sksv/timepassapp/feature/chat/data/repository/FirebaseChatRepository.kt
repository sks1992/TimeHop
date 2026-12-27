package sk.sksv.timepassapp.feature.chat.data.repository

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.common.DispatcherProvider
import sk.sksv.timepassapp.core.firebase.dto.FollowDto
import sk.sksv.timepassapp.core.firebase.dto.UserDto
import sk.sksv.timepassapp.core.firebase.dto.toChatMessageDomain
import sk.sksv.timepassapp.core.firebase.dto.toChatThreadDomain
import sk.sksv.timepassapp.core.firebase.dto.toPostDomain
import sk.sksv.timepassapp.core.firebase.getServerOrCache
import sk.sksv.timepassapp.core.firebase.getServerOrCacheOrNull
import sk.sksv.timepassapp.core.model.ChatIdHelper
import sk.sksv.timepassapp.core.model.ChatMessage
import sk.sksv.timepassapp.core.model.ChatThread
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.chat.domain.repository.ChatRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Firestore-backed [ChatRepository] storing 1-to-1 rooms under `chats/{chatId}` and messages
 * under `chats/{chatId}/messages/{messageId}` with deterministic `minUid_maxUid` room IDs.
 */
@Singleton
class FirebaseChatRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val dispatchers: DispatcherProvider,
) : ChatRepository {

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeInboxChats(uid: String): Flow<AppResult<List<ChatThread>>> {
        val rawFlow = callbackFlow<AppResult<List<ChatThread>>> {
            val registration = firestore.collection(COLLECTION_CHATS)
                .whereArrayContains(FIELD_PARTICIPANT_IDS, uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(AppResult.Error(mapError(error), error))
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        val threads = snapshot.documents
                            .mapNotNull { it.toChatThreadDomain(viewerUid = uid) }
                        trySend(AppResult.Success(threads))
                    }
                }
            awaitClose { registration.remove() }
        }

        return rawFlow.mapLatest { result ->
            when (result) {
                is AppResult.Error -> result
                is AppResult.Success -> {
                    val otherUids = result.data
                        .mapNotNull { thread -> thread.participantIds.firstOrNull { it != uid } }
                        .filter { it.isNotBlank() }
                        .distinct()
                    val usersById = fetchUsersByIds(otherUids)
                    val hydrated = result.data
                        .map { thread ->
                            val otherUid = thread.participantIds.firstOrNull { it != uid }
                            thread.copy(otherParticipant = otherUid?.let { usersById[it] })
                        }
                        .sortedWith(
                            compareByDescending<ChatThread> { it.lastUpdatedAtMillis }
                                .thenBy { it.id },
                        )
                    AppResult.Success(hydrated)
                }
            }
        }
    }

    override fun observeTotalUnreadCount(uid: String): Flow<AppResult<Int>> = callbackFlow {
        val registration = firestore.collection(COLLECTION_CHATS)
            .whereArrayContains(FIELD_PARTICIPANT_IDS, uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(AppResult.Error(mapError(error), error))
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val totalUnread = snapshot.documents.sumOf { doc ->
                        val rawCounts = doc.get(FIELD_UNREAD_COUNTS) as? Map<*, *>
                        (rawCounts?.get(uid) as? Number)?.toInt()?.coerceAtLeast(0) ?: 0
                    }
                    trySend(AppResult.Success(totalUnread))
                }
            }
        awaitClose { registration.remove() }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeMessages(chatId: String): Flow<AppResult<List<ChatMessage>>> {
        val rawFlow = callbackFlow<AppResult<List<ChatMessage>>> {
            val registration = firestore.collection(COLLECTION_CHATS)
                .document(chatId)
                .collection(COLLECTION_MESSAGES)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(AppResult.Error(mapError(error), error))
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        val messages = snapshot.documents
                            .mapNotNull { it.toChatMessageDomain(chatIdFallback = chatId) }
                        trySend(AppResult.Success(messages))
                    }
                }
            awaitClose { registration.remove() }
        }

        return rawFlow.mapLatest { result ->
            when (result) {
                is AppResult.Error -> result
                is AppResult.Success -> {
                    val sharedPostIds = result.data
                        .mapNotNull { it.sharedPostId }
                        .filter { it.isNotBlank() }
                        .distinct()
                    val postsById = fetchPostsByIds(sharedPostIds)
                    val ordered = result.data
                        .map { msg ->
                            val post = msg.sharedPostId?.let { postsById[it] }
                            if (post != null) msg.copy(sharedPost = post) else msg
                        }
                        .sortedWith(
                            compareBy<ChatMessage> {
                                if (it.createdAtMillis > 0L) it.createdAtMillis else Long.MAX_VALUE
                            }.thenBy { it.id },
                        )
                    AppResult.Success(ordered)
                }
            }
        }
    }

    override suspend fun getOrCreateChat(
        currentUid: String,
        otherUid: String,
    ): AppResult<ChatThread> = withContext(dispatchers.io) {
        try {
            val chatId = ChatIdHelper.forUsers(currentUid, otherUid)
            val chatRef = firestore.collection(COLLECTION_CHATS).document(chatId)
            val snapshot = chatRef.getServerOrCacheOrNull()
            val otherUser = fetchUsersByIds(listOf(otherUid))[otherUid]

            if (snapshot != null && snapshot.exists()) {
                val existing = snapshot.toChatThreadDomain(
                    viewerUid = currentUid,
                    otherParticipant = otherUser,
                )
                if (existing != null) {
                    return@withContext AppResult.Success(existing)
                }
            }

            val participants = listOf(currentUid, otherUid).sorted()
            val initialCounts = mapOf(
                participants[0] to 0,
                participants[1] to 0,
            )
            val payload = hashMapOf<String, Any>(
                FIELD_ID to chatId,
                FIELD_PARTICIPANT_IDS to participants,
                FIELD_LAST_MESSAGE to "",
                FIELD_LAST_MESSAGE_SENDER_ID to "",
                FIELD_UNREAD_COUNTS to initialCounts,
                FIELD_LAST_UPDATED_AT to FieldValue.serverTimestamp(),
            )
            chatRef.set(payload).await()

            AppResult.Success(
                ChatThread(
                    id = chatId,
                    participantIds = participants,
                    otherParticipant = otherUser,
                    lastMessage = "",
                    lastMessageSenderId = "",
                    lastUpdatedAtMillis = System.currentTimeMillis(),
                    unreadCount = 0,
                ),
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapError(throwable), throwable)
        }
    }

    override suspend fun sendMessage(
        chatId: String,
        senderId: String,
        recipientId: String,
        text: String,
        sharedPostId: String?,
    ): AppResult<ChatMessage> = withContext(dispatchers.io) {
        try {
            val chatRef = firestore.collection(COLLECTION_CHATS).document(chatId)
            val chatSnap = chatRef.getServerOrCacheOrNull()
            if (chatSnap == null || !chatSnap.exists()) {
                val participants = listOf(senderId, recipientId).sorted()
                val initialPayload = hashMapOf<String, Any>(
                    FIELD_ID to chatId,
                    FIELD_PARTICIPANT_IDS to participants,
                    FIELD_LAST_MESSAGE to "",
                    FIELD_LAST_MESSAGE_SENDER_ID to "",
                    FIELD_UNREAD_COUNTS to mapOf(participants[0] to 0, participants[1] to 0),
                    FIELD_LAST_UPDATED_AT to FieldValue.serverTimestamp(),
                )
                chatRef.set(initialPayload).await()
            }

            val messageRef = chatRef.collection(COLLECTION_MESSAGES).document()
            val messagePayload = hashMapOf<String, Any?>(
                FIELD_ID to messageRef.id,
                FIELD_CHAT_ID to chatId,
                FIELD_SENDER_ID to senderId,
                FIELD_TEXT to text,
                FIELD_SHARED_POST_ID to sharedPostId,
                FIELD_CREATED_AT to FieldValue.serverTimestamp(),
            )
            messageRef.set(messagePayload).await()

            val previewText = text.ifBlank { "Shared a post" }
            chatRef.update(
                mapOf(
                    FIELD_LAST_MESSAGE to previewText,
                    FIELD_LAST_MESSAGE_SENDER_ID to senderId,
                    FIELD_LAST_UPDATED_AT to FieldValue.serverTimestamp(),
                    "$FIELD_UNREAD_COUNTS.$recipientId" to FieldValue.increment(1L),
                    "$FIELD_UNREAD_COUNTS.$senderId" to 0,
                ),
            ).await()

            AppResult.Success(
                ChatMessage(
                    id = messageRef.id,
                    chatId = chatId,
                    senderId = senderId,
                    text = text,
                    sharedPostId = sharedPostId,
                    createdAtMillis = System.currentTimeMillis(),
                ),
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapError(throwable), throwable)
        }
    }

    override suspend fun markChatRead(chatId: String, uid: String): AppResult<Unit> =
        withContext(dispatchers.io) {
            try {
                firestore.collection(COLLECTION_CHATS)
                    .document(chatId)
                    .update("$FIELD_UNREAD_COUNTS.$uid", 0)
                    .await()
                AppResult.Success(Unit)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (firestoreError: FirebaseFirestoreException) {
                if (firestoreError.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                    AppResult.Success(Unit)
                } else {
                    AppResult.Error(mapError(firestoreError), firestoreError)
                }
            } catch (throwable: Throwable) {
                AppResult.Error(mapError(throwable), throwable)
            }
        }

    override suspend fun searchRecipients(
        currentUid: String,
        query: String,
    ): AppResult<List<User>> = withContext(dispatchers.io) {
        try {
            val followedIds = try {
                firestore.collection(COLLECTION_FOLLOWS)
                    .whereEqualTo(FIELD_FOLLOWER_ID, currentUid)
                    .getServerOrCache()
                    .documents
                    .mapNotNull { it.toObject(FollowDto::class.java)?.followingId }
                    .toSet()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                emptySet()
            }

            val userDocs = firestore.collection(COLLECTION_USERS)
                .limit(RECIPIENT_SCAN_LIMIT)
                .getServerOrCache()

            val allOthers = userDocs.documents
                .mapNotNull { it.toObject(UserDto::class.java)?.toDomain() }
                .filter { it.uid.isNotBlank() && it.uid != currentUid }

            val normalizedQuery = query.trim().lowercase()
            val filtered = if (normalizedQuery.isEmpty()) {
                allOthers.sortedWith(
                    compareByDescending<User> { it.uid in followedIds }
                        .thenBy { it.username.lowercase() },
                )
            } else {
                allOthers.filter { user ->
                    user.username.lowercase().contains(normalizedQuery) ||
                        user.displayName.lowercase().contains(normalizedQuery)
                }.sortedWith(
                    compareByDescending<User> { it.username.lowercase().startsWith(normalizedQuery) }
                        .thenByDescending { it.uid in followedIds }
                        .thenBy { it.username.lowercase() },
                )
            }

            AppResult.Success(filtered)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapError(throwable), throwable)
        }
    }

    private suspend fun fetchUsersByIds(uids: List<String>): Map<String, User> {
        if (uids.isEmpty()) return emptyMap()
        val users = mutableMapOf<String, User>()
        try {
            for (chunk in uids.chunked(WHERE_IN_LIMIT)) {
                val snap = firestore.collection(COLLECTION_USERS)
                    .whereIn(FieldPath.documentId(), chunk)
                    .getServerOrCache()
                snap.documents
                    .mapNotNull { it.toObject(UserDto::class.java)?.toDomain() }
                    .forEach { user -> users[user.uid] = user }
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Throwable) {
            // Partial hydration failure should not block rendering messages
        }
        return users
    }

    private suspend fun fetchPostsByIds(postIds: List<String>): Map<String, Post> {
        if (postIds.isEmpty()) return emptyMap()
        val rawPosts = mutableListOf<Post>()
        try {
            for (chunk in postIds.chunked(WHERE_IN_LIMIT)) {
                val snap = firestore.collection(COLLECTION_POSTS)
                    .whereIn(FieldPath.documentId(), chunk)
                    .getServerOrCache()
                rawPosts += snap.documents.mapNotNull { it.toPostDomain() }
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Throwable) {
            return emptyMap()
        }
        val authorsById = fetchUsersByIds(rawPosts.map { it.authorId }.filter { it.isNotBlank() }.distinct())
        return rawPosts.associate { post ->
            val author = authorsById[post.authorId]
            val hydrated = if (author != null) {
                post.copy(
                    authorUsername = author.username,
                    authorDisplayName = author.displayName,
                    authorPhotoUrl = author.photoUrl,
                )
            } else {
                post
            }
            hydrated.id to hydrated
        }
    }

    private fun mapError(throwable: Throwable): String = when (throwable) {
        is FirebaseNetworkException -> "Network error. Check your internet connection."
        else -> throwable.localizedMessage ?: "Unable to sync messages"
    }

    private companion object {
        const val COLLECTION_CHATS = "chats"
        const val COLLECTION_MESSAGES = "messages"
        const val COLLECTION_USERS = "users"
        const val COLLECTION_POSTS = "posts"
        const val COLLECTION_FOLLOWS = "follows"
        const val FIELD_ID = "id"
        const val FIELD_CHAT_ID = "chatId"
        const val FIELD_PARTICIPANT_IDS = "participantIds"
        const val FIELD_LAST_MESSAGE = "lastMessage"
        const val FIELD_LAST_MESSAGE_SENDER_ID = "lastMessageSenderId"
        const val FIELD_LAST_UPDATED_AT = "lastUpdatedAt"
        const val FIELD_UNREAD_COUNTS = "unreadCounts"
        const val FIELD_SENDER_ID = "senderId"
        const val FIELD_TEXT = "text"
        const val FIELD_SHARED_POST_ID = "sharedPostId"
        const val FIELD_CREATED_AT = "createdAt"
        const val FIELD_FOLLOWER_ID = "followerId"
        const val WHERE_IN_LIMIT = 10
        const val RECIPIENT_SCAN_LIMIT = 40L
    }
}
