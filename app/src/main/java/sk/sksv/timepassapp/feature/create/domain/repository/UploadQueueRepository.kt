package sk.sksv.timepassapp.feature.create.domain.repository

import kotlinx.coroutines.flow.Flow
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.feature.create.domain.model.PendingUpload
import sk.sksv.timepassapp.feature.create.domain.model.UploadJobStatus

/** Persistent background upload queue abstraction scheduled via WorkManager. */
interface UploadQueueRepository {
    fun observePendingUploads(authorId: String): Flow<List<PendingUpload>>

    suspend fun enqueueUpload(
        authorId: String,
        mediaUris: List<String>,
        mediaType: MediaType,
        videoDurationMs: Long = 0L,
        caption: String,
    ): AppResult<PendingUpload>

    suspend fun getPendingUpload(uploadId: String): PendingUpload?

    suspend fun updateUploadProgress(
        uploadId: String,
        status: UploadJobStatus,
        progress: Float,
        statusMessage: String,
        errorMessage: String? = null,
    )

    suspend fun retryUpload(uploadId: String): AppResult<Unit>

    suspend fun cancelOrDismissUpload(uploadId: String): AppResult<Unit>
}
