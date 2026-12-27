package sk.sksv.timepassapp.feature.notifications

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.notifications.domain.repository.PushRepository

class FakePushRepository(
    var currentToken: String = "fcm-token-123",
) : PushRepository {

    val tokensByUid = mutableMapOf<String, String>()
    val syncedUids = mutableListOf<String>()
    val removedUids = mutableListOf<String>()

    var syncError: String? = null
    var removeError: String? = null

    override suspend fun syncCurrentToken(uid: String): AppResult<String> {
        syncError?.let { return AppResult.Error(it) }
        syncedUids += uid
        tokensByUid[uid] = currentToken
        return AppResult.Success(currentToken)
    }

    override suspend fun saveToken(uid: String, token: String): AppResult<Unit> {
        tokensByUid[uid] = token
        return AppResult.Success(Unit)
    }

    override suspend fun removeCurrentToken(uid: String): AppResult<Unit> {
        removeError?.let { return AppResult.Error(it) }
        removedUids += uid
        tokensByUid.remove(uid)
        return AppResult.Success(Unit)
    }
}
