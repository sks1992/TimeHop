package sk.sksv.timepassapp.feature.notifications.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.notifications.domain.repository.PushRepository
import javax.inject.Inject

/** Validates viewer UID and synchronizes or removes FCM device push tokens. */
class SyncPushTokenUseCase @Inject constructor(
    private val pushRepository: PushRepository,
) {
    suspend operator fun invoke(uid: String): AppResult<String> = syncCurrentToken(uid)

    suspend fun syncCurrentToken(uid: String): AppResult<String> {
        val cleanUid = uid.trim()
        if (cleanUid.isEmpty()) {
            return AppResult.Error("Sign in required to register push notifications")
        }
        return pushRepository.syncCurrentToken(cleanUid)
    }

    suspend fun removeCurrentToken(uid: String): AppResult<Unit> {
        val cleanUid = uid.trim()
        if (cleanUid.isEmpty()) {
            return AppResult.Success(Unit)
        }
        return pushRepository.removeCurrentToken(cleanUid)
    }
}
