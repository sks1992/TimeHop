package sk.sksv.timepassapp.feature.notifications.data.repository

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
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
import sk.sksv.timepassapp.core.firebase.dto.NotificationDto
import sk.sksv.timepassapp.core.firebase.dto.UserDto
import sk.sksv.timepassapp.core.firebase.dto.toNotificationDomain
import sk.sksv.timepassapp.core.firebase.dto.toPostDomain
import sk.sksv.timepassapp.core.model.ActivityNotification
import sk.sksv.timepassapp.core.model.ActivityType
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.notifications.domain.repository.NotificationRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Firestore implementation of [NotificationRepository] storing alerts under
 * `users/{uid}/notifications/{notificationId}`.
 */
@Singleton
class FirebaseNotificationRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val dispatchers: DispatcherProvider,
) : NotificationRepository {

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeNotifications(userId: String): Flow<AppResult<List<ActivityNotification>>> {
        val rawFlow = callbackFlow<AppResult<List<ActivityNotification>>> {
            val registration = firestore.collection(COLLECTION_USERS)
                .document(userId)
                .collection(SUBCOLLECTION_NOTIFICATIONS)
                .orderBy(FIELD_CREATED_AT, Query.Direction.DESCENDING)
                .limit(MAX_NOTIFICATIONS_LIMIT)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(
                            AppResult.Error(
                                error.localizedMessage ?: "Unable to load activity",
                                error,
                            ),
                        )
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        val items = snapshot.documents
                            .mapNotNull { it.toNotificationDomain() }
                            .sortedWith(
                                compareByDescending<ActivityNotification> { it.createdAtMillis }
                                    .thenByDescending { it.id },
                            )
                        trySend(AppResult.Success(items))
                    }
                }
            awaitClose { registration.remove() }
        }

        return rawFlow.mapLatest { result ->
            when (result) {
                is AppResult.Error -> result
                is AppResult.Success -> {
                    val baseItems = result.data
                    if (baseItems.isEmpty()) {
                        AppResult.Success(emptyList())
                    } else {
                        val actorsById = fetchActors(baseItems.map { it.actorId }.distinct())
                        val thumbsByPostId = fetchPostThumbnails(
                            baseItems.mapNotNull { it.postId.takeIf(String::isNotBlank) }.distinct(),
                        )
                        AppResult.Success(
                            baseItems.map { item ->
                                val actor = actorsById[item.actorId]
                                val thumb = thumbsByPostId[item.postId].orEmpty()
                                item.copy(
                                    actorUsername = actor?.username ?: item.actorUsername,
                                    actorDisplayName = actor?.displayName ?: item.actorDisplayName,
                                    actorPhotoUrl = actor?.photoUrl ?: item.actorPhotoUrl,
                                    postThumbnailUrl = thumb.ifBlank { item.postThumbnailUrl },
                                )
                            },
                        )
                    }
                }
            }
        }
    }

    override fun observeUnreadCount(userId: String): Flow<AppResult<Int>> = callbackFlow {
        val registration = firestore.collection(COLLECTION_USERS)
            .document(userId)
            .collection(SUBCOLLECTION_NOTIFICATIONS)
            .whereEqualTo(FIELD_IS_READ, false)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(AppResult.Success(0))
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    trySend(AppResult.Success(snapshot.size()))
                }
            }
        awaitClose { registration.remove() }
    }

    override suspend fun createNotification(
        recipientId: String,
        actorId: String,
        type: ActivityType,
        postId: String,
        commentText: String,
    ): AppResult<Unit> = withContext(dispatchers.io) {
        try {
            val notificationsCollection = firestore.collection(COLLECTION_USERS)
                .document(recipientId)
                .collection(SUBCOLLECTION_NOTIFICATIONS)

            val docRef = when (type) {
                ActivityType.LIKE -> notificationsCollection.document("like_${postId}_$actorId")
                ActivityType.FOLLOW -> notificationsCollection.document("follow_$actorId")
                ActivityType.COMMENT, ActivityType.MENTION -> notificationsCollection.document()
            }

            val dto = NotificationDto(
                id = docRef.id,
                recipientId = recipientId,
                actorId = actorId,
                type = type.name,
                postId = postId,
                commentText = commentText,
                isRead = false,
            )

            docRef.set(dto).await()
            AppResult.Success(Unit)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapError(throwable, fallback = "Failed to record notification"), throwable)
        }
    }

    override suspend fun markAllRead(userId: String): AppResult<Unit> = withContext(dispatchers.io) {
        try {
            val unreadDocs = firestore.collection(COLLECTION_USERS)
                .document(userId)
                .collection(SUBCOLLECTION_NOTIFICATIONS)
                .whereEqualTo(FIELD_IS_READ, false)
                .get()
                .await()

            if (unreadDocs.isEmpty) {
                return@withContext AppResult.Success(Unit)
            }

            val batch = firestore.batch()
            unreadDocs.documents.forEach { doc ->
                batch.update(doc.reference, FIELD_IS_READ, true)
            }
            batch.commit().await()
            AppResult.Success(Unit)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapError(throwable, fallback = "Failed to mark activity read"), throwable)
        }
    }

    private suspend fun fetchActors(actorIds: List<String>): Map<String, User> {
        val cleanIds = actorIds.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) return emptyMap()
        val result = mutableMapOf<String, User>()
        for (chunk in cleanIds.chunked(WHERE_IN_LIMIT)) {
            try {
                val docs = firestore.collection(COLLECTION_USERS)
                    .whereIn(FieldPath.documentId(), chunk)
                    .get()
                    .await()
                docs.documents
                    .mapNotNull { it.toObject(UserDto::class.java)?.toDomain() }
                    .forEach { user -> result[user.uid] = user }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
            }
        }
        return result
    }

    private suspend fun fetchPostThumbnails(postIds: List<String>): Map<String, String> {
        val cleanIds = postIds.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) return emptyMap()
        val result = mutableMapOf<String, String>()
        for (chunk in cleanIds.chunked(WHERE_IN_LIMIT)) {
            try {
                val docs = firestore.collection(COLLECTION_POSTS)
                    .whereIn(FieldPath.documentId(), chunk)
                    .get()
                    .await()
                docs.documents
                    .mapNotNull { it.toPostDomain() }
                    .forEach { post -> result[post.id] = post.displayImageUrl }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
            }
        }
        return result
    }

    private fun mapError(throwable: Throwable, fallback: String): String = when (throwable) {
        is FirebaseNetworkException -> "Network error. Check your internet connection."
        else -> throwable.localizedMessage ?: fallback
    }

    private companion object {
        const val COLLECTION_USERS = "users"
        const val COLLECTION_POSTS = "posts"
        const val SUBCOLLECTION_NOTIFICATIONS = "notifications"
        const val FIELD_CREATED_AT = "createdAt"
        const val FIELD_IS_READ = "isRead"
        const val WHERE_IN_LIMIT = 10
        const val MAX_NOTIFICATIONS_LIMIT = 50L
    }
}
