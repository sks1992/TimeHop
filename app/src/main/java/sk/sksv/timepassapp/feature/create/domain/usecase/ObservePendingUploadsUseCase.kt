package sk.sksv.timepassapp.feature.create.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import sk.sksv.timepassapp.feature.create.domain.model.PendingUpload
import sk.sksv.timepassapp.feature.create.domain.repository.UploadQueueRepository
import javax.inject.Inject

/** Observes persisted background post upload jobs for the current signed-in user. */
class ObservePendingUploadsUseCase @Inject constructor(
    private val uploadQueueRepository: UploadQueueRepository,
) {
    operator fun invoke(authorId: String): Flow<List<PendingUpload>> {
        val normalizedAuthorId = authorId.trim()
        if (normalizedAuthorId.isEmpty()) {
            return flowOf(emptyList())
        }
        return uploadQueueRepository.observePendingUploads(normalizedAuthorId)
    }
}
