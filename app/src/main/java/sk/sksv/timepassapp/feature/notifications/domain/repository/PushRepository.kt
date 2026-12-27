package sk.sksv.timepassapp.feature.notifications.domain.repository

import sk.sksv.timepassapp.core.common.AppResult

/** Contract for registering and removing Firebase Cloud Messaging device tokens. */
interface PushRepository {
    suspend fun syncCurrentToken(uid: String): AppResult<String>

    suspend fun saveToken(uid: String, token: String): AppResult<Unit>

    suspend fun removeCurrentToken(uid: String): AppResult<Unit>
}
