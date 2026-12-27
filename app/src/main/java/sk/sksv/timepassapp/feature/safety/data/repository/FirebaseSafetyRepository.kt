package sk.sksv.timepassapp.feature.safety.data.repository

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.common.DispatcherProvider
import sk.sksv.timepassapp.core.firebase.dto.BlockedUserDto
import sk.sksv.timepassapp.core.firebase.dto.ContentReportDto
import sk.sksv.timepassapp.core.firebase.dto.UserDto
import sk.sksv.timepassapp.core.firebase.getServerOrCache
import sk.sksv.timepassapp.core.model.BlockedUser
import sk.sksv.timepassapp.core.model.ContentReport
import sk.sksv.timepassapp.core.model.ReportReason
import sk.sksv.timepassapp.core.model.ReportTargetType
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.safety.domain.repository.SafetyRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Firestore-backed [SafetyRepository] persisting user blocks under `users/{uid}/blockedUsers/{targetUid}`
 * and moderation reports under `reports/{reportId}`.
 */
@Singleton
class FirebaseSafetyRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val dispatchers: DispatcherProvider,
) : SafetyRepository {

    override fun observeBlockedUserIds(viewerUid: String): Flow<Set<String>> = callbackFlow {
        val registration = firestore.collection(COLLECTION_USERS)
            .document(viewerUid)
            .collection(SUBCOLLECTION_BLOCKED_USERS)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptySet())
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val ids = snapshot.documents
                        .mapNotNull { doc ->
                            doc.getString(FIELD_BLOCKED_UID)?.takeIf { it.isNotBlank() } ?: doc.id
                        }
                        .filter { it.isNotBlank() }
                        .toSet()
                    trySend(ids)
                }
            }
        awaitClose { registration.remove() }
    }.catch { emit(emptySet()) }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeBlockedUsers(viewerUid: String): Flow<AppResult<List<BlockedUser>>> {
        val rawFlow = callbackFlow<AppResult<List<Pair<String, Long>>>> {
            val registration = firestore.collection(COLLECTION_USERS)
                .document(viewerUid)
                .collection(SUBCOLLECTION_BLOCKED_USERS)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(AppResult.Error(mapError(error), error))
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        val entries = snapshot.documents.mapNotNull { doc ->
                            val dto = doc.toObject(BlockedUserDto::class.java)
                            val uid = dto?.blockedUid?.takeIf { it.isNotBlank() } ?: doc.id
                            if (uid.isBlank()) {
                                null
                            } else {
                                val blockedAt = doc.getTimestamp(
                                    FIELD_BLOCKED_AT,
                                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                                )?.toDate()?.time ?: 0L
                                uid to blockedAt
                            }
                        }
                        trySend(AppResult.Success(entries))
                    }
                }
            awaitClose { registration.remove() }
        }

        return rawFlow.mapLatest { result ->
            when (result) {
                is AppResult.Error -> result
                is AppResult.Success -> {
                    val entries = result.data
                    if (entries.isEmpty()) {
                        AppResult.Success(emptyList())
                    } else {
                        val usersById = fetchUsersByIds(entries.map { it.first })
                        val hydrated = entries.map { (uid, blockedAt) ->
                            val user = usersById[uid]
                            BlockedUser(
                                uid = uid,
                                username = user?.username.orEmpty(),
                                displayName = user?.displayName.orEmpty(),
                                photoUrl = user?.photoUrl.orEmpty(),
                                blockedAtMillis = blockedAt,
                            )
                        }.sortedByDescending { it.blockedAtMillis }
                        AppResult.Success(hydrated)
                    }
                }
            }
        }
    }

    override suspend fun setUserBlocked(
        viewerUid: String,
        targetUid: String,
        blocked: Boolean,
    ): AppResult<Boolean> = withContext(dispatchers.io) {
        try {
            val docRef = firestore.collection(COLLECTION_USERS)
                .document(viewerUid)
                .collection(SUBCOLLECTION_BLOCKED_USERS)
                .document(targetUid)

            if (blocked) {
                docRef.set(
                    mapOf(
                        FIELD_BLOCKED_UID to targetUid,
                        FIELD_BLOCKED_AT to FieldValue.serverTimestamp(),
                    ),
                ).await()
            } else {
                docRef.delete().await()
            }
            AppResult.Success(blocked)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapError(throwable), throwable)
        }
    }

    override suspend fun submitReport(
        reporterId: String,
        targetType: ReportTargetType,
        targetId: String,
        targetAuthorId: String,
        reason: ReportReason,
        details: String,
    ): AppResult<ContentReport> = withContext(dispatchers.io) {
        try {
            val reportRef = firestore.collection(COLLECTION_REPORTS).document()
            val dto = ContentReportDto(
                id = reportRef.id,
                reporterId = reporterId,
                targetType = targetType.name,
                targetId = targetId,
                targetAuthorId = targetAuthorId,
                reason = reason.name,
                details = details,
            )
            reportRef.set(dto).await()
            AppResult.Success(
                ContentReport(
                    id = reportRef.id,
                    reporterId = reporterId,
                    targetType = targetType,
                    targetId = targetId,
                    targetAuthorId = targetAuthorId,
                    reason = reason,
                    details = details,
                    createdAtMillis = System.currentTimeMillis(),
                ),
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapError(throwable), throwable)
        }
    }

    private suspend fun fetchUsersByIds(uids: List<String>): Map<String, User> {
        val distinctIds = uids.filter { it.isNotBlank() }.distinct()
        if (distinctIds.isEmpty()) return emptyMap()
        val users = mutableMapOf<String, User>()
        try {
            for (chunk in distinctIds.chunked(WHERE_IN_LIMIT)) {
                val docs = firestore.collection(COLLECTION_USERS)
                    .whereIn(FieldPath.documentId(), chunk)
                    .getServerOrCache()
                docs.documents
                    .mapNotNull { it.toObject(UserDto::class.java)?.toDomain() }
                    .forEach { user -> users[user.uid] = user }
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Throwable) {
        }
        return users
    }

    private fun mapError(throwable: Throwable): String = when (throwable) {
        is FirebaseNetworkException -> "Network error. Check your internet connection."
        else -> throwable.localizedMessage ?: "Unable to complete safety action"
    }

    private companion object {
        const val COLLECTION_USERS = "users"
        const val COLLECTION_REPORTS = "reports"
        const val SUBCOLLECTION_BLOCKED_USERS = "blockedUsers"
        const val FIELD_BLOCKED_UID = "blockedUid"
        const val FIELD_BLOCKED_AT = "blockedAt"
        const val WHERE_IN_LIMIT = 10
    }
}
