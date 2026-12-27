package sk.sksv.timepassapp.feature.create.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.feature.create.domain.model.PendingUpload
import sk.sksv.timepassapp.feature.create.domain.repository.UploadQueueRepository
import sk.sksv.timepassapp.feature.create.domain.validation.PostValidator
import javax.inject.Inject

/** Validates post media/caption inputs and schedules a persistent WorkManager upload job. */
class EnqueueMediaUploadUseCase @Inject constructor(
    private val uploadQueueRepository: UploadQueueRepository,
) {
    suspend operator fun invoke(
        authorId: String,
        mediaUris: List<String>,
        mediaType: MediaType,
        videoDurationMs: Long = 0L,
        caption: String,
    ): AppResult<PendingUpload> {
        val normalizedAuthorId = authorId.trim()
        if (normalizedAuthorId.isEmpty()) {
            return AppResult.Error("Sign in required to publish posts")
        }
        val cleanUris = mediaUris.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanUris.isEmpty()) {
            return AppResult.Error("Select or capture a photo or video first")
        }
        if (mediaType == MediaType.IMAGE && cleanUris.size > PostValidator.MAX_CAROUSEL_PHOTOS) {
            return AppResult.Error("Posts support up to ${PostValidator.MAX_CAROUSEL_PHOTOS} photos")
        }
        if (mediaType == MediaType.VIDEO && videoDurationMs > PostValidator.MAX_VIDEO_DURATION_MS) {
            return AppResult.Error("Trim your video to 60 seconds or shorter before uploading")
        }
        val captionError = PostValidator.validateCaption(caption)
        if (captionError != null) {
            return AppResult.Error(captionError)
        }
        return uploadQueueRepository.enqueueUpload(
            authorId = normalizedAuthorId,
            mediaUris = cleanUris,
            mediaType = mediaType,
            videoDurationMs = videoDurationMs,
            caption = PostValidator.normalizeCaption(caption),
        )
    }
}
