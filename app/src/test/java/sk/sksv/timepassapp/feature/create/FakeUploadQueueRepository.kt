package sk.sksv.timepassapp.feature.create

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.feature.create.domain.model.PendingUpload
import sk.sksv.timepassapp.feature.create.domain.model.UploadJobStatus
import sk.sksv.timepassapp.feature.create.domain.repository.UploadQueueRepository

class FakeUploadQueueRepository : UploadQueueRepository {

    private val queueFlow = MutableStateFlow<List<PendingUpload>>(emptyList())
    private var nextSeq = 1

    var enqueueError: String? = null
    var retryError: String? = null

    val snapshot: List<PendingUpload>
        get() = queueFlow.value

    override fun observePendingUploads(authorId: String): Flow<List<PendingUpload>> {
        return queueFlow.map { list ->
            list.filter { it.authorId == authorId }.sortedByDescending { it.createdAtMillis }
        }
    }

    override suspend fun enqueueUpload(
        authorId: String,
        mediaUris: List<String>,
        mediaType: MediaType,
        videoDurationMs: Long,
        caption: String,
    ): AppResult<PendingUpload> {
        enqueueError?.let { return AppResult.Error(it) }
        val job = PendingUpload(
            id = "upload-${nextSeq++}",
            authorId = authorId,
            mediaUris = mediaUris,
            mediaType = mediaType,
            videoDurationMs = videoDurationMs,
            caption = caption,
            status = UploadJobStatus.QUEUED,
            progress = 0f,
            statusMessage = "Queued for upload...",
            createdAtMillis = nextSeq * 1_000L,
        )
        queueFlow.value = queueFlow.value + job
        return AppResult.Success(job)
    }

    override suspend fun getPendingUpload(uploadId: String): PendingUpload? {
        return queueFlow.value.firstOrNull { it.id == uploadId }
    }

    override suspend fun updateUploadProgress(
        uploadId: String,
        status: UploadJobStatus,
        progress: Float,
        statusMessage: String,
        errorMessage: String?,
    ) {
        queueFlow.value = queueFlow.value.map { item ->
            if (item.id == uploadId) {
                item.copy(
                    status = status,
                    progress = progress,
                    statusMessage = statusMessage,
                    errorMessage = errorMessage,
                )
            } else {
                item
            }
        }
    }

    override suspend fun retryUpload(uploadId: String): AppResult<Unit> {
        retryError?.let { return AppResult.Error(it) }
        val exists = queueFlow.value.any { it.id == uploadId }
        if (!exists) return AppResult.Error("Upload job no longer exists")
        updateUploadProgress(
            uploadId = uploadId,
            status = UploadJobStatus.QUEUED,
            progress = 0f,
            statusMessage = "Retrying upload...",
            errorMessage = null,
        )
        return AppResult.Success(Unit)
    }

    override suspend fun cancelOrDismissUpload(uploadId: String): AppResult<Unit> {
        queueFlow.value = queueFlow.value.filterNot { it.id == uploadId }
        return AppResult.Success(Unit)
    }
}
