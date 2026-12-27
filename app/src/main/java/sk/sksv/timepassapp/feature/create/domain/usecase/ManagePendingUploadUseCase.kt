package sk.sksv.timepassapp.feature.create.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.create.domain.repository.UploadQueueRepository
import javax.inject.Inject

/** Retries failed uploads or cancels/dismisses queued or completed upload jobs. */
class ManagePendingUploadUseCase @Inject constructor(
    private val uploadQueueRepository: UploadQueueRepository,
) {
    suspend fun retry(uploadId: String): AppResult<Unit> {
        val normalizedId = uploadId.trim()
        if (normalizedId.isEmpty()) return AppResult.Error("Upload ID is required")
        return uploadQueueRepository.retryUpload(normalizedId)
    }

    suspend fun cancelOrDismiss(uploadId: String): AppResult<Unit> {
        val normalizedId = uploadId.trim()
        if (normalizedId.isEmpty()) return AppResult.Error("Upload ID is required")
        return uploadQueueRepository.cancelOrDismissUpload(normalizedId)
    }
}
