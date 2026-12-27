package sk.sksv.timepassapp.feature.create.domain.repository

import kotlinx.coroutines.flow.Flow
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.feature.create.domain.model.MediaUploadProgress
import sk.sksv.timepassapp.feature.create.domain.model.MediaValidationMetadata

/**
 * Storage abstraction for inspecting local media, uploading photos/short videos,
 * and handling remote asset cleanup on post deletion.
 */
interface MediaStorageRepository {
    suspend fun inspectLocalMedia(
        localUri: String,
        requestedType: MediaType? = null,
    ): AppResult<MediaValidationMetadata>

    fun uploadMedia(
        localUri: String,
        mediaType: MediaType,
        durationMs: Long = 0L,
    ): Flow<MediaUploadProgress>

    suspend fun deleteRemoteMedia(post: Post): AppResult<Unit>
}
